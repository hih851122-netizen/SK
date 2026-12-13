package com.example.core

import java.util.Locale

enum class SkAiLanguage(
    val code: String,
    val displayName: String,
    val nativeLabel: String,
    val speechLocaleTag: String,
    val ttsFallbackTag: String,
    val isRtl: Boolean,
    val dialectGuidance: String
) {
    EN(
        code = "EN",
        displayName = "English",
        nativeLabel = "English",
        speechLocaleTag = "en-US",
        ttsFallbackTag = "en-US",
        isRtl = false,
        dialectGuidance = "Respond in clear, natural English."
    ),
    UR(
        code = "UR",
        displayName = "Urdu",
        nativeLabel = "اردو",
        speechLocaleTag = "ur-PK",
        ttsFallbackTag = "ur-PK",
        isRtl = true,
        dialectGuidance = "Respond in natural, respectful Pakistani Urdu (Nastaliq script)."
    ),
    ROMAN_URDU(
        code = "ROMAN_URDU",
        displayName = "Roman Urdu",
        nativeLabel = "Roman Urdu",
        speechLocaleTag = "ur-PK",
        ttsFallbackTag = "en-IN",
        isRtl = false,
        dialectGuidance = "Respond in natural conversational Roman Urdu (Latin script, Pakistani phrasing)."
    ),
    HI(
        code = "HI",
        displayName = "Hindi",
        nativeLabel = "हिन्दी",
        speechLocaleTag = "hi-IN",
        ttsFallbackTag = "hi-IN",
        isRtl = false,
        dialectGuidance = "Respond in natural, clear Hindi (Devanagari script)."
    ),
    AR(
        code = "AR",
        displayName = "Arabic",
        nativeLabel = "العربية",
        speechLocaleTag = "ar-SA",
        ttsFallbackTag = "ar-SA",
        isRtl = true,
        dialectGuidance = "Respond in clear, polite Modern Standard Arabic."
    ),
    PS_YOUSAFZAI(
        code = "PS_YOUSAFZAI",
        displayName = "Pashto (Yousafzai / Peshawari)",
        nativeLabel = "پښتو (یوسفزۍ / پېښوري)",
        speechLocaleTag = "ps-PK",
        ttsFallbackTag = "ps-PK",
        isRtl = true,
        dialectGuidance = "Respond in Pakistani Pashto — Yousafzai / Peshawari dialect (Northern/Eastern Pashto: use 'خ' for 'ښ' where appropriate, e.g., پښتو/پختو pronunciation, 'څنګه یې', 'سمه ده', 'زه', 'ته')."
    ),
    PS_KANDAHARI(
        code = "PS_KANDAHARI",
        displayName = "Pashto (Southern / Kandahari)",
        nativeLabel = "پښتو (کندهارۍ / سوېلي)",
        speechLocaleTag = "ps-AF",
        ttsFallbackTag = "ps-AF",
        isRtl = true,
        dialectGuidance = "Respond in Southern Pashto — Kandahari dialect (preserve retroflex 'ښ' [ʂ] and 'ږ' [ʐ] forms, Kandahari vocabulary & grammar, e.g., 'څنګه یاست / څنګه یې', 'زما', 'کندهارۍ لهجه')."
    );

    fun toSpeechLocale(): Locale = Locale.forLanguageTag(speechLocaleTag)

    companion object {
        fun fromCode(code: String?): SkAiLanguage =
            entries.firstOrNull { it.code == code } ?: EN
    }
}

enum class PashtoDialect(val code: String, val label: String, val language: SkAiLanguage) {
    YOUSAFZAI("YOUSAFZAI", "Yousafzai / Peshawari", SkAiLanguage.PS_YOUSAFZAI),
    KANDAHARI("KANDAHARI", "Southern / Kandahari", SkAiLanguage.PS_KANDAHARI);

    companion object {
        fun fromCode(code: String?): PashtoDialect =
            entries.firstOrNull { it.code == code } ?: YOUSAFZAI
    }
}

data class LanguageSpeechTestResult(
    val language: SkAiLanguage,
    val sttSupported: Boolean,
    val ttsAvailabilityCode: Int,
    val ttsStatusLabel: String,
    val honestDisclosure: String
)

object LanguageCapabilities {
    fun buildHonestSpeechReport(
        language: SkAiLanguage,
        sttAvailableOnDevice: Boolean,
        ttsSupportStatus: Int
    ): LanguageSpeechTestResult {
        val ttsLabel = when {
            ttsSupportStatus >= 0 -> "Engine voice data available (code $ttsSupportStatus)"
            ttsSupportStatus == -1 -> "Missing TTS language pack on device"
            ttsSupportStatus == -2 -> "Language not supported by active Android TTS engine"
            else -> "TTS engine not ready"
        }
        val disclosure = when (language) {
            SkAiLanguage.PS_YOUSAFZAI, SkAiLanguage.PS_KANDAHARI ->
                "AI text understanding and generation support ${language.displayName} natively via Gemini. " +
                    "On-device Android SpeechRecognizer and TextToSpeech quality varies by OEM voice packs; " +
                    "if device TTS lacks '${language.speechLocaleTag}', SK AI discloses the fallback honestly rather than claiming identical audio quality."
            SkAiLanguage.ROMAN_URDU ->
                "Roman Urdu uses Latin script text understanding via Gemini; voice input maps via Urdu/English recognition."
            else ->
                if (ttsSupportStatus >= 0 && sttAvailableOnDevice) {
                    "Both on-device Speech-to-Text and Text-to-Speech are supported on this device."
                } else {
                    "AI text reasoning is active; check device Google Speech Services / TTS packs for full offline audio."
                }
        }
        return LanguageSpeechTestResult(
            language = language,
            sttSupported = sttAvailableOnDevice,
            ttsAvailabilityCode = ttsSupportStatus,
            ttsStatusLabel = ttsLabel,
            honestDisclosure = disclosure
        )
    }
}
