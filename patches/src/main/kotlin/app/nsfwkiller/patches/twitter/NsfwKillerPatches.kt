package app.nsfwkiller.patches.twitter

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.stringOption
import app.nsfwkiller.patches.shared.Constants.COMPATIBILITY_TWITTER
import app.nsfwkiller.patches.shared.Constants.EXTENSION_ARCHIVE
import app.nsfwkiller.patches.shared.Constants.PREFS_CLASS
import app.nsfwkiller.patches.shared.Constants.X_SENSITIVE_HELPER_CLASS
import app.nsfwkiller.patches.shared.PatchSafety
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction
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
                invoke-static {}, Ljava/util/Collections;->emptyList()Ljava/util/List;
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
val xMediaFilterModePatch = patch(
    name = "Media filter mode",
    description = "Optional media filter: choose between an in-app toggle menu ('NSFW Killer Modes' in Content you see), Following-only media (followed accounts only), or Text-only mode.",
    default = false
) {
    compatibleWith(COMPATIBILITY_TWITTER)

    dependsOn(xHideSensitiveMediaSettingsPatch)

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
        description = "Select a single media filtering mode for X posts and reposts.",
        required = true
    )

    execute {
        val (postHelper, repostHelper) = when (mode) {
            "text_only" -> "getXPostTextOnly" to "getXRepostTextOnly"
            "following_only" -> "getXPostMediaFollowingOnly" to "getXRepostMediaFollowingOnly"
            else -> {
                // "in_app": add "NSFW Killer Modes" entry right before CollectionsKt.build(list)
                // using register-safe invoke-static/range so extra locals from third-party patches cannot break dexing.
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

                SensitiveMediaScreenInitFingerprint.method.addInstructions(
                    0,
                    """
                        invoke-static {}, $PREFS_CLASS->showSettingsDialog()V
                    """.trimIndent()
                )

                "getXPostMedia" to "getXRepostMedia"
            }
        }

        val postReturnType = PostContentMediaListFingerprint.method.returnType
        PostContentMediaListFingerprint.method.addInstructions(
            0,
            """
                invoke-static { p0 }, $PREFS_CLASS->$postHelper(Ljava/lang/Object;)Ljava/lang/Object;
                move-result-object p0
                check-cast p0, $postReturnType
                return-object p0
            """.trimIndent()
        )

        val repostReturnType = RepostMediaListFingerprint.method.returnType
        RepostMediaListFingerprint.method.addInstructions(
            0,
            """
                invoke-static { p0 }, $PREFS_CLASS->$repostHelper(Ljava/lang/Object;)Ljava/lang/Object;
                move-result-object p0
                check-cast p0, $repostReturnType
                return-object p0
            """.trimIndent()
        )
    }
}
