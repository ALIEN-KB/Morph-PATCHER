package app.template.patches.twitter

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.patch
import app.template.patches.shared.Constants.COMPATIBILITY_TWITTER
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

@Suppress("unused")
val xForceHideSensitiveMediaPatch = patch(
    name = "Force hide sensitive media",
    description = "Forces 'Display sensitive media' OFF and DM NSFW media filtering ON, overriding your X account settings.",
    default = true
) {
    compatibleWith(COMPATIBILITY_TWITTER)

    execute {
        // Always return Boolean.FALSE for getDisplay_sensitive_media()
        DisplaySensitiveMediaGetterFingerprint.method.addInstructions(
            0,
            """
                sget-object v0, Ljava/lang/Boolean;->FALSE:Ljava/lang/Boolean;
                return-object v0
            """.trimIndent()
        )

        // Always return Boolean.TRUE for getExt_dm_nsfw_media_filter()
        DmNsfwMediaFilterGetterFingerprint.method.addInstructions(
            0,
            """
                sget-object v0, Ljava/lang/Boolean;->TRUE:Ljava/lang/Boolean;
                return-object v0
            """.trimIndent()
        )
    }
}

@Suppress("unused")
val xHideSensitiveMediaSettingsPatch = patch(
    name = "Hide sensitive media settings",
    description = "Removes the Sensitive media settings entry from X Settings search and the 'Content you see' menu so the toggle cannot be turned on.",
    default = true
) {
    compatibleWith(COMPATIBILITY_TWITTER)

    execute {
        // 1. Return empty list from SensitiveMediaSettingsProvider (Settings search)
        SensitiveMediaSettingsListFingerprint.method.addInstructions(
            0,
            """
                invoke-static {}, Lkotlin/collections/CollectionsKt;->emptyList()Ljava/util/List;
                move-result-object v0
                return-object v0
            """.trimIndent()
        )

        // 2. Skip adding the Sensitive media row in ContentYouSeeSettingsList
        ContentYouSeeSettingsListFingerprint.method.apply {
            val insns = implementation!!.instructions.toList()
            val literalIdx = insns.indexOfFirst {
                it is NarrowLiteralInstruction && it.narrowLiteral == 0x7f133af6
            }
            if (literalIdx != -1) {
                for (i in (literalIdx + 1) until insns.size) {
                    if (insns[i].opcode == Opcode.INVOKE_INTERFACE) {
                        replaceInstruction(i, "nop")
                        if (i + 1 < insns.size && insns[i + 1].opcode == Opcode.MOVE_RESULT) {
                            replaceInstruction(i + 1, "nop")
                        }
                        break
                    }
                }
            }
        }
    }
}

@Suppress("unused")
val xForceSearchSafeModePatch = patch(
    name = "Force search safe mode",
    description = "Forces SearchSafetySettings.hideSensitiveContent to TRUE so X Search always hides sensitive content.",
    default = true
) {
    compatibleWith(COMPATIBILITY_TWITTER)

    execute {
        SearchSafetySettingsInitFingerprint.method.addInstructions(
            0,
            """
                sget-object p1, Ljava/lang/Boolean;->TRUE:Ljava/lang/Boolean;
            """.trimIndent()
        )
    }
}

@Suppress("unused")
val xForceSensitiveMediaInterstitialPatch = patch(
    name = "Force sensitive media blur (no VPN)",
    description = "Forces sensitive-flagged media (adultContent / graphicViolence) to stay blurred even when X's server omits the interstitial (e.g. without a VPN).",
    default = true
) {
    compatibleWith(COMPATIBILITY_TWITTER)

    extendWith("extensions/extension.mpe")

    execute {
        SensitiveMediaPresenterFingerprint.method.addInstructions(
            0,
            """
                invoke-static { p0 }, Lapp/template/extension/XSensitiveMediaHelper;->ensureInterstitial(Ljava/lang/Object;)V
            """.trimIndent()
        )
    }
}

@Suppress("unused")
val xTextOnlyModePatch = patch(
    name = "Text-only mode",
    description = "Optional mode: removes all images, GIFs, and videos from X posts and reposts so only text posts are shown.",
    default = false
) {
    compatibleWith(COMPATIBILITY_TWITTER)

    execute {
        val smali = """
            invoke-static {}, Lkotlin/collections/CollectionsKt;->emptyList()Ljava/util/List;
            move-result-object p0
            invoke-static { p0 }, Lkotlinx/collections/immutable/a;->N(Ljava/lang/Iterable;)Lkotlinx/collections/immutable/d;
            move-result-object p0
            return-object p0
        """.trimIndent()
        PostContentMediaListFingerprint.method.addInstructions(0, smali)
        RepostMediaListFingerprint.method.addInstructions(0, smali)
    }
}

@Suppress("unused")
val xFollowingOnlyMediaPatch = patch(
    name = "Following-only media",
    description = "Optional mode: shows images and videos only from accounts you follow. Posts and reposts from other accounts render as text-only.",
    default = false
) {
    compatibleWith(COMPATIBILITY_TWITTER)

    extendWith("extensions/extension.mpe")

    execute {
        PostContentMediaListFingerprint.method.addInstructions(
            0,
            """
                invoke-static { p0 }, Lapp/template/extension/NsfwKillerPrefs;->getXPostMediaFollowingOnly(Ljava/lang/Object;)Ljava/lang/Object;
                move-result-object p0
                check-cast p0, Lkotlinx/collections/immutable/d;
                return-object p0
            """.trimIndent()
        )
        RepostMediaListFingerprint.method.addInstructions(
            0,
            """
                invoke-static { p0 }, Lapp/template/extension/NsfwKillerPrefs;->getXRepostMediaFollowingOnly(Ljava/lang/Object;)Ljava/lang/Object;
                move-result-object p0
                check-cast p0, Lkotlinx/collections/immutable/d;
                return-object p0
            """.trimIndent()
        )
    }
}

@Suppress("unused")
val xLockSensitiveMediaBlurPatch = patch(
    name = "Lock NSFW blur overlay",
    description = "Hides the 'Show' button on blurred sensitive media overlays so adult/sensitive content stays permanently blurred.",
    default = true
) {
    compatibleWith(COMPATIBILITY_TWITTER)

    execute {
        // Force parameter p8 (showActionButton) = false in the sensitive media interstitial overlay.
        SensitiveMediaInterstitialOverlayFingerprint.method.addInstructions(
            0,
            """
                const/16 p8, 0x0
            """.trimIndent()
        )
    }
}

@Suppress("unused")
val xInAppModeSettingsPatch = patch(
    name = "In-app mode settings",
    description = "Optional: adds an 'NSFW Killer Modes' menu inside X Settings -> Privacy and safety -> Content you see to toggle Text-only mode and Following-only media live inside the app.",
    default = false
) {
    compatibleWith(COMPATIBILITY_TWITTER)

    dependsOn(xHideSensitiveMediaSettingsPatch)

    extendWith("extensions/extension.mpe")

    execute {
        // 1. Add "NSFW Killer Modes" entry to ContentYouSeeSettingsList right before CollectionsKt.build(list)
        ContentYouSeeSettingsListFingerprint.method.apply {
            val insns = implementation!!.instructions.toList()
            val buildIdx = insns.indexOfFirst { insn ->
                insn is ReferenceInstruction &&
                    (insn.reference as? MethodReference)?.let {
                        it.definingClass == "Lkotlin/collections/CollectionsKt;" && it.name == "build"
                    } == true
            }
            if (buildIdx != -1) {
                val buildInsn = insns[buildIdx]
                val listReg = (buildInsn as com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction).registerC
                addInstructions(
                    buildIdx,
                    """
                        invoke-static { v$listReg }, Lapp/template/extension/NsfwKillerPrefs;->addXSettingsEntry(Ljava/util/List;)V
                    """.trimIndent()
                )
            }
        }

        // 2. Pop up the Morphe NSFW Killer Modes dialog when opening that settings item
        SensitiveMediaScreenInitFingerprint.method.addInstructions(
            0,
            """
                invoke-static {}, Lapp/template/extension/NsfwKillerPrefs;->showSettingsDialog()V
            """.trimIndent()
        )

        // 3. Enforce runtime Text-only / Following-only preferences on post & repost media (1 register: p0 only)
        PostContentMediaListFingerprint.method.addInstructions(
            0,
            """
                invoke-static { p0 }, Lapp/template/extension/NsfwKillerPrefs;->getXPostMedia(Ljava/lang/Object;)Ljava/lang/Object;
                move-result-object p0
                check-cast p0, Lkotlinx/collections/immutable/d;
                return-object p0
            """.trimIndent()
        )
        RepostMediaListFingerprint.method.addInstructions(
            0,
            """
                invoke-static { p0 }, Lapp/template/extension/NsfwKillerPrefs;->getXRepostMedia(Ljava/lang/Object;)Ljava/lang/Object;
                move-result-object p0
                check-cast p0, Lkotlinx/collections/immutable/d;
                return-object p0
            """.trimIndent()
        )
    }
}
