package me.rerere.rikkahub.service

import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import me.rerere.rikkahub.ASSISTANT_MODE_NOTIFICATION_CHANNEL_ID
import me.rerere.rikkahub.R
import me.rerere.rikkahub.RouteActivity
import me.rerere.rikkahub.data.datastore.Settings
import me.rerere.rikkahub.data.datastore.SettingsStore
import me.rerere.rikkahub.data.datastore.getAssistantModeAssistant
import me.rerere.rikkahub.data.model.assistantSettingsIntent
import org.koin.android.ext.android.inject

private const val TAG = "AssistantModeFgs"

/**
 * アシスタントモードのバックグラウンド常駐。
 *
 * システムのアシスタントとして呼ばれたときにすぐ返ってこられるよう、プロセスをフォアグラウンドに置いて
 * 凍結されないようにする。常駐すべきかどうかの判断はすべて [Settings] 側の設定が持つので、
 * ここでは設定が変わるたびに「自分がまだ必要か」を確認するだけにしている。
 */
class AssistantModeForegroundService : Service() {

    companion object {
        private const val ACTION_START = "me.rerere.rikkahub.action.ASSISTANT_MODE_START"
        private const val ACTION_STOP = "me.rerere.rikkahub.action.ASSISTANT_MODE_STOP"
        private const val ACTION_DISABLE = "me.rerere.rikkahub.action.ASSISTANT_MODE_DISABLE"

        const val NOTIFICATION_ID = 2006

        /** 設定に応じて常駐を開始／終了する切り替え。設定画面・アプリ起動時・再起動後から呼ぶ。 */
        fun sync(context: Context, settings: Settings) {
            val assistant = settings.assistantSetting
            if (assistant.enabled && assistant.keepAliveInBackground) start(context) else stop(context)
        }

        /** 常駐を始める。バックグラウンドからの起動が却下されたら false を返す。 */
        fun start(context: Context): Boolean {
            val intent = Intent(context, AssistantModeForegroundService::class.java).apply {
                action = ACTION_START
            }
            return runCatching {
                ContextCompat.startForegroundService(context, intent)
                true
            }.onFailure {
                Log.w(TAG, "Unable to start assistant mode foreground service", it)
            }.getOrDefault(false)
        }

        fun stop(context: Context) {
            val intent = Intent(context, AssistantModeForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }.onFailure {
                Log.e(TAG, "Unable to stop assistant mode foreground service", it)
            }
        }
    }

    private val settingsStore: SettingsStore by inject()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private var settingsJob: Job? = null
    private var screenReceiver: BroadcastReceiver? = null
    private var isForeground = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf(startId)
                return START_NOT_STICKY
            }

            ACTION_DISABLE -> {
                // 通知の「停止」は設定のスイッチも落として、次回アプリを開いたときに復活しないようにする
                serviceScope.launch {
                    settingsStore.update { settings ->
                        settings.copy(
                            assistantSetting = settings.assistantSetting.copy(keepAliveInBackground = false)
                        )
                    }
                    stopSelf(startId)
                }
                return START_NOT_STICKY
            }

            else -> {
                if (!enterForeground()) {
                    stopSelf(startId)
                    return START_NOT_STICKY
                }
                observeSettings()
                listenToScreen()
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        screenReceiver?.let { runCatching { unregisterReceiver(it) } }
        screenReceiver = null
        serviceScope.cancel()
        if (isForeground) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            isForeground = false
        }
        super.onDestroy()
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        // 常駐が無くてもチャットは普通に動くので、システムに打ち切られたら素直に終わる
        Log.w(TAG, "Assistant mode foreground service timed out (type=$fgsType)")
        stopSelf(startId)
    }

    private fun enterForeground(): Boolean = try {
        val notification = buildNotification(settingsStore.settingsFlow.value)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        isForeground = true
        true
    } catch (e: Exception) {
        // realme UI など一部の ROM は Manifest で許可していても SecurityException を投げてくる
        Log.e(TAG, "Failed to enter foreground", e)
        false
    }

    /** 設定が変わるたびに自分が必要かを確認し、必要なあいだは通知の中身も最新化しておく。 */
    private fun observeSettings() {
        if (settingsJob != null) return
        settingsJob = serviceScope.launch {
            settingsStore.settingsFlow.collect { settings ->
                val assistant = settings.assistantSetting
                if (!assistant.enabled || !assistant.keepAliveInBackground) {
                    stopSelf()
                    return@collect
                }
                notify(buildNotification(settings))
            }
        }
    }

    /** 「画面オフ後も続ける」がオフなら、画面が消えたところで常駐をやめる。 */
    private fun listenToScreen() {
        if (screenReceiver != null) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action != Intent.ACTION_SCREEN_OFF) return
                if (!settingsStore.settingsFlow.value.assistantSetting.continueWhenScreenOff) {
                    Log.i(TAG, "Screen turned off, stopping the assistant keep-alive")
                    stopSelf()
                }
            }
        }
        runCatching {
            ContextCompat.registerReceiver(
                this,
                receiver,
                IntentFilter(Intent.ACTION_SCREEN_OFF),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            screenReceiver = receiver
        }.onFailure {
            Log.w(TAG, "Unable to listen for the screen turning off", it)
        }
    }

    private fun notify(notification: android.app.Notification) {
        runCatching {
            getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(settings: Settings): android.app.Notification {
        val assistant = settings.assistantSetting
        val assistantName = settings.getAssistantModeAssistant().name.ifBlank {
            getString(R.string.assistant_mode_digital_assistant)
        }
        // 画面オフで停止する設定のときは「閉じても再開されない」ことを通知に書く
        val statusText = if (!assistant.continueWhenScreenOff) {
            getString(R.string.assistant_mode_notification_screen_off_stops, assistantName)
        } else {
            getString(R.string.assistant_mode_notification_running, assistantName)
        }
        return NotificationCompat.Builder(this, ASSISTANT_MODE_NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_rikkahub)
            .setContentTitle(getString(R.string.assistant_mode_title))
            .setContentText(statusText)
            .setContentIntent(openAppPendingIntent())
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .addAction(0, getString(R.string.assistant_mode_open_settings), settingsPendingIntent())
            .addAction(0, getString(R.string.assistant_mode_stop), servicePendingIntent(ACTION_DISABLE))
            .build()
    }

    private fun openAppPendingIntent() = PendingIntent.getActivity(
        this,
        NOTIFICATION_ID,
        Intent(this, RouteActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun settingsPendingIntent() = PendingIntent.getActivity(
        this,
        NOTIFICATION_ID + 1,
        assistantSettingsIntent(this),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun servicePendingIntent(action: String) = PendingIntent.getService(
        this,
        NOTIFICATION_ID + 2,
        Intent(this, AssistantModeForegroundService::class.java).apply { this.action = action },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
