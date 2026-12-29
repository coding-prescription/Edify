# Edify v1.0.0 — Phase 7X

Edify is a private family fork of SmartTube for remote-controlled TVs. Its music interface includes a vinyl-style player, playlists and a playback queue. Phase 7X centers the search field, improves remote navigation through viewing history, and restores focus when returning from playback to the TikTok inbox.

## Install on your TV

1. Sign in to GitHub with the account invited to this repository. Open Releases and choose **Edify v1.0.0 — Phase 7X**.
2. Download **Edify-v1.0.0-armeabi-v7a.apk** and **SHA256SUMS.txt**. On a Mac, run `shasum -a 256 -c SHA256SUMS.txt` in the download folder. The expected result is `OK`.
3. Transfer the APK to an Android TV or Fire TV that supports 32-bit ARM apps. The manifest requires Android 4.2 (API 17) or later. Streaming requires internet access.
4. Open the APK with a file manager, allow that app to install unknown apps if prompted, and choose **Install**. If Android reports a signature conflict, keep the existing installation and check with the sender before uninstalling anything.

The approved APK is a debug-signed build of version 32.87, package `org.smarttube.beta`. CleanYourTV is optional. If you already use it, its media controls can operate Edify’s active playback session, including queue shuffle and repeat.

## Source and credits

Based on [SmartTube](https://github.com/yuliskov/SmartTube) by yuliskov and contributors. See [LICENSE](LICENSE), the [upstream README](README.upstream.md), and the license files in the component directories. The approved Edify source revision is `dee102ac77042638cd171078ae6fe6d749958246`.

For source development, run these commands once after cloning. Use a checkout without sibling SharedModules or MediaServiceCore directories because Gradle gives those siblings precedence.

```sh
git submodule update --init --recursive
git -C MediaServiceCore apply --unidiff-zero --whitespace=nowarn ../patches/MediaServiceCore.patch
```

This reconstructs the Phase 7X MediaServiceCore tree from public upstream source and the included Edify changes. SharedModules is pinned to its original upstream revision. J2V8 source and its Eclipse Public License are in SharedModules/j2v8.
