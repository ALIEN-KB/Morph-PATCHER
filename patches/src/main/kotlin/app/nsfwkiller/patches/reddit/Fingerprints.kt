package app.nsfwkiller.patches.reddit

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.string
import com.android.tools.smali.dexlib2.AccessFlags

/**
 * AccountPreferences.getOver18() -> Boolean
 */
object AccountPrefsOver18Fingerprint : Fingerprint(
    definingClass = "Lcom/reddit/domain/model/AccountPreferences;",
    name = "getOver18",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Z",
    parameters = emptyList()
)

/**
 * AccountPreferences.getSearchIncludeOver18() -> Boolean
 */
object AccountPrefsSearchOver18Fingerprint : Fingerprint(
    definingClass = "Lcom/reddit/domain/model/AccountPreferences;",
    name = "getSearchIncludeOver18",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Z",
    parameters = emptyList()
)

/**
 * AccountPreferences.getNoProfanity() -> Boolean (Reddit's "Blur NSFW images" preference)
 */
object AccountPrefsNoProfanityFingerprint : Fingerprint(
    definingClass = "Lcom/reddit/domain/model/AccountPreferences;",
    name = "getNoProfanity",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Z",
    parameters = emptyList()
)

/**
 * AccountPreferences.getHideProfileNsfw() -> Boolean
 */
object AccountPrefsHideProfileNsfwFingerprint : Fingerprint(
    definingClass = "Lcom/reddit/domain/model/AccountPreferences;",
    name = "getHideProfileNsfw",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Z",
    parameters = emptyList()
)

/**
 * RedditPreferenceRepository.isBlurNsfwEnabled() (logged-in & Incognito)
 */
object PrefRepoIsBlurNsfwFingerprint : Fingerprint(
    definingClass = "Lcom/reddit/account/repository/",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Z",
    parameters = emptyList(),
    filters = listOf(
        string("nsfw_blur_enabled")
    )
)

/**
 * RedditPreferenceRepository.isOver18Enabled() (logged-in & Incognito)
 */
object PrefRepoIsOver18Fingerprint : Fingerprint(
    definingClass = "Lcom/reddit/account/repository/",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Z",
    parameters = emptyList(),
    filters = listOf(
        string("nsfw_over18_enabled")
    )
)

/**
 * Over18UserSettingsViewModel event handler (handles "Show NSFW (18+)" switch clicks).
 */
object Over18SettingsEventHandlerFingerprint : Fingerprint(
    definingClass = "Lcom/reddit/agegating/usersettings/Over18UserSettingsViewModel;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("L")
)

/**
 * Fallback matching Over18UserSettingsViewModel in any com.reddit.* package (e.g. older/newer
 * Reddit builds like 2026.40.0 where the ViewModel moved packages or dropped FINAL).
 */
object Over18SettingsEventHandlerFallbackFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC),
    returnType = "V",
    parameters = listOf("L"),
    custom = { _, classDef ->
        classDef.type.startsWith("Lcom/reddit/") &&
            classDef.type.endsWith("/Over18UserSettingsViewModel;")
    }
)

/**
 * String-anchored fallback for the Over-18 settings event handler on versions where
 * Over18UserSettingsViewModel was renamed or refactored (never matches repository getters).
 */
object Over18SettingsStringAnchorFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC),
    returnType = "V",
    parameters = listOf("L"),
    filters = listOf(
        string("nsfw_over18_enabled")
    ),
    custom = { _, classDef ->
        classDef.type.startsWith("Lcom/reddit/") &&
            (classDef.type.contains("usersettings") || classDef.type.contains("Over18"))
    }
)

/**
 * BlurNsfwUserSettingsItem switch composable (over18, blurNsfw, enabled, modifier, composer, int).
 */
object BlurNsfwSettingsSwitchFingerprint : Fingerprint(
    definingClass = "Lcom/reddit/account/usersettings/",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("Z", "Z", "Z", "L", "L", "I")
)
