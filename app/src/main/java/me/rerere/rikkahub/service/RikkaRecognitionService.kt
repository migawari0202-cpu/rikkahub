package me.rerere.rikkahub.service

import android.content.Intent
import android.speech.RecognitionService
import android.speech.SpeechRecognizer
import android.util.Log

/**
 * Android 的「数字助理」资格检查（VoiceInteractionServiceInfo）要求每个
 * VoiceInteractionService 都声明一个 recognitionService；缺少会被直接判定为
 * “unqualified voice interaction service”，导致长按电源无法启动/展示助理界面。
 *
 * RikkaHub 的助理面板是纯文本 UI，并不真正执行语音识别，因此这里只提供一个
 * 占位实现，仅用于满足系统资格检查。若被真的调用 onStartListening，会立即以
 * “不可支持”错误结束，避免挂起。
 */
class RikkaRecognitionService : RecognitionService() {
    override fun onStartListening(
        recognizerIntent: Intent,
        callback: RecognitionService.Callback,
    ) {
        Log.d(TAG, "onStartListening called (RikkaHub assistant is text-only)")
        callback.error(SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED)
    }

    override fun onStopListening(callback: RecognitionService.Callback) {
        // no-op
    }

    override fun onCancel(callback: RecognitionService.Callback) {
        // no-op
    }

    private companion object {
        const val TAG = "RikkaRecognitionService"
    }
}