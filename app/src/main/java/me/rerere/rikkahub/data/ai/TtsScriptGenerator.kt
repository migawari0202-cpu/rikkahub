package me.rerere.rikkahub.data.ai

import android.util.Log
import me.rerere.ai.provider.ProviderManager
import me.rerere.ai.provider.TextGenerationParams
import me.rerere.ai.ui.UIMessage
import me.rerere.rikkahub.data.datastore.SettingsStore
import me.rerere.rikkahub.data.datastore.findModelById
import me.rerere.rikkahub.data.datastore.findProvider

private const val TAG = "TtsScriptGenerator"

/**
 * 読み上げ用の台本を作るレイヤー。
 *
 * 画面に表示する返答はそのままに、 fast モデルで Aniwaffle の感情タグ付きの朗読台本に書き直す。
 * 公式ドキュメント https://aniwaffle.com/docs/emotion-tags のルールをシステムプロンプトに反映している。
 */
class TtsScriptGenerator(
    private val settingsStore: SettingsStore,
    private val providerManager: ProviderManager,
    private val usageRecorder: UsageRecorder,
) {
    suspend fun generate(text: String): String {
        val settings = settingsStore.settingsFlow.value
        if (!settings.displaySetting.ttsScriptRewriteEnabled || text.isBlank()) return text

        val model = settings.findModelById(settings.fastModelId)
        if (model == null) {
            Log.w(TAG, "fast model not found, speak original text")
            return text
        }
        val providerSetting = model.findProvider(settings.providers)
        if (providerSetting == null) {
            Log.w(TAG, "fast model provider not found, speak original text")
            return text
        }

        return try {
            val provider = usageRecorder.wrap(
                providerManager.getProviderByType(providerSetting),
                UsageTag(UsageSource.TTS_SCRIPT),
            )
            val result = provider.generateText(
                providerSetting = providerSetting,
                messages = listOf(
                    UIMessage.system(SCRIPT_PROMPT),
                    UIMessage.user(text),
                ),
                params = TextGenerationParams(
                    model = model,
                    temperature = 0.2f,
                    customHeaders = model.customHeaders,
                    customBody = model.customBodies,
                ),
            )
            clean(result.message.toText()).ifBlank {
                Log.w(TAG, "empty script, speak original text")
                text
            }
        } catch (e: Exception) {
            Log.w(TAG, "script generation failed: ${e.message}", e)
            text
        }
    }

    /** モデルがコードフェンスや前後の引用で台本を包んだ場合だけ取り除く。 */
    private fun clean(raw: String): String {
        var result = raw.trim()
        if (result.startsWith("```") && result.endsWith("```")) {
            result = result.removePrefix("```").removeSuffix("```").trim()
            result = result.lineSequence().dropWhile { it.isBlank() }
                .let { lines ->
                    if (lines.firstOrNull()?.let { it.equals("text", ignoreCase = true) } == true) {
                        lines.drop(1).joinToString("\n")
                    } else lines.joinToString("\n")
                }
        }
        return result.trim('\n', ' ').trim('"', '\'')
    }

    private companion object {
        const val SCRIPT_PROMPT = """
あなたは Aniwaffle の読み上げ用台本ライターです。与えられた返答を、朗読用の台本に清書してください。

【絶対ルール】
- 出力は台本の本文だけ。説明・見出し・コードフェンス・注釈は一切書かない。
- 元の返答にない事実・セリフ・感情を追加しない。意味と言いたいことは変えない。
- 画面に表示される返答は別途そのまま使う。タグは台本にだけ付ける。
- タグ以外の文字（句読点、改行、引用符など）は元の返答をできるだけ保つ。

【Aniwaffle タグの公式ルール】
- 感情・話し方（必ず開始タグと終了タグのペア）: happy, sad, angry, afraid, disgusted, surprised, embarrassed, whispering, shouting
  例: <happy>嬉しいです。</happy> <whispering>ここだけの話ですが。</whispering>
- 人間音（角括弧、その位置で1音を挿入）: sighing, gasping, panting, sniffing, laughing, groaning, crying, coughing, licking
  例: [laughing] それでね、[sighing] 疲れたよ。
- 位置タグ（center, left:near, left:far, right:near, right:far）は Waffle Stereo 専用。通常は使わない。
- 入れ子の順は外側から position → emotion → delivery。感情タグ同士の入れ子や、<whispering><happy>…のように逆順は API が拒否する。
- 括弧記法 [happy] … [sad] … は代替手段。同じ台本でペアタグと括弧記法を混ぜない。
- 未知のタグ・閉じ忘れ・順序違反は 400 invalid_request になる。使うタグは上記のリストだけ。
- リテラルの [ < \ を読ませたい場合はバックスラッシュでエスケープする。

【公式のコツ】
- 最初は1文につきタグ1つ。効果の強さは声によって違う。
- 人間音は自然な場所に置く。笑った後の [laughing] のように、単語の途中に入れない。
- タグは「どう言うか」を色づけるだけ。「何を言うか」は変えない。言葉を感情に合わせて書き換えない。
- <aroused> と [panting] [licking] は成人音声が有効なワークスペースだけ。通常は使わない。
- 1回のリクエストは既定で500文字（トップアップ後は20,000文字）。長い文はアプリ側で分割するので、1文を長く書かない。
- 感情を強調しすぎない。元の返答が淡々としていればタグは最小限でよい。
"""
    }
}
