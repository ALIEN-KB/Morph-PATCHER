# Morphe NSFW Killer Patches

Morphe patches to block adult/NSFW content, lock sensitive media settings, and prevent unblurring on **X (Twitter)** and **Reddit**.

## About

- **Default ON**: Forces sensitive/NSFW filtering ON, hides/locks the sensitive media toggles in Settings, hides the "Show" unblur button, and forces Search safe mode ON.
- **Optional patch (default OFF)** — enable **Media filter mode** in Morphe Manager and pick one mode:
  - **In-app toggle menu**: Switch live between Text-only mode and Following-only media inside the app (Reddit: tap *Blur NSFW images* in *Settings -> View Options*; X: *NSFW Killer Modes* under *Content you see*).
  - **Following-only media**: Shows images and videos only from accounts you follow (X) or subreddits you are subscribed to (Reddit).
  - **Text-only mode**: Removes all images, GIFs, and videos so only text posts are shown.

### Compatibility & third-party bundles

- Uses a unique `app.nsfwkiller` namespace and `extensions/nsfwkiller.mpe` extension archive so it never collides with other template-based Morphe bundles (such as Morphe Patches).
- **Reddit**: Stacks cleanly with **Morphe Patches 2.7.0** (verified on Reddit `2026.40.0`). Note that Morphe Patches already includes *Fix NSFW warnings and unintended reveals* and *Permanently disable NSFW content*, so you can combine or choose whichever set fits your needs.
- **X**: Includes experimental unversioned fallback alongside tested `12.53.0-prod.01`.

### How to use these patches

Click the button below, or manually add this repo URL to Morphe Manager: `https://github.com/ALIEN-KB/Morph-PATCHER`

<a href="https://morphe.software/add-source?github=ALIEN-KB/Morph-PATCHER">
  <img src=".github/assets/add-to-morphe.svg" alt="Add to Morphe" height="48">
</a>

## 🩹 Patches list

<!-- PATCHES_START -->
> **[v1.0.0](https://github.com/ALIEN-KB/Morph-PATCHER/releases/tag/v1.0.0)**&nbsp;&nbsp;&middot;&nbsp;&nbsp;`main`&nbsp;&nbsp;&middot;&nbsp;&nbsp;**9 patches** across **2 apps**&nbsp;&nbsp;&middot;&nbsp;&nbsp;[Full details](PATCHES.md)

| # | App | Patches | Version | Package |
|---|---|---|---|---|
| 1 | [**Reddit**](PATCHES.md#reddit-comredditfrontpage) | 3 | `2026.51.0` | [`com.reddit.frontpage`](https://play.google.com/store/apps/details?id=com.reddit.frontpage) |
| 2 | [**X**](PATCHES.md#x-comtwitterandroid) | 6 | `12.53.0-prod.01` | [`com.twitter.android`](https://play.google.com/store/apps/details?id=com.twitter.android) |
<!-- PATCHES_END -->

### 🛠️ Building locally

- Run `./gradlew buildAndroid`
- The built patches .mpp file is found in `patches/build/libs/patches-*.mpp`
- Patch the mpp file using [Morphe-Desktop](https://github.com/MorpheApp/morphe-desktop)
  like any other patch bundle.

See the [Morphe documentation](https://github.com/MorpheApp/morphe-documentation) for more information.

## 📜 License

Morphe NSFW Killer Patches are licensed under the [GNU General Public License v3.0](LICENSE)
