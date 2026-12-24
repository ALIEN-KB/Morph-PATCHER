# Patches

> Generated from `patches-list.json` — **v1.1.5** (`main`) · **13 patches** across **2 apps** · back to [README](README.md)

---

## Reddit (com.reddit.frontpage)

**Supported versions:** `2026.51.0`

| Patch | Details |
|---|---|
| **Following-only media** | Optional mode: shows images and videos only from subreddits you are subscribed to. Unjoined subreddits render as text-only. |
| **Force hide NSFW content** | Forces 'Show NSFW (18+)' OFF and 'Blur NSFW images' ON for both logged-in and Anonymous/Incognito sessions. |
| **In-app mode settings** | Optional: tapping 'Blur NSFW images' in Reddit Settings -&gt; View Options opens an in-app menu to toggle Text-only mode and Following-only media (NSFW blur stays locked ON). |
| **Lock NSFW settings toggles** | Disables the 'Show NSFW (18+)' and 'Blur NSFW images' switches in Reddit Settings so they cannot be turned off. |
| **Text-only mode** | Optional mode: removes all images, videos, and media previews from Reddit posts so only text posts are shown. |

---

## X (com.twitter.android)

**Supported versions:** `12.53.0-prod.01`

| Patch | Details |
|---|---|
| **Following-only media** | Optional mode: shows images and videos only from accounts you follow. Posts and reposts from other accounts render as text-only. |
| **Force hide sensitive media** | Forces 'Display sensitive media' OFF and DM NSFW media filtering ON, overriding your X account settings. |
| **Force search safe mode** | Forces SearchSafetySettings.hideSensitiveContent to TRUE so X Search always hides sensitive content. |
| **Force sensitive media blur (no VPN)** | Forces sensitive-flagged media (adultContent / graphicViolence) to stay blurred even when X's server omits the interstitial (e.g. without a VPN). |
| **Hide sensitive media settings** | Removes the Sensitive media settings entry from X Settings search and the 'Content you see' menu so the toggle cannot be turned on. |
| **In-app mode settings** | Optional: adds an 'NSFW Killer Modes' menu inside X Settings -&gt; Privacy and safety -&gt; Content you see to toggle Text-only mode and Following-only media live inside the app. |
| **Lock NSFW blur overlay** | Hides the 'Show' button on blurred sensitive media overlays so adult/sensitive content stays permanently blurred. |
| **Text-only mode** | Optional mode: removes all images, GIFs, and videos from X posts and reposts so only text posts are shown. |

---
