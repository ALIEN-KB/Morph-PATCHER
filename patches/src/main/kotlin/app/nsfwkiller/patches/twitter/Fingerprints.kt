package app.nsfwkiller.patches.twitter

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.methodCall
import app.morphe.patcher.resource.ResourceType
import app.morphe.patcher.resourceLiteral
import app.morphe.patcher.string
import com.android.tools.smali.dexlib2.AccessFlags

/**
 * AccountSettingsResponse.getDisplay_sensitive_media() -> Boolean?
 * Non-obfuscated Thrift/Kotlin data class getter.
 */
object DisplaySensitiveMediaGetterFingerprint : Fingerprint(
    definingClass = "Lcom/x/thrift/account/api/thriftjava/AccountSettingsResponse;",
    name = "getDisplay_sensitive_media",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Ljava/lang/Boolean;",
    parameters = emptyList()
)

/**
 * AccountSettingsResponse.getExt_dm_nsfw_media_filter() -> Boolean?
 * Non-obfuscated Thrift/Kotlin data class getter.
 */
object DmNsfwMediaFilterGetterFingerprint : Fingerprint(
    definingClass = "Lcom/x/thrift/account/api/thriftjava/AccountSettingsResponse;",
    name = "getExt_dm_nsfw_media_filter",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Ljava/lang/Boolean;",
    parameters = emptyList()
)

/**
 * Returns the "Sensitive media" entry for Settings search/navigation.
 * Uses package prefix + dynamic string resource name instead of hardcoded class letter or hex ID.
 */
object SensitiveMediaSettingsListFingerprint : Fingerprint(
    definingClass = ":com/x/settings/privacy/contentyousee/sensitivemedia/",
    returnType = "Ljava/util/List;",
    parameters = emptyList(),
    filters = listOf(
        resourceLiteral(ResourceType.STRING, "settings_sensitive_media_title")
    )
)

/**
 * Builds the "Content you see" settings menu (includes Sensitive media & web row).
 * Uses package prefix + feature-flag string anchor to survive class-letter renames.
 */
object ContentYouSeeSettingsListFingerprint : Fingerprint(
    definingClass = ":com/x/settings/privacy/contentyousee/",
    returnType = "Ljava/util/List;",
    parameters = emptyList(),
    filters = listOf(
        string("android_sensitive_content_web_settings_row_enabled")
    )
)

/**
 * Reusable sensitive media interstitial overlay composable.
 * Parameter p8 (index 8) is `showActionButton` (controls the "Show" button).
 * Uses dynamic string resource names instead of hardcoded hex IDs.
 */
object SensitiveMediaInterstitialOverlayFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf(
        "Ljava/lang/String;",
        "L", "L", "L", "L", "L",
        "Z", "Z", "Z",
        "Lkotlin/jvm/functions/Function0;",
        "Landroidx/compose/runtime/Composer;",
        "I", "I"
    ),
    filters = listOf(
        resourceLiteral(ResourceType.STRING, "sensitive_media_interstitial_show"),
        resourceLiteral(ResourceType.STRING, "sensitive_media_interstitial_show_sensitive_media")
    )
)

/**
 * com.x.settings.privacy.contentyousee.sensitivemedia.e.<init>(...)
 * Component constructed when navigating to the Sensitive media settings screen.
 */
object SensitiveMediaScreenInitFingerprint : Fingerprint(
    definingClass = "Lcom/x/settings/privacy/contentyousee/sensitivemedia/e;",
    name = "<init>",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR),
    returnType = "V"
)

/**
 * com.x.models.search.t0.<init>(Boolean hideSensitiveContent, boolean removeBlockedAndMutedAccounts)
 * SearchSafetySettings data class constructor.
 */
object SearchSafetySettingsInitFingerprint : Fingerprint(
    definingClass = "Lcom/x/models/search/t0;",
    name = "<init>",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR),
    returnType = "V",
    parameters = listOf("Ljava/lang/Boolean;", "Z")
)

/**
 * com.x.models.v0.h() -> kotlinx.collections.immutable.d (media list on post content)
 */
object PostContentMediaListFingerprint : Fingerprint(
    definingClass = "Lcom/x/models/v0;",
    name = "h",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Lkotlinx/collections/immutable/d;",
    parameters = emptyList()
)

/**
 * com.x.models.u8.h() -> kotlinx.collections.immutable.d (media list on repost/retweet)
 * Delegates directly to this.a.d in bytecode, bypassing v0.h().
 */
object RepostMediaListFingerprint : Fingerprint(
    definingClass = "Lcom/x/models/u8;",
    name = "h",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Lkotlinx/collections/immutable/d;",
    parameters = emptyList()
)

/**
 * com.x.sensitivemedia.impl.q.b(Composer, int) -> Object
 * SensitiveMediaInterstitialPresenter compose entry point.
 */
object SensitiveMediaPresenterFingerprint : Fingerprint(
    definingClass = "Lcom/x/sensitivemedia/impl/q;",
    name = "b",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Ljava/lang/Object;",
    parameters = listOf("Landroidx/compose/runtime/Composer;", "I")
)

/**
 * Renders the blurred sensitive media card and attaches the clickable reveal callback.
 */
object SensitiveMediaCardClickableFingerprint : Fingerprint(
    definingClass = ":com/x/sensitivemedia/api/",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf(
        "L",
        "Landroidx/compose/ui/Modifier;",
        "L",
        "Landroidx/compose/runtime/Composer;",
        "I"
    ),
    filters = listOf(
        methodCall(
            parameters = listOf(
                "Ljava/lang/String;",
                "L", "L", "L", "L", "L",
                "Z", "Z", "Z",
                "Lkotlin/jvm/functions/Function0;",
                "Landroidx/compose/runtime/Composer;",
                "I", "I"
            ),
            returnType = "V"
        )
    )
)
