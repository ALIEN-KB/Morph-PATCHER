package app.nsfwkiller.extension;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Runtime preferences, safe cross-version media filtering helpers, and in-app settings dialog
 * for optional NSFW Killer modes (Text-only mode and Following-only media).
 */
@SuppressWarnings("unused")
public final class NsfwKillerPrefs {
    private static final String TAG = "MorpheNSFW";
    private static final String PREFS_NAME = "morphe_nsfw_killer_prefs";
    private static final String KEY_TEXT_ONLY = "text_only_mode";
    private static final String KEY_FOLLOWING_ONLY = "following_only_media";

    private static final ConcurrentHashMap<String, Boolean> LOGGED_WARNINGS = new ConcurrentHashMap<>();

    private static volatile SharedPreferences cachedPrefs;
    private static volatile Object cachedEmptyImmutableList;
    private static volatile boolean emptyImmutableLookupFailed = false;
    private static volatile Field xPostMediaField;
    private static volatile Field xRepostPostField;
    private static volatile Field rLinkSubscribedField;
    private static volatile Field rLinkMediaField;
    private static volatile Field rLinkPreviewField;
    private static volatile Field rLinkMediaMetaField;
    private static volatile Field rLinkIsVideoField;

    private NsfwKillerPrefs() {}

    private static void warnOnce(String key, String message, Throwable error) {
        if (LOGGED_WARNINGS.putIfAbsent(key, Boolean.TRUE) == null) {
            if (error != null) {
                Log.w(TAG, message, error);
            } else {
                Log.w(TAG, message);
            }
        }
    }

    private static SharedPreferences getPrefs() {
        if (cachedPrefs != null) return cachedPrefs;
        try {
            Class<?> atCls = Class.forName("android.app.ActivityThread");
            Method curApp = atCls.getMethod("currentApplication");
            Application app = (Application) curApp.invoke(null);
            if (app != null) {
                cachedPrefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
                return cachedPrefs;
            }
        } catch (Throwable t) {
            warnOnce("prefs_lookup", "Unable to access application SharedPreferences.", t);
        }
        return null;
    }

    public static boolean isTextOnlyEnabled() {
        SharedPreferences prefs = getPrefs();
        return prefs != null && prefs.getBoolean(KEY_TEXT_ONLY, false);
    }

    public static boolean isFollowingOnlyEnabled() {
        SharedPreferences prefs = getPrefs();
        return prefs != null && prefs.getBoolean(KEY_FOLLOWING_ONLY, false);
    }

    public static boolean shouldHideMedia(boolean isFollowed) {
        if (isTextOnlyEnabled()) return true;
        return isFollowingOnlyEnabled() && !isFollowed;
    }

    public static boolean shouldAllowMedia(boolean isFollowed) {
        return !shouldHideMedia(isFollowed);
    }

    private static Object getEmptyImmutableList(ClassLoader cl) {
        if (cachedEmptyImmutableList != null) return cachedEmptyImmutableList;
        if (emptyImmutableLookupFailed || cl == null) return null;
        try {
            Class<?> immCls = Class.forName("kotlinx.collections.immutable.a", false, cl);
            Method toImm = immCls.getMethod("N", Iterable.class);
            cachedEmptyImmutableList = toImm.invoke(null, Collections.emptyList());
            return cachedEmptyImmutableList;
        } catch (Throwable t) {
            emptyImmutableLookupFailed = true;
            warnOnce(
                "x_empty_immutable",
                "Empty immutable list helper not found on this X version; falling back safely.",
                t
            );
            return null;
        }
    }

    private static Field findUniqueImmutableListField(Class<?> cls) {
        Field match = null;
        for (Field candidate : cls.getDeclaredFields()) {
            String typeName = candidate.getType().getName();
            if (typeName.startsWith("kotlinx.collections.immutable.")) {
                if (match != null) return null; // Ambiguous — bail safely rather than picking the wrong field.
                match = candidate;
            }
        }
        if (match != null) {
            match.setAccessible(true);
        }
        return match;
    }

    private static Object readXPostMediaField(Object postContent) {
        if (postContent == null) return null;
        try {
            Field f = xPostMediaField;
            if (f == null) {
                try {
                    f = postContent.getClass().getDeclaredField("d");
                    f.setAccessible(true);
                } catch (NoSuchFieldException missing) {
                    f = findUniqueImmutableListField(postContent.getClass());
                    if (f != null) {
                        warnOnce(
                            "x_post_media_field_fallback",
                            "X PostContent field 'd' renamed; using unique immutable list field '" + f.getName() + "'.",
                            null
                        );
                    } else {
                        throw missing;
                    }
                }
                xPostMediaField = f;
            }
            return f.get(postContent);
        } catch (Throwable t) {
            warnOnce(
                "x_post_media_field",
                "X PostContent media field not found on this version; leaving media untouched.",
                t
            );
            return null;
        }
    }

    private static boolean isXPostAuthorFollowed(Object postContent) {
        if (postContent == null) return false;
        try {
            Object author = postContent.getClass().getMethod("c").invoke(postContent);
            if (author == null) return false;
            Object friendship = author.getClass().getMethod("p").invoke(author);
            if (friendship == null) return false;
            return friendship.getClass().getField("a").getBoolean(friendship);
        } catch (Throwable t) {
            warnOnce(
                "x_author_followed",
                "X follow-status reflection failed on this version; allowing media to avoid blanking followed posts.",
                t
            );
            return true;
        }
    }

    /**
     * Always returns an empty media list for an X PostContent (com.x.models.v0),
     * falling back to the original field instead of crashing if the immutable list
     * helper was renamed on a different X version.
     */
    public static Object getXPostTextOnly(Object postContent) {
        if (postContent == null) return null;
        Object empty = getEmptyImmutableList(postContent.getClass().getClassLoader());
        if (empty != null) return empty;
        return readXPostMediaField(postContent);
    }

    /**
     * Always returns an empty media list for an X Repost (com.x.models.u8) safely.
     */
    public static Object getXRepostTextOnly(Object repost) {
        return getXPostTextOnly(readXRepostContent(repost));
    }

    /**
     * Returns filtered media list for an X PostContent (com.x.models.v0) using runtime prefs.
     * Safe to invoke from a 1-register getter (p0 only).
     */
    public static Object getXPostMedia(Object postContent) {
        if (postContent == null) return null;
        if (shouldHideXPostMedia(postContent)) {
            Object empty = getEmptyImmutableList(postContent.getClass().getClassLoader());
            if (empty != null) return empty;
        }
        return readXPostMediaField(postContent);
    }

    /**
     * Returns media list only if the X post author is followed.
     * Safe to invoke from a 1-register getter (p0 only).
     */
    public static Object getXPostMediaFollowingOnly(Object postContent) {
        if (postContent == null) return null;
        if (!isXPostAuthorFollowed(postContent)) {
            Object empty = getEmptyImmutableList(postContent.getClass().getClassLoader());
            if (empty != null) return empty;
        }
        return readXPostMediaField(postContent);
    }

    private static Object readXRepostContent(Object repost) {
        if (repost == null) return null;
        try {
            Field f = xRepostPostField;
            if (f == null) {
                f = repost.getClass().getDeclaredField("a");
                f.setAccessible(true);
                xRepostPostField = f;
            }
            return f.get(repost);
        } catch (Throwable t) {
            warnOnce(
                "x_repost_field",
                "X Repost content field 'a' not found on this version; leaving repost media untouched.",
                t
            );
            return null;
        }
    }

    /**
     * Returns filtered media list for an X Repost (com.x.models.u8) using runtime prefs.
     * Safe to invoke from a 1-register getter (p0 only).
     */
    public static Object getXRepostMedia(Object repost) {
        return getXPostMedia(readXRepostContent(repost));
    }

    /**
     * Returns media list for an X Repost (com.x.models.u8) only if the original author is followed.
     * Safe to invoke from a 1-register getter (p0 only).
     */
    public static Object getXRepostMediaFollowingOnly(Object repost) {
        return getXPostMediaFollowingOnly(readXRepostContent(repost));
    }

    /**
     * Checks whether media on an X PostContent (com.x.models.v0) should be hidden
     * based on runtime Text-only / Following-only preferences.
     */
    public static boolean shouldHideXPostMedia(Object postContent) {
        if (isTextOnlyEnabled()) return true;
        if (!isFollowingOnlyEnabled() || postContent == null) return false;
        return !isXPostAuthorFollowed(postContent);
    }

    private static Field getField(Class<?> cls, String name) {
        try {
            Field f = cls.getDeclaredField(name);
            f.setAccessible(true);
            return f;
        } catch (Throwable t) {
            warnOnce("field_" + cls.getName() + "_" + name, "Field '" + name + "' not found on " + cls.getName(), t);
            return null;
        }
    }

    private static boolean isRedditLinkSubscribed(Object link) {
        if (link == null) return false;
        try {
            Field f = rLinkSubscribedField;
            if (f == null) {
                f = getField(link.getClass(), "subscribed");
                rLinkSubscribedField = f;
            }
            return f != null && f.getBoolean(link);
        } catch (Throwable t) {
            warnOnce("reddit_subscribed", "Reddit Link.subscribed lookup failed; allowing media safely.", t);
            return true;
        }
    }

    private static Object readLinkField(Object link, String name, int kind) {
        if (link == null) return null;
        try {
            Field f = (kind == 0) ? rLinkMediaField : (kind == 1) ? rLinkPreviewField : rLinkMediaMetaField;
            if (f == null) {
                f = getField(link.getClass(), name);
                if (kind == 0) rLinkMediaField = f;
                else if (kind == 1) rLinkPreviewField = f;
                else rLinkMediaMetaField = f;
            }
            return f != null ? f.get(link) : null;
        } catch (Throwable t) {
            warnOnce("reddit_link_" + name, "Reddit Link." + name + " read failed.", t);
            return null;
        }
    }

    public static Object getRedditLinkMedia(Object link) {
        if (link == null || shouldHideMedia(isRedditLinkSubscribed(link))) return null;
        return readLinkField(link, "media", 0);
    }

    public static Object getRedditLinkPreview(Object link) {
        if (link == null || shouldHideMedia(isRedditLinkSubscribed(link))) return null;
        return readLinkField(link, "preview", 1);
    }

    public static Object getRedditLinkMediaMetadata(Object link) {
        if (link == null || shouldHideMedia(isRedditLinkSubscribed(link))) {
            return Collections.emptyMap();
        }
        Object meta = readLinkField(link, "mediaMetadata", 2);
        return meta != null ? meta : Collections.emptyMap();
    }

    public static boolean isRedditLinkVideo(Object link) {
        if (link == null || shouldHideMedia(isRedditLinkSubscribed(link))) return false;
        try {
            Field f = rLinkIsVideoField;
            if (f == null) {
                f = getField(link.getClass(), "isVideo");
                rLinkIsVideoField = f;
            }
            return f != null && f.getBoolean(link);
        } catch (Throwable t) {
            warnOnce("reddit_is_video", "Reddit Link.isVideo lookup failed.", t);
            return false;
        }
    }

    public static Object getRedditLinkMediaFollowingOnly(Object link) {
        if (link == null || !isRedditLinkSubscribed(link)) return null;
        return readLinkField(link, "media", 0);
    }

    public static Object getRedditLinkPreviewFollowingOnly(Object link) {
        if (link == null || !isRedditLinkSubscribed(link)) return null;
        return readLinkField(link, "preview", 1);
    }

    public static Object getRedditLinkMediaMetadataFollowingOnly(Object link) {
        if (link == null || !isRedditLinkSubscribed(link)) {
            return Collections.emptyMap();
        }
        Object meta = readLinkField(link, "mediaMetadata", 2);
        return meta != null ? meta : Collections.emptyMap();
    }

    public static boolean isRedditLinkVideoFollowingOnly(Object link) {
        if (link == null || !isRedditLinkSubscribed(link)) return false;
        try {
            Field f = rLinkIsVideoField;
            if (f == null) {
                f = getField(link.getClass(), "isVideo");
                rLinkIsVideoField = f;
            }
            return f != null && f.getBoolean(link);
        } catch (Throwable t) {
            warnOnce("reddit_is_video_following", "Reddit Link.isVideo lookup failed.", t);
            return false;
        }
    }

    /**
     * Adds the "NSFW Killer Modes" item into X's ContentYouSeeSettingsList
     * using reflection so no extra Dalvik registers are needed in the hooked method.
     * Logs a one-time diagnostic warning and leaves X Settings intact if obfuscated classes moved.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void addXSettingsEntry(List list) {
        if (list == null) return;
        try {
            ClassLoader cl = NsfwKillerPrefs.class.getClassLoader();
            if (cl == null) {
                warnOnce("x_settings_cl", "ClassLoader unavailable when adding X settings entry.", null);
                return;
            }
            Class<?> literalCls = Class.forName("com.x.models.gd", false, cl);
            Object title = literalCls.getConstructor(String.class).newInstance("NSFW Killer Modes");

            Class<?> routeCls = Class.forName("com.x.settings.v2", false, cl);
            Object route = routeCls.getField("INSTANCE").get(null);

            Class<?> destIface = Class.forName("com.x.settings.f4", false, cl);
            Class<?> navActionCls = Class.forName("com.x.settings.common.t", false, cl);
            Object action = navActionCls.getConstructor(destIface).newInstance(route);

            Class<?> searchCls = Class.forName("com.x.settings.search.o", false, cl);
            List keywords = (List) searchCls.getField("g").get(null);

            Class<?> itemCls = (!list.isEmpty() && list.get(0) != null)
                ? list.get(0).getClass()
                : Class.forName("com.x.settings.common.d", false, cl);
            java.lang.reflect.Constructor<?> itemCtor = null;
            for (java.lang.reflect.Constructor<?> ctor : itemCls.getConstructors()) {
                Class<?>[] params = ctor.getParameterTypes();
                if (params.length == 7
                        && List.class.isAssignableFrom(params[3])
                        && List.class.isAssignableFrom(params[4])
                        && params[5] == String.class
                        && params[6] == int.class) {
                    itemCtor = ctor;
                    break;
                }
            }
            if (itemCtor == null) {
                throw new NoSuchMethodException("7-arg settings item constructor not found on " + itemCls.getName());
            }

            Object item = itemCtor.newInstance(title, action, null, null, keywords, null, 44);
            list.add(item);
        } catch (Throwable t) {
            warnOnce(
                "x_settings_entry",
                "Could not inject 'NSFW Killer Modes' into X Settings on this APK version; skipping safely.",
                t
            );
        }
    }

    private static Activity findResumedActivity() {
        try {
            Class<?> atCls = Class.forName("android.app.ActivityThread");
            Method curAt = atCls.getMethod("currentActivityThread");
            Object thread = curAt.invoke(null);
            if (thread == null) return null;

            Field activitiesField = atCls.getDeclaredField("mActivities");
            activitiesField.setAccessible(true);
            Object mapObj = activitiesField.get(thread);
            if (!(mapObj instanceof Map)) return null;

            for (Object record : ((Map<?, ?>) mapObj).values()) {
                if (record == null) continue;
                Class<?> recCls = record.getClass();
                Field pausedField = recCls.getDeclaredField("paused");
                pausedField.setAccessible(true);
                if (!pausedField.getBoolean(record)) {
                    Field actField = recCls.getDeclaredField("activity");
                    actField.setAccessible(true);
                    Object act = actField.get(record);
                    if (act instanceof Activity) {
                        return (Activity) act;
                    }
                }
            }
        } catch (Throwable t) {
            warnOnce("find_activity", "Unable to locate resumed Activity for settings dialog.", t);
        }
        return null;
    }

    public static void showSettingsDialog() {
        new Handler(Looper.getMainLooper()).post(() -> {
            final Activity activity = findResumedActivity();
            if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;

            final SharedPreferences prefs = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            cachedPrefs = prefs;

            final boolean[] checked = new boolean[] {
                prefs.getBoolean(KEY_TEXT_ONLY, false),
                prefs.getBoolean(KEY_FOLLOWING_ONLY, false)
            };
            final String[] labels = new String[] {
                "Text-only mode (hide all images & videos)",
                "Following-only media (only from followed accounts / subreddits)"
            };

            new AlertDialog.Builder(activity)
                .setTitle("Morphe NSFW Killer Modes")
                .setMultiChoiceItems(labels, checked, (dialog, which, isChecked) -> {
                    checked[which] = isChecked;
                })
                .setPositiveButton("Save", (dialog, which) -> {
                    prefs.edit()
                        .putBoolean(KEY_TEXT_ONLY, checked[0])
                        .putBoolean(KEY_FOLLOWING_ONLY, checked[1])
                        .apply();
                    Toast.makeText(
                        activity,
                        "Saved. Scroll or refresh feed to apply.",
                        Toast.LENGTH_SHORT
                    ).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
        });
    }
}
