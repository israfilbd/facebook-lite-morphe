# facebook-lite-morphe

Morphe patches for Facebook Lite (`com.facebook.lite`, `536.0.0.11.107`).

On `543.0.0.6.108` only Disable in-app browser, Install beside Meta's apps, Morphe settings and
Use system font apply. There, Morphe settings is for the font size; video and ad switches have no effect. The other
patches are for 536 only.

- [Add to Morphe](https://morphe.software/add-source?github=ngkbthg/facebook-lite-morphe)
- [Releases](https://github.com/ngkbthg/facebook-lite-morphe/releases)
- [Changelog](CHANGELOG.md)
- [License (GPLv3)](LICENSE)

## Patches

<!-- PATCHES_START -->
[v1.6.16](https://github.com/israfilbd/facebook-lite-morphe/releases/tag/v1.6.16) (`main`, 13 patches)

- [Clone install](patches/src/main/kotlin/app/fblite/patches/coexist/ClonePatch.kt)
- [Disable in-app browser](patches/src/main/kotlin/app/fblite/patches/browser/DisableInAppBrowserPatch.kt)
- [Double tap to seek](patches/src/main/kotlin/app/fblite/patches/video/VideoFeaturePatches.kt)
- [Hide sponsored posts](patches/src/main/kotlin/app/fblite/patches/ads/HideSponsoredPostsPatch.kt)
- [Hide sponsored posts (v543)](patches/src/main/kotlin/app/fblite/patches/ads/HideSponsoredPosts543Patch.kt)
- [Install beside Meta's apps](patches/src/main/kotlin/app/fblite/patches/coexist/InstallBesideMetaAppsPatch.kt)
- [Morphe settings](patches/src/main/kotlin/app/fblite/patches/settings/MorpheSettingsPatch.kt)
- [Open profile when no reels](patches/src/main/kotlin/app/fblite/patches/video/VideoFeaturePatches.kt)
- [Seek bar for short videos](patches/src/main/kotlin/app/fblite/patches/video/VideoFeaturePatches.kt)
- [Skip creator's Reels page](patches/src/main/kotlin/app/fblite/patches/video/VideoFeaturePatches.kt)
- [Use system font](patches/src/main/kotlin/app/fblite/patches/font/UseSystemFontPatch.kt)
- [Use system font in feed](patches/src/main/kotlin/app/fblite/patches/font/UseSystemFontInFeedPatch.kt)
- [Video download and auto next reel](patches/src/main/kotlin/app/fblite/patches/video/VideoToolsPatch.kt)
<!-- PATCHES_END -->

## Build

```sh
./gradlew buildAndroid
```

## Credits

- [ToThangGTVT/morphe-fb-lite](https://github.com/ToThangGTVT/morphe-fb-lite)
- [MorpheApp/morphe-patches-template](https://github.com/MorpheApp/morphe-patches-template)
