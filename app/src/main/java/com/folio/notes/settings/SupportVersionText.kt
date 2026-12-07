package com.folio.notes.settings

internal object SupportVersionText {
    fun displayName(versionName: String?): String = versionName?.takeUnless { it.isBlank() } ?: "unknown"

    fun format(versionName: String?, versionCode: Long?, androidApiLevel: Int): String =
        "Folio version: ${displayName(versionName)}\nVersion code: ${versionCode ?: "unknown"}\nAndroid API level: $androidApiLevel"
}
