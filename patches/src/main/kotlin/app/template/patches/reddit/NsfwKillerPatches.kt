package app.template.patches.reddit

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.patch
import app.template.patches.shared.Constants.COMPATIBILITY_REDDIT
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction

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
        // Ignore all toggle events on the "Show NSFW (18+)" settings screen.
        Over18SettingsEventHandlerFingerprint.method.addInstructions(
            0,
            """
                return-void
            """.trimIndent()
        )

        // Lock the "Blur NSFW images" switch: over18=false, blurNsfw=true, enabled=false.
        BlurNsfwSettingsSwitchFingerprint.method.addInstructions(
            0,
            """
                const/4 p1, 0x0
                const/4 p2, 0x1
                const/4 p3, 0x0
            """.trimIndent()
        )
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

    extendWith("extensions/extension.mpe")

    execute {
        LinkGetMediaFingerprint.method.addInstructions(
            0,
            """
                invoke-static { p0 }, Lapp/template/extension/NsfwKillerPrefs;->getRedditLinkMediaFollowingOnly(Ljava/lang/Object;)Ljava/lang/Object;
                move-result-object p0
                check-cast p0, Lcom/reddit/domain/model/LinkMedia;
                return-object p0
            """.trimIndent()
        )

        LinkGetPreviewFingerprint.method.addInstructions(
            0,
            """
                invoke-static { p0 }, Lapp/template/extension/NsfwKillerPrefs;->getRedditLinkPreviewFollowingOnly(Ljava/lang/Object;)Ljava/lang/Object;
                move-result-object p0
                check-cast p0, Lcom/reddit/domain/model/Preview;
                return-object p0
            """.trimIndent()
        )

        LinkGetMediaMetadataFingerprint.method.addInstructions(
            0,
            """
                invoke-static { p0 }, Lapp/template/extension/NsfwKillerPrefs;->getRedditLinkMediaMetadataFollowingOnly(Ljava/lang/Object;)Ljava/lang/Object;
                move-result-object p0
                check-cast p0, Ljava/util/Map;
                return-object p0
            """.trimIndent()
        )

        LinkIsVideoFingerprint.method.addInstructions(
            0,
            """
                invoke-static { p0 }, Lapp/template/extension/NsfwKillerPrefs;->isRedditLinkVideoFollowingOnly(Ljava/lang/Object;)Z
                move-result p0
                return p0
            """.trimIndent()
        )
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

    extendWith("extensions/extension.mpe")

    execute {
        // 1. Re-enable the Blur NSFW switch row so tapping it triggers our menu (blur stays locked ON)
        // redditLockNsfwSettingsPatch added 3 instructions at 0..2: p1=0, p2=1, p3=0
        // Set p1=1 & p3=1 so z4 (z3 && z) is true inside this composable only; over18 stays FALSE everywhere else.
        BlurNsfwSettingsSwitchFingerprint.method.replaceInstruction(0, "const/4 p1, 0x1")
        BlurNsfwSettingsSwitchFingerprint.method.replaceInstruction(2, "const/4 p3, 0x1")

        // 2. Intercept switch coroutine to open Morphe NSFW Killer Modes dialog instead of changing blur_nsfw
        BlurNsfwSwitchCoroutineFingerprint.method.addInstructions(
            0,
            """
                invoke-static {}, Lapp/template/extension/NsfwKillerPrefs;->showSettingsDialog()V
                sget-object v0, Lkotlin/Unit;->a:Lkotlin/Unit;
                return-object v0
            """.trimIndent()
        )

        // 3. Enforce runtime Text-only / Following-only preferences on Link media (1 register: p0 only)
        LinkGetMediaFingerprint.method.addInstructions(
            0,
            """
                invoke-static { p0 }, Lapp/template/extension/NsfwKillerPrefs;->getRedditLinkMedia(Ljava/lang/Object;)Ljava/lang/Object;
                move-result-object p0
                check-cast p0, Lcom/reddit/domain/model/LinkMedia;
                return-object p0
            """.trimIndent()
        )

        LinkGetPreviewFingerprint.method.addInstructions(
            0,
            """
                invoke-static { p0 }, Lapp/template/extension/NsfwKillerPrefs;->getRedditLinkPreview(Ljava/lang/Object;)Ljava/lang/Object;
                move-result-object p0
                check-cast p0, Lcom/reddit/domain/model/Preview;
                return-object p0
            """.trimIndent()
        )

        LinkGetMediaMetadataFingerprint.method.addInstructions(
            0,
            """
                invoke-static { p0 }, Lapp/template/extension/NsfwKillerPrefs;->getRedditLinkMediaMetadata(Ljava/lang/Object;)Ljava/lang/Object;
                move-result-object p0
                check-cast p0, Ljava/util/Map;
                return-object p0
            """.trimIndent()
        )

        LinkIsVideoFingerprint.method.addInstructions(
            0,
            """
                invoke-static { p0 }, Lapp/template/extension/NsfwKillerPrefs;->isRedditLinkVideo(Ljava/lang/Object;)Z
                move-result p0
                return p0
            """.trimIndent()
        )
    }
}
