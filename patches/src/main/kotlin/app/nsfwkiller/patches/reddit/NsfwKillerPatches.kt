package app.nsfwkiller.patches.reddit

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.patch
import app.nsfwkiller.patches.shared.Constants.COMPATIBILITY_REDDIT
import java.util.logging.Logger

private val LOGGER = Logger.getLogger("MorpheNSFW")

@Suppress("unused")
val redditForceHideNsfwPatch = patch(
    name = "Force hide NSFW content",
    description = "Forces 'Show NSFW (18+)' OFF and 'Blur NSFW images' ON for both logged-in and Anonymous/Incognito sessions.",
    default = true
) {
    compatibleWith(COMPATIBILITY_REDDIT)

    execute {
        AccountPrefsOver18Fingerprint.method.addInstructions(
            0,
            """
                const/4 v0, 0x0
                return v0
            """.trimIndent()
        )

        AccountPrefsSearchOver18Fingerprint.method.addInstructions(
            0,
            """
                const/4 v0, 0x0
                return v0
            """.trimIndent()
        )

        AccountPrefsNoProfanityFingerprint.method.addInstructions(
            0,
            """
                const/4 v0, 0x1
                return v0
            """.trimIndent()
        )

        AccountPrefsHideProfileNsfwFingerprint.method.addInstructions(
            0,
            """
                const/4 v0, 0x1
                return v0
            """.trimIndent()
        )

        PrefRepoIsOver18Fingerprint.method.addInstructions(
            0,
            """
                const/4 v0, 0x0
                return v0
            """.trimIndent()
        )

        PrefRepoIsBlurNsfwFingerprint.method.addInstructions(
            0,
            """
                const/4 v0, 0x1
                return v0
            """.trimIndent()
        )
    }
}

@Suppress("unused")
val redditLockNsfwSettingsPatch = patch(
    name = "Lock NSFW settings toggles",
    description = "Disables the 'Show NSFW (18+)' and 'Blur NSFW images' switches in Reddit Settings so they cannot be turned off.",
    default = true
) {
    compatibleWith(COMPATIBILITY_REDDIT)

    execute {
        val over18Handler = Over18SettingsEventHandlerFingerprint.methodOrNull
            ?: Over18SettingsEventHandlerFallbackFingerprint.methodOrNull
            ?: Over18SettingsStringAnchorFingerprint.methodOrNull
        val blurSwitch = BlurNsfwSettingsSwitchFingerprint.methodOrNull

        if (over18Handler == null && blurSwitch == null) {
            throw PatchException(
                "Neither 'Show NSFW (18+)' nor 'Blur NSFW images' settings toggle matched on this Reddit version."
            )
        }

        // Ignore all toggle events on the "Show NSFW (18+)" settings screen when matched.
        if (over18Handler != null) {
            over18Handler.addInstructions(
                0,
                """
                    return-void
                """.trimIndent()
            )
        } else {
            LOGGER.warning(
                "Over18SettingsEventHandlerFingerprint did not match this Reddit version; " +
                    "keeping 'Blur NSFW images' locked and relying on 'Force hide NSFW content' for Over-18."
            )
        }

        // Lock the "Blur NSFW images" switch: over18=false, blurNsfw=true, enabled=false.
        if (blurSwitch != null) {
            blurSwitch.addInstructions(
                0,
                """
                    const/4 p1, 0x0
                    const/4 p2, 0x1
                    const/4 p3, 0x0
                """.trimIndent()
            )
        } else {
            LOGGER.warning("BlurNsfwSettingsSwitchFingerprint did not match this Reddit version.")
        }
    }
}
