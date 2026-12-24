package app.nsfwkiller.patches.reddit

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.stringOption
import app.nsfwkiller.patches.shared.Constants.COMPATIBILITY_REDDIT
import app.nsfwkiller.patches.shared.Constants.EXTENSION_ARCHIVE
import app.nsfwkiller.patches.shared.Constants.PREFS_CLASS
import app.nsfwkiller.patches.shared.PatchSafety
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

@Suppress("unused")
val redditMediaFilterModePatch = patch(
    name = "Media filter mode",
    description = "Optional media filter: choose between an in-app toggle menu (tap 'Blur NSFW images' in Settings -> View Options), Following-only media (subscribed subreddits only), or Text-only mode.",
    default = false
) {
    compatibleWith(COMPATIBILITY_REDDIT)

    dependsOn(redditLockNsfwSettingsPatch)

    extendWith(EXTENSION_ARCHIVE)

    val mode by stringOption(
        key = "mode",
        default = "in_app",
        values = mapOf(
            "In-app toggle menu" to "in_app",
            "Following-only media" to "following_only",
            "Text-only mode" to "text_only"
        ),
        title = "Filter mode",
        description = "Select a single media filtering mode for Reddit posts (NSFW blur stays locked ON).",
        required = true
    )

    execute {
        when (mode) {
            "text_only" -> {
                LinkGetMediaFingerprint.method.addInstructions(
                    0,
                    """
                        const/4 p0, 0x0
                        return-object p0
                    """.trimIndent()
                )
                LinkGetPreviewFingerprint.method.addInstructions(
                    0,
                    """
                        const/4 p0, 0x0
                        return-object p0
                    """.trimIndent()
                )
                LinkGetMediaMetadataFingerprint.method.addInstructions(
                    0,
                    """
                        invoke-static {}, Ljava/util/Collections;->emptyMap()Ljava/util/Map;
                        move-result-object p0
                        return-object p0
                    """.trimIndent()
                )
                LinkIsVideoFingerprint.method.addInstructions(
                    0,
                    """
                        const/4 p0, 0x0
                        return p0
                    """.trimIndent()
                )
            }

            "following_only" -> {
                LinkGetMediaFingerprint.method.addInstructions(
                    0,
                    """
                        invoke-static { p0 }, $PREFS_CLASS->getRedditLinkMediaFollowingOnly(Ljava/lang/Object;)Ljava/lang/Object;
                        move-result-object p0
                        check-cast p0, Lcom/reddit/domain/model/LinkMedia;
                        return-object p0
                    """.trimIndent()
                )
                LinkGetPreviewFingerprint.method.addInstructions(
                    0,
                    """
                        invoke-static { p0 }, $PREFS_CLASS->getRedditLinkPreviewFollowingOnly(Ljava/lang/Object;)Ljava/lang/Object;
                        move-result-object p0
                        check-cast p0, Lcom/reddit/domain/model/Preview;
                        return-object p0
                    """.trimIndent()
                )
                LinkGetMediaMetadataFingerprint.method.addInstructions(
                    0,
                    """
                        invoke-static { p0 }, $PREFS_CLASS->getRedditLinkMediaMetadataFollowingOnly(Ljava/lang/Object;)Ljava/lang/Object;
                        move-result-object p0
                        check-cast p0, Ljava/util/Map;
                        return-object p0
                    """.trimIndent()
                )
                LinkIsVideoFingerprint.method.addInstructions(
                    0,
                    """
                        invoke-static { p0 }, $PREFS_CLASS->isRedditLinkVideoFollowingOnly(Ljava/lang/Object;)Z
                        move-result p0
                        return p0
                    """.trimIndent()
                )
            }

            else -> {
                // "in_app": unlock Blur NSFW row via triplet match so tapping opens the dialog while blur stays ON.
                val blurSwitch = BlurNsfwSettingsSwitchFingerprint.methodOrNull
                if (blurSwitch != null) {
                    val triplet = PatchSafety.findLockSwitchTriplet(blurSwitch)
                    if (triplet != null) {
                        blurSwitch.replaceInstruction(triplet.first, "const/4 p1, 0x1")
                        blurSwitch.replaceInstruction(triplet.second, "const/4 p3, 0x1")
                    } else {
                        LOGGER.warning("Lock switch triplet not found in BlurNsfwSettingsSwitchFingerprint; skipping switch unlock.")
                    }
                } else {
                    LOGGER.warning("BlurNsfwSettingsSwitchFingerprint not found on this Reddit version; skipping switch unlock.")
                }

                val blurCoroutine = BlurNsfwSwitchCoroutineFingerprint.methodOrNull
                if (blurCoroutine != null) {
                    val unitFieldRef = PatchSafety.findUnitFieldRef(blurCoroutine)
                    if (unitFieldRef != null) {
                        blurCoroutine.addInstructions(
                            0,
                            """
                                invoke-static {}, $PREFS_CLASS->showSettingsDialog()V
                                sget-object v0, $unitFieldRef
                                return-object v0
                            """.trimIndent()
                        )
                    } else {
                        LOGGER.warning("Kotlin Unit field not found in BlurNsfwSwitchCoroutineFingerprint; skipping coroutine hook to avoid NoClassDefFoundError.")
                    }
                } else {
                    LOGGER.warning("BlurNsfwSwitchCoroutineFingerprint did not match this Reddit version; in-app dialog trigger unavailable.")
                }

                LinkGetMediaFingerprint.method.addInstructions(
                    0,
                    """
                        invoke-static { p0 }, $PREFS_CLASS->getRedditLinkMedia(Ljava/lang/Object;)Ljava/lang/Object;
                        move-result-object p0
                        check-cast p0, Lcom/reddit/domain/model/LinkMedia;
                        return-object p0
                    """.trimIndent()
                )
                LinkGetPreviewFingerprint.method.addInstructions(
                    0,
                    """
                        invoke-static { p0 }, $PREFS_CLASS->getRedditLinkPreview(Ljava/lang/Object;)Ljava/lang/Object;
                        move-result-object p0
                        check-cast p0, Lcom/reddit/domain/model/Preview;
                        return-object p0
                    """.trimIndent()
                )
                LinkGetMediaMetadataFingerprint.method.addInstructions(
                    0,
                    """
                        invoke-static { p0 }, $PREFS_CLASS->getRedditLinkMediaMetadata(Ljava/lang/Object;)Ljava/lang/Object;
                        move-result-object p0
                        check-cast p0, Ljava/util/Map;
                        return-object p0
                    """.trimIndent()
                )
                LinkIsVideoFingerprint.method.addInstructions(
                    0,
                    """
                        invoke-static { p0 }, $PREFS_CLASS->isRedditLinkVideo(Ljava/lang/Object;)Z
                        move-result p0
                        return p0
                    """.trimIndent()
                )
            }
        }
    }
}
