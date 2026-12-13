package com.example.data.model

enum class FeatureStatus(val label: String) {
    AVAILABLE("Available"),
    DEVICE_DEPENDENT("Device / Policy Dependent"),
    FUTURE("Future Architecture")
}

data class FeatureSpecEntry(
    val name: String,
    val implementation: String,
    val permissions: String,
    val apis: String,
    val status: FeatureStatus,
    val limitations: String
)

object FeatureCatalog {
    val studySubjects = listOf(
        "Mathematics",
        "Physics",
        "Chemistry",
        "Computer Science",
        "English",
        "Urdu",
        "Pashto",
        "Programming",
        "Microsoft Excel",
        "General Knowledge"
    )

    val codingLanguages = listOf(
        "Python",
        "Kotlin / Android",
        "JavaScript",
        "HTML / CSS",
        "C++",
        "SQL / Databases",
        "REST API / FastAPI"
    )

    val trackingMatrix: List<FeatureSpecEntry> = listOf(
        FeatureSpecEntry(
            name = "AI Brain & Deep Reasoning",
            implementation = "Firebase AI Logic streaming (gemini-4-hydrogen + gemini-4-argon + gemini-3.5-flash-lite failover)",
            permissions = "INTERNET",
            apis = "Firebase AI Logic, App Check",
            status = FeatureStatus.AVAILABLE,
            limitations = "Requires active internet & App Check attestation"
        ),
        FeatureSpecEntry(
            name = "Voice Assistant & Waveform",
            implementation = "Android SpeechRecognizer + TextToSpeech + RMS dB live waveform + interruption",
            permissions = "RECORD_AUDIO",
            apis = "SpeechRecognizer, TextToSpeech",
            status = FeatureStatus.DEVICE_DEPENDENT,
            limitations = "Offline/dialect accuracy depends on installed Google Speech/TTS packs; speaker ID is an assistive signal only"
        ),
        FeatureSpecEntry(
            name = "Multilingual & Dual Pashto Dialects",
            implementation = "EN, UR, Roman Urdu, HI, AR, Pashto Yousafzai (ps-PK), Pashto Kandahari (ps-AF) + dialect tester",
            permissions = "INTERNET, RECORD_AUDIO (voice)",
            apis = "Gemini Multilingual + Android Locale STT/TTS",
            status = FeatureStatus.DEVICE_DEPENDENT,
            limitations = "Gemini text fluency is full; OEM Android TTS packs may lack ps-PK/ps-AF voices"
        ),
        FeatureSpecEntry(
            name = "Camera, Vision & OCR",
            implementation = "CameraX live preview + capture + PickVisualMedia + Gemini multimodal vision",
            permissions = "CAMERA (Photo Picker uses zero storage permissions)",
            apis = "CameraX, Photo Picker, Gemini Multimodal",
            status = FeatureStatus.AVAILABLE,
            limitations = "Inline image uploads kept under 20MB"
        ),
        FeatureSpecEntry(
            name = "Personal Memory & History",
            implementation = "User-approved Firestore memory vault + conversation search, star, summarize, delete",
            permissions = "INTERNET",
            apis = "Firebase Auth (Google Sign-In), Cloud Firestore",
            status = FeatureStatus.AVAILABLE,
            limitations = "Requires Google Sign-In; user controls all edits & deletions"
        ),
        FeatureSpecEntry(
            name = "Internet Research & Source Verification",
            implementation = "Live OkHttp web/Wikipedia/DuckDuckGo fetch + URL reader + Gemini fact/estimate synthesis",
            permissions = "INTERNET",
            apis = "OkHttp, Firebase AI Logic",
            status = FeatureStatus.AVAILABLE,
            limitations = "Paywalled or JS-only sites may block raw HTML fetch"
        ),
        FeatureSpecEntry(
            name = "Education / Study Mode",
            implementation = "10 subjects, structured JSON MCQs/short/long Qs, answer grading & progress tracking",
            permissions = "INTERNET",
            apis = "Gemini Structured Schema + Firestore",
            status = FeatureStatus.AVAILABLE,
            limitations = "AI-generated quizzes should be reviewed for exam boards"
        ),
        FeatureSpecEntry(
            name = "Secretary, Tasks & Alarms",
            implementation = "Tasks, reminders, meetings, habits, diary, AlarmManager + ACTION_SET_ALARM + Notifications",
            permissions = "POST_NOTIFICATIONS, SCHEDULE_EXACT_ALARM",
            apis = "AlarmManager, AlarmClock, NotificationCompat, Firestore",
            status = FeatureStatus.DEVICE_DEPENDENT,
            limitations = "Exact alarms depend on Android 13+ user exact-alarm permission & OEM battery optimization"
        ),
        FeatureSpecEntry(
            name = "Phone Call & Message Assistant",
            implementation = "Zero-permission Dialer launch, call notes/reminders, authorized transcript summary, ACTION_SEND composer with confirmation",
            permissions = "None mandatory (Play-compliant)",
            apis = "ACTION_DIAL, ACTION_SEND, Gemini",
            status = FeatureStatus.DEVICE_DEPENDENT,
            limitations = "Android prohibits silent call recording & non-default dialers from reading private call audio/logs"
        ),
        FeatureSpecEntry(
            name = "Device & Smart Home Control",
            implementation = "Settings panels (Wi-Fi, Bluetooth, Notifications), Camera, Web, Voice Command / Smart Home launcher",
            permissions = "CAMERA (for in-app camera)",
            apis = "Android Settings Intents, PackageManager",
            status = FeatureStatus.DEVICE_DEPENDENT,
            limitations = "Android blocks third-party apps from toggling system Wi-Fi/Bluetooth radios directly on API 29+"
        ),
        FeatureSpecEntry(
            name = "AI Image & Content Studio",
            implementation = "Gemini Nano Banana 2.1 image gen/edit + YouTube/TikTok/Facebook copy & scripts + FileProvider share",
            permissions = "INTERNET",
            apis = "gemini-nano-banana-2.1, Photo Picker, FileProvider",
            status = FeatureStatus.DEVICE_DEPENDENT,
            limitations = "Image generation requires Firebase Blaze plan; video generation requires external video provider"
        ),
        FeatureSpecEntry(
            name = "File Management (PDF/CSV/TXT/Office)",
            implementation = "SAF OpenDocument/CreateDocument + Android PdfDocument generator + Gemini summarizer",
            permissions = "None (Zero-permission Storage Access Framework)",
            apis = "SAF, android.graphics.pdf.PdfDocument",
            status = FeatureStatus.AVAILABLE,
            limitations = "DOCX/XLSX/PPTX export uses interoperable RTF/CSV/HTML formats cleanly without proprietary binaries"
        ),
        FeatureSpecEntry(
            name = "Business & Finance Ledger",
            implementation = "P&L tracker, budget/savings ledger, AI financial assumptions & planning",
            permissions = "INTERNET",
            apis = "Firestore, Gemini",
            status = FeatureStatus.AVAILABLE,
            limitations = "Never executes payments or trades; educational & planning calculations only"
        ),
        FeatureSpecEntry(
            name = "Autonomous AI Agent",
            implementation = "Structured multi-step planning, approval gate, tool execution, WorkManager background scheduling",
            permissions = "POST_NOTIFICATIONS",
            apis = "Gemini Structured Schema, WorkManager, Firestore",
            status = FeatureStatus.AVAILABLE,
            limitations = "Sensitive steps require explicit user approval before execution"
        ),
        FeatureSpecEntry(
            name = "Security, Keystore & Biometrics",
            implementation = "Google Sign-In, BiometricPrompt, SHA-256 PIN lock, AES-256 Keystore vault, Data Export/Delete",
            permissions = "USE_BIOMETRIC",
            apis = "CredentialManager, BiometricPrompt, AndroidKeyStore",
            status = FeatureStatus.AVAILABLE,
            limitations = "Biometric prompt requires enrolled device biometrics"
        ),
        FeatureSpecEntry(
            name = "Future Roadmap Modules",
            implementation = "Extensible interfaces for screen understanding (MediaProjection), live video stream, on-device Gemini Nano, laptop sync",
            permissions = "Future explicit consent",
            apis = "MediaProjection / AICore / FastAPI Backend",
            status = FeatureStatus.FUTURE,
            limitations = "Architecturally separated; not activated without explicit future OS/backend provisioning"
        )
    )
}
