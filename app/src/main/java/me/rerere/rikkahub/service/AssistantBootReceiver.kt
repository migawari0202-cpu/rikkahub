package me.rerere.rikkahub.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import me.rerere.rikkahub.data.datastore.SettingsStore
import org.koin.core.context.GlobalContext

private const val TAG = "AssistantBootReceiver"

/**
 * 再起動後にアシスタントモードの常駐を戻す。
 *
 * 「再起動後も開始」をオンにしているときだけ動き、それ以外は起動しない
 * （アプリを開いたときに [AssistantModeForegroundService.sync] から開始される）。
 */
class AssistantBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val settingsStore = runCatching { GlobalContext.get().get<SettingsStore>() }.getOrNull() ?: return
        // レシーバは短命なので、設定を読む作業はアプリ寿命のスコープに逃がす
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            runCatching {
                val settings = settingsStore.awaitLoaded()
                val assistant = settings.assistantSetting
                if (assistant.enabled && assistant.keepAliveInBackground && assistant.autoStartOnBoot) {
                    AssistantModeForegroundService.start(context)
                }
            }.onFailure {
                Log.w(TAG, "Unable to resume the assistant keep-alive after boot", it)
            }
        }
    }
}
