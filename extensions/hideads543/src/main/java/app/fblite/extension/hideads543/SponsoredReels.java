package app.fblite.extension.hideads543;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Sponsored reels and reel video ads of Facebook Lite 543.0.0.6.108.
 *
 * A reel is an ad when its component tree carries a "Sponsored" label (see {@link SponsoredPosts#isLabel}), or
 * when its video's tracking JSON names an "adid" ({@link AdVideos}, in any language). The server updates the list
 * by child index, so nothing is removed. An ad is handled twice over:
 * <ul>
 * <li>as its data is decoded ({@link #afterDecode}), it is flagged hidden with height 0;</li>
 * <li>a scan of the list every half second makes its item unsnappable, so a swipe goes past it, and moves the
 * pager one reel on when an ad is on screen all the same.</li>
 * </ul>
 * Marks are undone when a reel turns out not to be an ad, because the server rebinds items. A label detection next
 * to another one, or in a list where too many reels look sponsored, is ignored.
 *
 * Names in 543.0.0.6.108 (536 name in brackets): pager X.11B [X.12u] with layout A05, snap A08, handler A09 and
 * ASs() true when horizontal [APY]; items in layout.A0D [A0E]; item X.10C [X.12L] with tree in A0B.A04
 * [A0C.A04] and A0N false when a swipe skips it [A0O]; component flag X.0hV.A34 [X.0hd.A31]; child position
 * X.0zc.A02(View); handler X.11w.A05(int) scrolls to an item [A04].
 */
public final class SponsoredReels {
    private static final long SCAN_INTERVAL_MS = 500;
    private static final long SETTLE_MS = 1100;
    private static final long SETTLE_HIDDEN_MS = 250;
    private static final int MAX_SPONSORED_PERCENT = 35;
    private static final int MIN_ITEMS_FOR_SHARE = 8;
    private static final int MAX_CLIMB = 12;
    /** A reel this big has been filled in by the server; a smaller one may still be decoding. */
    private static final int MIN_NODES_BOUND = 40;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    /** Containers that hold the reels of a Reels list, learned by the scan. */
    private static final Map<Object, Boolean> LISTS = Collections.synchronizedMap(new WeakHashMap<Object, Boolean>());
    /** Collapsed reel -> {hidden, height, stops} before. */
    private static final Map<Object, Object[]> COLLAPSED = Collections.synchronizedMap(new WeakHashMap<Object, Object[]>());
    private static final Map<Object, Boolean> ORIGINAL_SNAPPABLE = new WeakHashMap<>();
    private static final Map<Object, Boolean> ORIGINAL_STOPS = new WeakHashMap<>();

    private static Activity front;
    private static boolean resolved;
    private static boolean disabled;
    private static int failures;
    private static int decodeFailures;

    private static Class<?> pagerClass, itemClass, renderClass, componentClass;
    private static Method horizontal, positionOf;
    private static Field fLayout, fSnap, fHandler, fMode, fItems, fRender, fSnappable, fTree;
    private static Field fParent, fHeight, fHidden, fStops;

    private static int lastShown = -1;
    private static int previousShown = -1;
    private static int lastCount = -1;
    private static Object lastTree;
    private static long lastChange;
    private static long lastSkip;
    private static String lastSummary = "";

    private SponsoredReels() {
    }

    static void install(Application application) {
        application.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            @Override
            public void onActivityResumed(Activity activity) {
                if (!activity.getClass().getName().equals("com.facebook.lite.MainActivity")) return;
                AdLog.init(activity.getApplicationContext());
                front = activity;
                MAIN.removeCallbacks(SCAN);
                MAIN.postDelayed(SCAN, SCAN_INTERVAL_MS);
            }

            @Override
            public void onActivityPaused(Activity activity) {
                if (front != activity) return;
                front = null;
                MAIN.removeCallbacks(SCAN);
            }

            @Override
            public void onActivityCreated(Activity activity, Bundle state) {
            }

            @Override
            public void onActivityStarted(Activity activity) {
            }

            @Override
            public void onActivityStopped(Activity activity) {
            }

            @Override
            public void onActivitySaveInstanceState(Activity activity, Bundle state) {
            }

            @Override
            public void onActivityDestroyed(Activity activity) {
            }
        });
    }

    private static final Runnable SCAN = new Runnable() {
        @Override
        public void run() {
            Activity activity = front;
            if (activity == null || disabled) return;
            try {
                if (AdLog.setting("reels_hide_ads", true)) {
                    if (!resolved) resolve();
                    scan(activity.getWindow().getDecorView());
                }
                failures = 0;
            } catch (Throwable t) {
                // A list changing under the scan is normal; only repeated failures switch this off.
                failures++;
                AdLog.log("reels543", "Reels scan failed (" + failures + "/5)", t);
                if (failures >= 5) {
                    disabled = true;
                    Log.e(OriginalClass.TAG, "Skipping sponsored reels failed, turning it off", t);
                }
            }
            MAIN.postDelayed(this, SCAN_INTERVAL_MS);
        }
    };

    private static void scan(View view) throws Exception {
        if (view.getVisibility() != View.VISIBLE) return;
        if (pagerClass.isInstance(view)) {
            if (isReels(view)) handle((ViewGroup) view);
            return;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) scan(group.getChildAt(i));
        }
    }

    /** Vertical and snapping one item at a time. The feed's lists do not snap. */
    private static boolean isReels(View pager) throws Exception {
        if ((Boolean) horizontal.invoke(pager)) return false;
        Object snap = fSnap.get(pager);
        return snap != null && fMode.getInt(snap) != 0;
    }

    private static void handle(ViewGroup pager) throws Exception {
        Object layout = fLayout.get(pager);
        Object list = layout == null ? null : fItems.get(layout);
        if (!(list instanceof List)) return;
        List<?> items = (List<?>) list;
        int count = items.size();
        Object[] item = new Object[count];
        Object[] tree = new Object[count];
        for (int i = 0; i < count; i++) {
            item[i] = items.get(i);
            if (!itemClass.isInstance(item[i])) continue;
            Object render = fRender.get(item[i]);
            if (renderClass.isInstance(render)) tree[i] = fTree.get(render);
            if (!componentClass.isInstance(tree[i])) tree[i] = null;
        }

        // The video on each item view says whether it is an ad; the item on screen is the most visible view.
        int shown = -1;
        int bestVisible = 0;
        for (int i = 0; i < pager.getChildCount(); i++) {
            View child = pager.getChildAt(i);
            int position = (Integer) positionOf.invoke(null, child);
            if (position < 0 || position >= count) continue;
            if (tree[position] != null) AdVideos.check(child, tree[position]);
            int visible = Math.min(child.getBottom(), pager.getHeight()) - Math.max(child.getTop(), 0);
            if (visible > bestVisible && visible >= pager.getHeight() * 0.55f) {
                bestVisible = visible;
                shown = position;
            }
        }

        boolean[] video = new boolean[count];
        boolean[] label = new boolean[count];
        int detected = 0;
        for (int i = 0; i < count; i++) {
            if (tree[i] == null) continue;
            video[i] = AdVideos.isAd(tree[i]);
            label[i] = !video[i] && SponsoredPosts.hasLabel(tree[i]);
            if (video[i] || label[i]) detected++;
        }
        boolean unreliable = count >= MIN_ITEMS_FOR_SHARE && detected * 100 / count > MAX_SPONSORED_PERCENT;
        boolean[] ad = new boolean[count];
        for (int i = 0; i < count; i++) {
            ad[i] = video[i] || (label[i] && !unreliable && !(i > 0 && label[i - 1]) && !(i < count - 1 && label[i + 1]));
        }

        for (int i = 0; i < count; i++) {
            if (item[i] == null || tree[i] == null) continue;
            Object parent = fParent.get(tree[i]);
            if (parent != null) LISTS.put(parent, Boolean.TRUE);
            if (ad[i]) {
                if (!ORIGINAL_SNAPPABLE.containsKey(item[i])) {
                    // An item built from a collapsed reel is already unsnappable.
                    ORIGINAL_SNAPPABLE.put(item[i], COLLAPSED.containsKey(tree[i]) ? stopsBefore(tree[i]) : fSnappable.getBoolean(item[i]));
                }
                if (!ORIGINAL_STOPS.containsKey(tree[i])) ORIGINAL_STOPS.put(tree[i], stopsBefore(tree[i]));
                fSnappable.setBoolean(item[i], false);
                fStops.setBoolean(tree[i], false);
            } else {
                Boolean snappable = ORIGINAL_SNAPPABLE.remove(item[i]);
                if (snappable != null) fSnappable.setBoolean(item[i], snappable);
                Boolean stops = ORIGINAL_STOPS.remove(tree[i]);
                if (stops != null) fStops.setBoolean(tree[i], stops);
            }
        }

        long now = SystemClock.uptimeMillis();
        if (AdLog.enabled()) summarize(tree, ad, video, label, shown);

        Object shownTree = shown >= 0 ? tree[shown] : null;
        if (count != lastCount || shownTree != lastTree || scrollState(pager) != 0) lastChange = now;
        if (shown != lastShown) {
            previousShown = lastShown;
            lastChange = now;
        }
        lastCount = count;
        lastTree = shownTree;
        lastShown = shown;

        // Act only when an ad is on screen and nothing has moved for a while, and only by one reel.
        if (shown < 0 || !ad[shown]) return;
        long settle = shownTree != null && COLLAPSED.containsKey(shownTree) ? SETTLE_HIDDEN_MS : SETTLE_MS;
        if (now - lastChange < settle || now - lastSkip <= 900) return;
        int target = shown + (previousShown >= 0 && previousShown > shown ? -1 : 1);
        if (target < 0 || target >= count || ad[target] || item[target] == null || !fSnappable.getBoolean(item[target])) return;
        Object handler = fHandler.get(pager);
        if (handler == null) return;
        AdLog.log("reels543", "SKIP sponsored reel " + shown + " -> " + target + " of " + count);
        handler.getClass().getMethod("A05", int.class).invoke(handler, target);
        lastSkip = now;
    }

    private static int scrollState(View pager) {
        try {
            return (Integer) pager.getClass().getMethod("getScrollState").invoke(pager);
        } catch (Throwable t) {
            return 0;
        }
    }

    private static boolean stopsBefore(Object tree) throws Exception {
        Object[] original = COLLAPSED.get(tree);
        return original != null ? (Boolean) original[2] : fStops.getBoolean(tree);
    }

    // ------------------------------------------------------------------------------------ decode time

    /** Called after the app decoded a component: collapses sponsored reels before the pager lays them out. */
    static void afterDecode(Object component) {
        if (component == null || disabled || LISTS.isEmpty() || decodeFailures >= 25) return;
        try {
            if (!resolved || !AdLog.setting("reels_hide_ads", true)) return;
            Object child = null;
            Object node = component;
            for (int i = 0; i <= MAX_CLIMB && node != null; i++) {
                if (LISTS.containsKey(node)) {
                    Object[] reels = SponsoredPosts.children(node);
                    for (int j = 0; j < reels.length; j++) {
                        if (child == null || reels[j] == child) evaluate(reels, j);
                    }
                    break;
                }
                child = node;
                node = fParent.get(node);
            }
            decodeFailures = 0;
        } catch (Throwable t) {
            decodeFailures++;
            AdLog.log("reels543", "Decode filter failed (" + decodeFailures + "/25)", t);
        }
    }

    private static void evaluate(Object[] reels, int i) throws Exception {
        Object reel = reels[i];
        if (!componentClass.isInstance(reel)) return;
        boolean ad = AdVideos.isAd(reel);
        if (!ad && SponsoredPosts.hasLabel(reel)) {
            ad = !(i > 0 && SponsoredPosts.hasLabel(reels[i - 1]))
                    && !(i < reels.length - 1 && SponsoredPosts.hasLabel(reels[i + 1]));
        }
        if (ad) {
            synchronized (COLLAPSED) {
                if (!COLLAPSED.containsKey(reel)) {
                    COLLAPSED.put(reel, new Object[] {fHidden.getBoolean(reel), fHeight.getInt(reel), fStops.getBoolean(reel)});
                    AdLog.log("reels543", "HIDE sponsored reel " + i + " of " + reels.length + " at decode");
                }
            }
            fHidden.setBoolean(reel, true);
            fHeight.setInt(reel, 0);
            fStops.setBoolean(reel, false);
        } else if (COLLAPSED.containsKey(reel) && SponsoredPosts.size(reel) >= MIN_NODES_BOUND) {
            Object[] original = COLLAPSED.remove(reel);
            if (original == null) return;
            if (fHidden.getBoolean(reel) && fHeight.getInt(reel) == 0) {
                fHidden.setBoolean(reel, (Boolean) original[0]);
                fHeight.setInt(reel, (Integer) original[1]);
            }
            fStops.setBoolean(reel, (Boolean) original[2]);
        }
    }

    // ------------------------------------------------------------------------------------ debug, setup

    /** Debug log (Morphe settings, Debug logging): the list, and the texts of the reel on screen. */
    private static void summarize(Object[] tree, boolean[] ad, boolean[] video, boolean[] label, int shown) {
        try {
            StringBuilder flags = new StringBuilder();
            for (int i = 0; i < tree.length; i++) {
                flags.append(tree[i] == null ? '?' : ad[i] ? (video[i] ? 'V' : 'S') : label[i] ? 's' : '.');
            }
            String line = "REELS items=" + tree.length + " shown=" + shown + " " + flags;
            if (shown >= 0 && tree[shown] != null) {
                line += "\n    on screen: " + AdLog.cut(SponsoredPosts.describe(tree[shown]), 600);
            }
            if (line.equals(lastSummary)) return;
            lastSummary = line;
            AdLog.log("reels543", line);
        } catch (Throwable ignored) {
        }
    }

    private static synchronized void resolve() throws Exception {
        ClassLoader app = SponsoredReels.class.getClassLoader();
        pagerClass = Class.forName("X.11B", false, app);
        itemClass = Class.forName("X.10C", false, app);
        renderClass = Class.forName("X.106", false, app);
        componentClass = Class.forName("X.0hV", false, app);
        horizontal = pagerClass.getMethod("ASs");
        positionOf = Class.forName("X.0zc", false, app).getMethod("A02", View.class);
        fLayout = declared(pagerClass, "A05");
        fSnap = declared(pagerClass, "A08");
        fHandler = declared(pagerClass, "A09");
        fMode = declared(Class.forName("X.0zb", false, app), "A02");
        fItems = declared(Class.forName("com.facebook.lite.components.scroll.AbsoluteLayoutManager", false, app), "A0D");
        fRender = declared(itemClass, "A0B");
        fSnappable = declared(itemClass, "A0N");
        fTree = declared(renderClass, "A04");
        fParent = declared(componentClass, "A1A");
        fHeight = declared(componentClass, "A0k");
        fHidden = declared(componentClass, "A2g");
        fStops = declared(componentClass, "A34");
        resolved = true;
    }

    private static Field declared(Class<?> owner, String name) throws Exception {
        Field f = owner.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }
}
