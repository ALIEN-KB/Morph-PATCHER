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
 * or isPossiblySensitive is set. Fails safely with diagnostic logging on unsupported versions.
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
    private static Method mediaWarningMethod;
    private static Method warningAnyMethod;

    private static Object alignmentNatural;
    private static Constructor<?> richTextCtor;
    private static Constructor<?> blurInterstitialCtor;
    private static Constructor<?> mediaInterstitialCtor;

    private XSensitiveMediaHelper() {}

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static synchronized void init(ClassLoader cl) {
        if (initialized || initFailed) return;
        if (cl == null) {
            initFailed = true;
            Log.w(TAG, "XSensitiveMediaHelper: ClassLoader unavailable; disabling interstitial synthesis safely.");
            return;
        }
        try {
            Class<?> presenterCls = Class.forName("com.x.sensitivemedia.impl.q", false, cl);
            presenterPostField = presenterCls.getDeclaredField("a");
            presenterPostField.setAccessible(true);

            Class<?> postCls = Class.forName("com.x.models.s1", false, cl);
            postInterstitialField = postCls.getDeclaredField("f");
            postInterstitialField.setAccessible(true);
            postContentField = postCls.getDeclaredField("b");
            postContentField.setAccessible(true);
            postMediaMethod = postCls.getMethod("h");

            Class<?> postContentCls = Class.forName("com.x.models.v0", false, cl);
            possiblySensitiveField = postContentCls.getDeclaredField("H");
            possiblySensitiveField.setAccessible(true);

            Class<?> mediaItemCls = Class.forName("com.x.models.d5", false, cl);
            mediaWarningMethod = mediaItemCls.getMethod("j");

            Class<?> warningCls = Class.forName("com.x.models.media.d4", false, cl);
            warningAnyMethod = warningCls.getMethod("a");

            Class<?> alignEnumCls = Class.forName("com.x.models.text.l0", false, cl);
            alignmentNatural = Enum.valueOf((Class<Enum>) alignEnumCls, "Natural");

            Class<?> richTextCls = Class.forName("com.x.models.text.k0", false, cl);
            richTextCtor = richTextCls.getConstructor(
                    String.class, boolean.class, alignEnumCls, List.class);

            Class<?> enumDCls = Class.forName("com.x.models.interstitial.d", false, cl);
            Class<?> blurCls = Class.forName("com.x.models.interstitial.e", false, cl);
            blurInterstitialCtor = blurCls.getConstructor(
                    double.class, richTextCls, richTextCls, enumDCls, ArrayList.class);

            Class<?> interstitialCls = Class.forName("com.x.models.interstitial.h", false, cl);
            mediaInterstitialCtor = interstitialCls.getConstructor(blurCls);

            initialized = true;
        } catch (Throwable t) {
            initFailed = true;
            Log.w(TAG, "XSensitiveMediaHelper init failed (likely unsupported X version); disabling synthesis safely.", t);
        }
    }

    public static void ensureInterstitial(Object presenter) {
        if (presenter == null || initFailed) return;
        if (!initialized) {
            init(presenter.getClass().getClassLoader());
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
                        if (item == null) continue;
                        Object warning = mediaWarningMethod.invoke(item);
                        if (warning != null && Boolean.TRUE.equals(warningAnyMethod.invoke(warning))) {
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
