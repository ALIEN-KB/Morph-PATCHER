package app.nsfwkiller.extension;

import android.util.Log;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Helper for X (Twitter) sensitive media interstitial synthesis when the server
 * omits BlurImageInterstitial (e.g. non-VPN regions) even though SensitiveMediaWarning
 * or isPossiblySensitive is set. Discovers every required class from the live presenter
 * object graph and constructor signatures with zero hardcoded obfuscated class names.
 */
@SuppressWarnings("unused")
public final class XSensitiveMediaHelper {
    private static final String TAG = "MorpheNSFW";
    private static volatile boolean initialized = false;
    private static volatile boolean initFailed = false;

    private static Field presenterPostField;
    private static Field postInterstitialField;
    private static Field postContentField;
    private static Field possiblySensitiveField;
    private static Method postMediaMethod;
    private static volatile Method mediaWarningMethod;
    private static volatile Method warningAnyMethod;

    private static Object alignmentNatural;
    private static Constructor<?> richTextCtor;
    private static Constructor<?> blurInterstitialCtor;
    private static Constructor<?> mediaInterstitialCtor;

    private XSensitiveMediaHelper() {}

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static synchronized void init(Object presenter) {
        if (initialized || initFailed) return;
        try {
            Class<?> presenterCls = presenter.getClass();
            presenterPostField = presenterCls.getDeclaredField("a");
            presenterPostField.setAccessible(true);

            Class<?> postCls = presenterPostField.getType();
            postInterstitialField = postCls.getDeclaredField("f");
            postInterstitialField.setAccessible(true);
            postContentField = postCls.getDeclaredField("b");
            postContentField.setAccessible(true);
            postMediaMethod = postCls.getMethod("h");

            Class<?> postContentCls = postContentField.getType();
            possiblySensitiveField = postContentCls.getDeclaredField("H");
            possiblySensitiveField.setAccessible(true);

            // Walk postInterstitial -> MediaInterstitial(BlurInterstitial) ->
            // BlurInterstitial(double, RichText, RichText, EnumD, ArrayList) ->
            // RichText(String, boolean, AlignmentEnum, List) with zero Class.forName lookups.
            Class<?> interstitialCls = postInterstitialField.getType();
            for (Constructor<?> ctor : interstitialCls.getConstructors()) {
                Class<?>[] params = ctor.getParameterTypes();
                if (params.length == 1 && !params[0].isPrimitive()) {
                    mediaInterstitialCtor = ctor;
                    break;
                }
            }
            if (mediaInterstitialCtor == null) {
                throw new NoSuchMethodException("1-arg MediaInterstitial constructor not found on " + interstitialCls.getName());
            }

            Class<?> blurCls = mediaInterstitialCtor.getParameterTypes()[0];
            for (Constructor<?> ctor : blurCls.getConstructors()) {
                Class<?>[] params = ctor.getParameterTypes();
                if (params.length == 5
                        && params[0] == double.class
                        && params[1] == params[2]
                        && ArrayList.class.isAssignableFrom(params[4])) {
                    blurInterstitialCtor = ctor;
                    break;
                }
            }
            if (blurInterstitialCtor == null) {
                throw new NoSuchMethodException("5-arg BlurInterstitial constructor not found on " + blurCls.getName());
            }

            Class<?> richTextCls = blurInterstitialCtor.getParameterTypes()[1];
            for (Constructor<?> ctor : richTextCls.getConstructors()) {
                Class<?>[] params = ctor.getParameterTypes();
                if (params.length == 4
                        && params[0] == String.class
                        && params[1] == boolean.class
                        && params[2].isEnum()
                        && List.class.isAssignableFrom(params[3])) {
                    richTextCtor = ctor;
                    break;
                }
            }
            if (richTextCtor == null) {
                throw new NoSuchMethodException("4-arg RichText constructor not found on " + richTextCls.getName());
            }

            Class<?> alignEnumCls = richTextCtor.getParameterTypes()[2];
            alignmentNatural = Enum.valueOf((Class<Enum>) alignEnumCls, "Natural");

            initialized = true;
        } catch (Throwable t) {
            initFailed = true;
            Log.w(TAG, "XSensitiveMediaHelper init failed (likely unsupported X version); disabling synthesis safely.", t);
        }
    }

    private static boolean hasSensitiveMediaWarning(Object mediaItem) {
        if (mediaItem == null) return false;
        try {
            Method warnMethod = mediaWarningMethod;
            if (warnMethod == null) {
                warnMethod = mediaItem.getClass().getMethod("j");
                mediaWarningMethod = warnMethod;
            }
            Object warning = warnMethod.invoke(mediaItem);
            if (warning == null) return false;

            Method anyMethod = warningAnyMethod;
            if (anyMethod == null) {
                anyMethod = warning.getClass().getMethod("a");
                warningAnyMethod = anyMethod;
            }
            return Boolean.TRUE.equals(anyMethod.invoke(warning));
        } catch (Throwable t) {
            Log.w(TAG, "XSensitiveMediaHelper warning lookup failed on this X version.", t);
            return false;
        }
    }

    public static void ensureInterstitial(Object presenter) {
        if (presenter == null || initFailed) return;
        if (!initialized) {
            init(presenter);
            if (!initialized) return;
        }
        try {
            Object post = presenterPostField.get(presenter);
            if (post == null || postInterstitialField.get(post) != null) return;

            boolean isPossiblySensitive = false;
            Object content = postContentField.get(post);
            if (content != null) {
                isPossiblySensitive = possiblySensitiveField.getBoolean(content);
            }

            boolean hasSensitiveWarning = isPossiblySensitive;
            if (!hasSensitiveWarning) {
                Object mediaObj = postMediaMethod.invoke(post);
                if (mediaObj instanceof Iterable) {
                    for (Object item : (Iterable<?>) mediaObj) {
                        if (hasSensitiveMediaWarning(item)) {
                            hasSensitiveWarning = true;
                            break;
                        }
                    }
                }
            }
            if (!hasSensitiveWarning) return;

            Object desc = richTextCtor.newInstance(
                    "", false, alignmentNatural, Collections.emptyList());
            Object title = richTextCtor.newInstance(
                    "Sensitive content", false, alignmentNatural, Collections.emptyList());
            Object blur = blurInterstitialCtor.newInstance(
                    0.0d, desc, title, null, new ArrayList<>());
            Object interstitial = mediaInterstitialCtor.newInstance(blur);
            postInterstitialField.set(post, interstitial);
        } catch (Throwable t) {
            Log.e(TAG, "ensureInterstitial failed", t);
        }
    }
}
