# Morphe NSFW Killer Patches

Morphe patches to block adult/NSFW content, lock sensitive media settings, and prevent unblurring on **X (Twitter)** and **Reddit**.

## About

- **Default ON**: Forces sensitive/NSFW filtering ON, hides/locks the sensitive media toggles in Settings, hides the "Show" unblur button, and forces Search safe mode ON.
- **Optional modes (default OFF)** — toggle in Morphe Manager when patching:
  - **Text-only mode**: Removes all images, GIFs, and videos so only text posts are shown.
  - **Following-only media**: Shows images and videos only from accounts you follow (X) or subreddits you are subscribed to (Reddit).

### How to use these patches

Click the button below, or manually add this repo URL to Morphe Manager: `https://github.com/ALIEN-KB/morphe-nsfw-killer-patches`

<a href="https://morphe.software/add-source?github=ALIEN-KB/morphe-nsfw-killer-patches">
  <img src=".github/assets/add-to-morphe.svg" alt="Add to Morphe" height="48">
</a>

## 🩹 Patches list

<!-- PATCHES_START -->
> **[v1.1.5](https://github.com/ALIEN-KB/morphe-nsfw-killer-patches/releases/tag/v1.1.5)**&nbsp;&nbsp;&middot;&nbsp;&nbsp;`main`&nbsp;&nbsp;&middot;&nbsp;&nbsp;**13 patches** across **2 apps**&nbsp;&nbsp;&middot;&nbsp;&nbsp;[Full details](PATCHES.md)

| # | App | Patches | Version | Package |
|---|---|---|---|---|
| 1 | [**Reddit**](PATCHES.md#reddit-comredditfrontpage) | 5 | `2026.51.0` | [`com.reddit.frontpage`](https://play.google.com/store/apps/details?id=com.reddit.frontpage) |
| 2 | [**X**](PATCHES.md#x-comtwitterandroid) | 8 | `12.53.0-prod.01` | [`com.twitter.android`](https://play.google.com/store/apps/details?id=com.twitter.android) |
<!-- PATCHES_END -->

### 🛠️ Building locally

- Run `./gradlew buildAndroid`
- The built patches .mpp file is found in `patches/build/libs/patches-*.mpp`
- Patch the mpp file using [Morphe-Desktop](https://github.com/MorpheApp/morphe-desktop)
  like any other patch bundle.

See the [Morphe documentation](https://github.com/MorpheApp/morphe-documentation) for more information.

## 📜 License

UserXYZ Patches are licensed under the [GNU General Public License v3.0](LICENSE)
