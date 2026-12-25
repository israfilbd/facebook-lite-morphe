package app.fblite.extension.hideads543;

import android.content.Context;
import android.util.Log;

/** Entry point called from the patched app. */
@SuppressWarnings("unused")
public final class HideSponsoredPostsPatch {
    private HideSponsoredPostsPatch() {
    }

    /**
     * Loads the replacement X.15H before the app's secondary dex exists, so that every later reference
     * to the class resolves to it.
     */
    public static void loadDecoder(Context context) {
        try {
            AdLog.init(context);
            OriginalClass.dataDir = context.getApplicationInfo().dataDir;
            Class.forName("X.15H", false, HideSponsoredPostsPatch.class.getClassLoader());
        } catch (Throwable t) {
            Log.e(OriginalClass.TAG, "Could not load the replacement decoder", t);
        }
    }
}
