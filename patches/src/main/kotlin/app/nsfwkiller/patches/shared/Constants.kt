package app.nsfwkiller.patches.shared

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility

object Constants {
    const val EXTENSION_ARCHIVE = "extensions/nsfwkiller.mpe"
    const val PREFS_CLASS = "Lapp/nsfwkiller/extension/NsfwKillerPrefs;"
    const val X_SENSITIVE_HELPER_CLASS = "Lapp/nsfwkiller/extension/XSensitiveMediaHelper;"

    val COMPATIBILITY_TWITTER = Compatibility(
        name = "X",
        packageName = "com.twitter.android",
        apkFileType = ApkFileType.APKM,
        appIconColor = 0x000000,
        targets = listOf(
            AppTarget(
                version = null,
                isExperimental = true
            ),
            AppTarget(
                version = "12.53.0-prod.01"
            )
        )
    )

    val COMPATIBILITY_REDDIT = Compatibility(
        name = "Reddit",
        packageName = "com.reddit.frontpage",
        apkFileType = ApkFileType.APKM,
        appIconColor = 0xFF4500,
        targets = listOf(
            AppTarget(
                version = null,
                isExperimental = true
            ),
            AppTarget(
                version = "2026.51.0"
            )
        )
    )
}
