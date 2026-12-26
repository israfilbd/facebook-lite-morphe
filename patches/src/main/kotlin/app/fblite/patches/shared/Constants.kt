package app.fblite.patches.shared

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException

object Constants {
    private const val VERSION_536 = "536.0.0.11.107"
    private const val VERSION_544 = "544.0.0.11.106"

    private fun facebookLite(vararg targets: AppTarget) = Compatibility(
        name = "Facebook Lite",
        packageName = "com.facebook.lite",
        apkFileType = ApkFileType.APK,
        appIconColor = 0x1877F2,
        targets = targets.toList()
    )

    /** For patches whose extensions name obfuscated classes of 536.0.0.11.107. */
    val COMPATIBILITY_FACEBOOK_LITE = facebookLite(AppTarget(version = VERSION_536))

    /** For patches whose extensions name obfuscated classes of 544.0.0.11.106. */
    val COMPATIBILITY_FACEBOOK_LITE_544 = facebookLite(AppTarget(version = VERSION_544))

    /** For patches that use no obfuscated name, so they also apply to 544.0.0.11.106. */
    val COMPATIBILITY_FACEBOOK_LITE_WITH_544 = facebookLite(
        AppTarget(version = VERSION_544),
        AppTarget(version = VERSION_536),
    )

    /**
     * Stops a patch that replaces obfuscated classes from applying to another build, even when the version check
     * is turned off. The names belong to unrelated classes there: on 543, X.1E8 is the parent of X.1E9, so
     * replacing it made Android reject X.1E9 (VerifyError) and the app crashed on refreshing the feed.
     */
    fun BytecodePatchContext.requireFacebookLite536() {
        val version = packageMetadata.versionName
        if (version != VERSION_536) {
            throw PatchException("This patch supports only Facebook Lite $VERSION_536, not $version. Turn it off.")
        }
    }

    /** The same guard as [requireFacebookLite536], for the patches that replace classes of 544.0.0.11.106. */
    fun BytecodePatchContext.requireFacebookLite544() {
        val version = packageMetadata.versionName
        if (version != VERSION_544) {
            throw PatchException("This patch supports only Facebook Lite $VERSION_544, not $version. Turn it off.")
        }
    }
}
