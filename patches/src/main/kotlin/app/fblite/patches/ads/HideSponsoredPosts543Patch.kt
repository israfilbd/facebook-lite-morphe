package app.fblite.patches.ads

import app.fblite.patches.font.AttachBaseContextFingerprint
import app.fblite.patches.settings.morpheSettingsPatch
import app.fblite.patches.shared.Constants.COMPATIBILITY_FACEBOOK_LITE_543
import app.fblite.patches.shared.Constants.requireFacebookLite543
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch

private const val EXTENSION_CLASS = "Lapp/fblite/extension/hideads543/HideSponsoredPostsPatch;"

/**
 * The same method as [hideSponsoredPostsPatch], with the names of Facebook Lite 543, where the props
 * decoder is X.15H. Each version has its own extension, because a replacement class with a name of
 * the other version would replace an unrelated class and crash the app.
 */
@Suppress("unused")
val hideSponsoredPosts543Patch = bytecodePatch(
    name = "Hide sponsored posts (v543)",
    description = "Hides sponsored posts in the news feed of Facebook Lite 543, and hides or skips sponsored reels " +
        "and reel video ads.",
    default = true
) {
    compatibleWith(COMPATIBILITY_FACEBOOK_LITE_543)

    // The settings screen holds the debug log switch and the "Hide sponsored reels" switch this patch reads.
    dependsOn(morpheSettingsPatch)

    extendWith("extensions/hideads543.mpe")

    execute {
        requireFacebookLite543()

        AttachBaseContextFingerprint.method.addInstructions(
            0,
            // attachBaseContext has many locals, so p0 and p1 are above v15 and need the range form.
            """
                invoke-static/range { p1 .. p1 }, $EXTENSION_CLASS->loadDecoder(Landroid/content/Context;)V
                invoke-static/range { p0 .. p0 }, $EXTENSION_CLASS->installReels(Landroid/app/Application;)V
            """
        )
    }
}
