package app.nsfwkiller.patches.reddit

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.patch
import app.nsfwkiller.patches.shared.Constants.COMPATIBILITY_REDDIT
import app.nsfwkiller.patches.shared.Constants.EXTENSION_ARCHIVE
import app.nsfwkiller.patches.shared.Constants.PREFS_CLASS
import app.nsfwkiller.patches.shared.PatchSafety
import java.util.logging.Logger

private val LOGGER = Logger.getLogger("MorpheNSFW")

private val REDDIT_FOLLOWING_METHODS = setOf(
    "getRedditLinkMediaFollowingOnly",
    "getRedditLinkPreviewFollowingOnly",
    "getRedditLinkMediaMetadataFollowingOnly",
    "isRedditLinkVideoFollowingOnly"
)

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
val redditTextOnlyModePatch = patch(
    name = "Text-only mode",
    description = "Optional mode: removes all images, videos, and media previews from Reddit posts so only text posts are shown.",
    default = false
) {
    compatibleWith(COMPATIBILITY_REDDIT)

    execute {
        // Text-only has highest precedence among optional media filters.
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
                invoke-static {}, Lkotlin/collections/MapsKt;->emptyMap()Ljava/util/Map;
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
}

@Suppress("unused")
val redditFollowingOnlyMediaPatch = patch(
    name = "Following-only media",
    description = "Optional mode: shows images and videos only from subreddits you are subscribed to. Unjoined subreddits render as text-only.",
    default = false
) {
    compatibleWith(COMPATIBILITY_REDDIT)

    extendWith(EXTENSION_ARCHIVE)

    execute {
        // Respect higher-priority Text-only mode if already applied on these getters.
        if (!PatchSafety.hasRedditDirectTextOnlyReturn(LinkGetMediaFingerprint.method)) {
            LinkGetMediaFingerprint.method.addInstructions(
                0,
                """
                    invoke-static { p0 }, $PREFS_CLASS->getRedditLinkMediaFollowingOnly(Ljava/lang/Object;)Ljava/lang/Object;
                    move-result-object p0
                    check-cast p0, Lcom/reddit/domain/model/LinkMedia;
                    return-object p0
                """.trimIndent()
            )
        }

        if (!PatchSafety.hasRedditDirectTextOnlyReturn(LinkGetPreviewFingerprint.method)) {
            LinkGetPreviewFingerprint.method.addInstructions(
                0,
                """
                    invoke-static { p0 }, $PREFS_CLASS->getRedditLinkPreviewFollowingOnly(Ljava/lang/Object;)Ljava/lang/Object;
                    move-result-object p0
                    check-cast p0, Lcom/reddit/domain/model/Preview;
                    return-object p0
                """.trimIndent()
            )
        }

        if (!PatchSafety.hasRedditDirectTextOnlyReturn(LinkGetMediaMetadataFingerprint.method)) {
            LinkGetMediaMetadataFingerprint.method.addInstructions(
                0,
                """
                    invoke-static { p0 }, $PREFS_CLASS->getRedditLinkMediaMetadataFollowingOnly(Ljava/lang/Object;)Ljava/lang/Object;
                    move-result-object p0
                    check-cast p0, Ljava/util/Map;
                    return-object p0
                """.trimIndent()
            )
        }

        if (!PatchSafety.hasRedditDirectTextOnlyReturn(LinkIsVideoFingerprint.method)) {
            LinkIsVideoFingerprint.method.addInstructions(
                0,
                """
                    invoke-static { p0 }, $PREFS_CLASS->isRedditLinkVideoFollowingOnly(Ljava/lang/Object;)Z
                    move-result p0
                    return p0
                """.trimIndent()
            )
        }
    }
}

@Suppress("unused")
val redditInAppModeSettingsPatch = patch(
    name = "In-app mode settings",
    description = "Optional: tapping 'Blur NSFW images' in Reddit Settings -> View Options opens an in-app menu to toggle Text-only mode and Following-only media (NSFW blur stays locked ON).",
    default = false
) {
    compatibleWith(COMPATIBILITY_REDDIT)

    dependsOn(redditLockNsfwSettingsPatch)

    extendWith(EXTENSION_ARCHIVE)

    execute {
        // 1. Re-enable the Blur NSFW switch row by matching the exact injected triplet
        //    (p1=0, p2=1, p3=0) rather than assuming fixed instruction indices 0 and 2.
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

        // 2. Intercept switch coroutine to open Morphe NSFW Killer Modes dialog instead of changing blur_nsfw
        val blurCoroutine = BlurNsfwSwitchCoroutineFingerprint.methodOrNull
        if (blurCoroutine != null) {
            blurCoroutine.addInstructions(
                0,
                """
                    invoke-static {}, $PREFS_CLASS->showSettingsDialog()V
                    sget-object v0, Lkotlin/Unit;->a:Lkotlin/Unit;
                    return-object v0
                """.trimIndent()
            )
        } else {
            LOGGER.warning("BlurNsfwSwitchCoroutineFingerprint did not match this Reddit version; in-app dialog trigger unavailable.")
        }

        // 3. Enforce runtime Text-only / Following-only preferences only if no higher-priority
        //    static mode (Text-only / Following-only) already hooked the getter.
        if (!PatchSafety.hasRedditDirectTextOnlyReturn(LinkGetMediaFingerprint.method) &&
            !PatchSafety.hasInvokeTo(LinkGetMediaFingerprint.method, PREFS_CLASS, REDDIT_FOLLOWING_METHODS)
        ) {
            LinkGetMediaFingerprint.method.addInstructions(
                0,
                """
                    invoke-static { p0 }, $PREFS_CLASS->getRedditLinkMedia(Ljava/lang/Object;)Ljava/lang/Object;
                    move-result-object p0
                    check-cast p0, Lcom/reddit/domain/model/LinkMedia;
                    return-object p0
                """.trimIndent()
            )
        }

        if (!PatchSafety.hasRedditDirectTextOnlyReturn(LinkGetPreviewFingerprint.method) &&
            !PatchSafety.hasInvokeTo(LinkGetPreviewFingerprint.method, PREFS_CLASS, REDDIT_FOLLOWING_METHODS)
        ) {
            LinkGetPreviewFingerprint.method.addInstructions(
                0,
                """
                    invoke-static { p0 }, $PREFS_CLASS->getRedditLinkPreview(Ljava/lang/Object;)Ljava/lang/Object;
                    move-result-object p0
                    check-cast p0, Lcom/reddit/domain/model/Preview;
                    return-object p0
                """.trimIndent()
            )
        }

        if (!PatchSafety.hasRedditDirectTextOnlyReturn(LinkGetMediaMetadataFingerprint.method) &&
            !PatchSafety.hasInvokeTo(LinkGetMediaMetadataFingerprint.method, PREFS_CLASS, REDDIT_FOLLOWING_METHODS)
        ) {
            LinkGetMediaMetadataFingerprint.method.addInstructions(
                0,
                """
                    invoke-static { p0 }, $PREFS_CLASS->getRedditLinkMediaMetadata(Ljava/lang/Object;)Ljava/lang/Object;
                    move-result-object p0
                    check-cast p0, Ljava/util/Map;
                    return-object p0
                """.trimIndent()
            )
        }

        if (!PatchSafety.hasRedditDirectTextOnlyReturn(LinkIsVideoFingerprint.method) &&
            !PatchSafety.hasInvokeTo(LinkIsVideoFingerprint.method, PREFS_CLASS, REDDIT_FOLLOWING_METHODS)
        ) {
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
