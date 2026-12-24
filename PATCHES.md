# Patches

> Generated from `patches-list.json` — **v1.0.0** (`main`) · **9 patches** across **2 apps** · back to [README](README.md)

---

## Reddit (com.reddit.frontpage)

**Supported versions:** `2026.51.0`

| Patch | Details |
|---|---|
| **Force hide NSFW content** | Forces 'Show NSFW (18+)' OFF and 'Blur NSFW images' ON for both logged-in and Anonymous/Incognito sessions. |
| **Lock NSFW settings toggles** | Disables the 'Show NSFW (18+)' and 'Blur NSFW images' switches in Reddit Settings so they cannot be turned off. |
| **Media filter mode** | Optional media filter: choose between an in-app toggle menu (tap 'Blur NSFW images' in Settings -&gt; View Options), Following-only media (subscribed subreddits only), or Text-only mode.<br><sub>Options: Filter mode</sub> |

---

## X (com.twitter.android)

**Supported versions:** `12.53.0-prod.01`

| Patch | Details |
|---|---|
| **Force hide sensitive media** | Forces 'Display sensitive media' OFF and DM NSFW media filtering ON, overriding your X account settings. |
| **Force search safe mode** | Forces SearchSafetySettings.hideSensitiveContent to TRUE so X Search always hides sensitive content. |
| **Force sensitive media blur (no VPN)** | Forces sensitive-flagged media (adultContent / graphicViolence) to stay blurred even when X's server omits the interstitial (e.g. without a VPN). |
| **Hide sensitive media settings** | Removes the Sensitive media settings entry from X Settings search and the 'Content you see' menu so the toggle cannot be turned on. |
| **Lock NSFW blur overlay** | Hides the 'Show' button on blurred sensitive media overlays so adult/sensitive content stays permanently blurred. |
| **Media filter mode** | Optional media filter: choose between an in-app toggle menu ('NSFW Killer Modes' in Content you see), Following-only media (followed accounts only), or Text-only mode.<br><sub>Options: Filter mode</sub> |

---
