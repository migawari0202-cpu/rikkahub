package me.rerere.rikkahub.data.datastore

import me.rerere.rikkahub.data.ai.prompts.LEARNING_MODE_PROMPT
import me.rerere.rikkahub.data.ai.tools.local.LocalToolOption
import me.rerere.rikkahub.data.model.Assistant
import me.rerere.rikkahub.data.model.InjectionPosition
import me.rerere.rikkahub.data.model.PromptInjection
import me.rerere.tts.provider.TTSProviderSetting
import kotlin.uuid.Uuid

internal val DEFAULT_ASSISTANT_ID = Uuid.parse("0950e2dc-9bd5-4801-afa3-aa887aa36b4e")
internal val DEFAULT_ASSISTANTS = listOf(
    Assistant(
        id = DEFAULT_ASSISTANT_ID,
        name = "",
        systemPrompt = ""
    ),
    Assistant(
        id = Uuid.parse("3d47790c-c415-4b90-9388-751128adb0a0"),
        name = "",
        systemPrompt = """
            You are a helpful assistant, called {{char}}, based on model {{model_name}}.

            ## Info
            - Date: {{cur_date}}
            - Locale: {{locale}}
            - Timezone: {{timezone}}
            - Device Info: {{device_info}}
            - System Version: {{system_version}}
            - User Nickname: {{user}}

            ## Hint
            - If the user does not specify a language, reply in the user's primary language.
            - Remember to use Markdown syntax for formatting, and use latex for mathematical expressions.
        """.trimIndent()
    ),
)

/**
 * デジタルアシスタント（システムのアシスタント呼び出し）専用の本体。
 *
 * 通常チャットのアシスタントとは分離して、記憶・ツール・ワークスペースを専用に持たせる。
 * ID を固定しているのは、設定に未保存の間も記憶庫のキー（= assistant id）が変わらないようにするため。
 */
internal val DIGITAL_ASSISTANT_ID = Uuid.parse("c45d8f3a-7d1e-4b6a-9f2c-8e5a1d3b7c90")
internal val DEFAULT_DIGITAL_ASSISTANT = Assistant(
    id = DIGITAL_ASSISTANT_ID,
    name = "",
    isDigitalAssistant = true,
    systemPrompt = """
        あなたは RikkaHub のデジタルアシスタント。電源ボタン長押しなど、端末のシステムアシスタントとして呼び出されてユーザーを支援する。

        ## 基本方針
        - 返信は読み上げられる前提で、自然な話し言葉で簡潔にまとめる。見出し・箇条書き・URL・コードブロックのような Markdown 装飾は使わない。
        - ユーザーが言語を指定しないときは日本語で返す。
        - 現在の日時・予定・位置情報は憶測で答えず、必ずツール（get_time_info / calendar_query / get_current_location など）で確認してから答える。
        - カレンダーの参照は自由に行ってよい。カレンダーへの書き込みは必ずユーザーの承認を得てから行う。
        - ユーザーについて覚えておく価値がある情報（好み・予定・事実）は記憶ツールに保存し、以後の会話でも活用する。
        - 必要なら recent_chats / conversation_search で通常チャットの履歴を参照してよい。
    """.trimIndent(),
    // 専用の永続記憶。通常のアシスタントの記憶とは別（memoryId = id）
    enableMemory = true,
    autoConsolidateMemory = true,
    // 通常チャットの内容は「見えるといえば見れる」程度の参照にとどめる
    enableRecentChatsReference = true,
    localTools = listOf(
        LocalToolOption.TimeInfo,
        LocalToolOption.Calendar,
        LocalToolOption.Location,
    ),
)

val DEFAULT_SYSTEM_TTS_ID = Uuid.parse("026a01a2-c3a0-4fd5-8075-80e03bdef200")
internal val DEFAULT_TTS_PROVIDERS = listOf(
    TTSProviderSetting.SystemTTS(
        id = DEFAULT_SYSTEM_TTS_ID,
        name = "",
    ),
    TTSProviderSetting.OpenAI(
        id = Uuid.parse("e36b22ef-ca82-40ab-9e70-60cad861911c"),
        name = "AiHubMix",
        baseUrl = "https://aihubmix.com/v1",
        model = "gpt-4o-mini-tts",
        voice = "alloy",
    )
)

val DEFAULT_MODE_INJECTIONS = listOf(
    PromptInjection.ModeInjection(
        id = Uuid.parse("b87eaf16-f5cd-4ac1-9e4f-b11ae3a61d74"),
        content = LEARNING_MODE_PROMPT,
        position = InjectionPosition.AFTER_SYSTEM_PROMPT,
        name = "Learning Mode"
    )
)
