package app.nsfwkiller.patches.twitter

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.patch
import app.nsfwkiller.patches.shared.Constants.COMPATIBILITY_TWITTER
import app.nsfwkiller.patches.shared.Constants.EXTENSION_ARCHIVE
import app.nsfwkiller.patches.shared.Constants.PREFS_CLASS
import app.nsfwkiller.patches.shared.Constants.X_SENSITIVE_HELPER_CLASS
import app.nsfwkiller.patches.shared.PatchSafety
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private val X_TEXT_ONLY_METHODS = setOf("getXPostTextOnly", "getXRepostTextOnly")
private val X_FOLLOWING_METHODS = setOf("getXPostMediaFollowingOnly", "getXRepostMediaFollowingOnly")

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
        // Resolve settings_sensitive_media_title dynamically from the APK's resource table match
        // (via SensitiveMediaSettingsListFingerprint's resourceLiteral filter) so resource shifts
        // from other patchers or APK versions do not break row removal.
        val sensitiveTitleResId = SensitiveMediaSettingsListFingerprint.instructionMatchesOrNull
            ?.firstOrNull()
            ?.instruction
            ?.let { (it as? NarrowLiteralInstruction)?.narrowLiteral }

        // 1. Return empty list from SensitiveMediaSettingsProvider (Settings search)
        SensitiveMediaSettingsListFingerprint.method.addInstructions(
            0,
            """
                invoke-static {}, Lkotlin/collections/CollectionsKt;->emptyList()Ljava/util/List;
                move-result-object v0
                return-object v0
            """.trimIndent()
        )

        // 2. Skip adding the Sensitive media row in ContentYouSeeSettingsList,
        //    verifying the instruction is specifically a List/Collection `add(Object)` call
        //    so hooks injected by third-party patchers are never accidentally removed.
        if (sensitiveTitleResId != null) {
            ContentYouSeeSettingsListFingerprint.method.apply {
                val insns = implementation!!.instructions.toList()
                val literalIdx = insns.indexOfFirst {
                    it is NarrowLiteralInstruction && it.narrowLiteral == sensitiveTitleResId
                }
                if (literalIdx != -1) {
                    for (i in (literalIdx + 1) until insns.size) {
                        if (PatchSafety.isListAddCall(insns[i])) {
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

    extendWith(EXTENSION_ARCHIVE)

    execute {
        SensitiveMediaPresenterFingerprint.method.addInstructions(
            0,
            """
                invoke-static { p0 }, $X_SENSITIVE_HELPER_CLASS->ensureInterstitial(Ljava/lang/Object;)V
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

    extendWith(EXTENSION_ARCHIVE)

    execute {
        // Routed through NsfwKillerPrefs so different X versions never crash if the immutable list
        // helper class is renamed; Text-only always takes highest precedence over other modes.
        PostContentMediaListFingerprint.method.addInstructions(
            0,
            """
                invoke-static { p0 }, $PREFS_CLASS->getXPostTextOnly(Ljava/lang/Object;)Ljava/lang/Object;
                move-result-object p0
                check-cast p0, Lkotlinx/collections/immutable/d;
                return-object p0
            """.trimIndent()
        )
        RepostMediaListFingerprint.method.addInstructions(
            0,
            """
                invoke-static { p0 }, $PREFS_CLASS->getXRepostTextOnly(Ljava/lang/Object;)Ljava/lang/Object;
                move-result-object p0
                check-cast p0, Lkotlinx/collections/immutable/d;
                return-object p0
            """.trimIndent()
        )
    }
}

@Suppress("unused")
val xFollowingOnlyMediaPatch = patch(
    name = "Following-only media",
    description = "Optional mode: shows images and videos only from accounts you follow. Posts and reposts from other accounts render as text-only.",
    default = false
) {
    compatibleWith(COMPATIBILITY_TWITTER)

    extendWith(EXTENSION_ARCHIVE)

    execute {
        if (!PatchSafety.hasInvokeTo(PostContentMediaListFingerprint.method, PREFS_CLASS, X_TEXT_ONLY_METHODS)) {
            PostContentMediaListFingerprint.method.addInstructions(
                0,
                """
                    invoke-static { p0 }, $PREFS_CLASS->getXPostMediaFollowingOnly(Ljava/lang/Object;)Ljava/lang/Object;
                    move-result-object p0
                    check-cast p0, Lkotlinx/collections/immutable/d;
                    return-object p0
                """.trimIndent()
            )
        }
        if (!PatchSafety.hasInvokeTo(RepostMediaListFingerprint.method, PREFS_CLASS, X_TEXT_ONLY_METHODS)) {
            RepostMediaListFingerprint.method.addInstructions(
                0,
                """
                    invoke-static { p0 }, $PREFS_CLASS->getXRepostMediaFollowingOnly(Ljava/lang/Object;)Ljava/lang/Object;
                    move-result-object p0
                    check-cast p0, Lkotlinx/collections/immutable/d;
                    return-object p0
                """.trimIndent()
            )
        }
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

    extendWith(EXTENSION_ARCHIVE)

    execute {
        // 1. Add "NSFW Killer Modes" entry to ContentYouSeeSettingsList right before CollectionsKt.build(list)
        //    using register-safe invoke-static/range so extra locals from third-party patches cannot break dexing.
        ContentYouSeeSettingsListFingerprint.method.apply {
            val insns = implementation!!.instructions.toList()
            val buildIdx = insns.indexOfFirst { insn ->
                insn is ReferenceInstruction &&
                    (insn.reference as? MethodReference)?.let {
                        it.definingClass == "Lkotlin/collections/CollectionsKt;" && it.name == "build"
                    } == true
            }
            if (buildIdx != -1) {
                val listReg = PatchSafety.extractSingleArgRegister(insns[buildIdx])
                if (listReg != null) {
                    addInstructions(
                        buildIdx,
                        """
                            invoke-static/range { v$listReg .. v$listReg }, $PREFS_CLASS->addXSettingsEntry(Ljava/util/List;)V
                        """.trimIndent()
                    )
                }
            }
        }

        // 2. Pop up the Morphe NSFW Killer Modes dialog when opening that settings item
        SensitiveMediaScreenInitFingerprint.method.addInstructions(
            0,
            """
                invoke-static {}, $PREFS_CLASS->showSettingsDialog()V
            """.trimIndent()
        )

        // 3. Enforce runtime Text-only / Following-only preferences only if no higher-priority
        //    static mode (Text-only / Following-only) already hooked the getter.
        val higherPriorityMethods = X_TEXT_ONLY_METHODS + X_FOLLOWING_METHODS
        if (!PatchSafety.hasInvokeTo(PostContentMediaListFingerprint.method, PREFS_CLASS, higherPriorityMethods)) {
            PostContentMediaListFingerprint.method.addInstructions(
                0,
                """
                    invoke-static { p0 }, $PREFS_CLASS->getXPostMedia(Ljava/lang/Object;)Ljava/lang/Object;
                    move-result-object p0
                    check-cast p0, Lkotlinx/collections/immutable/d;
                    return-object p0
                """.trimIndent()
            )
        }
        if (!PatchSafety.hasInvokeTo(RepostMediaListFingerprint.method, PREFS_CLASS, higherPriorityMethods)) {
            RepostMediaListFingerprint.method.addInstructions(
                0,
                """
                    invoke-static { p0 }, $PREFS_CLASS->getXRepostMedia(Ljava/lang/Object;)Ljava/lang/Object;
                    move-result-object p0
                    check-cast p0, Lkotlinx/collections/immutable/d;
                    return-object p0
                """.trimIndent()
            )
        }
    }
}
