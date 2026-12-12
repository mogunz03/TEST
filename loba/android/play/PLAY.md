# L.O.B.A Keyboard on Google Play

Everything Play Console asks for, in the order it asks. Copy the text as it is.

## 1. Create the app

Play Console → **Create app**

| Field | Answer |
|---|---|
| App name | `L.O.B.A Keyboard` |
| Default language | English (United States) |
| App or game | App |
| Free or paid | Free |

## 2. Store listing (Grow → Store presence → Main store listing)

**Short description** (68 of 80):

```
Type, glide or just talk. Voice typing that never leaves your phone.
```

**Full description:**

```
L.O.B.A is a keyboard for people who would rather talk than type, and who want their words to stay on their phone.

TALK
Tap the mic key and speak. Your words appear as you say them, with capitals and spacing done for you. Speech is turned into text by your phone itself, on the device. Nothing you say is sent anywhere.

GLIDE
Slide across the letters of a word without lifting your finger. If it guesses wrong, the right word is one tap away on the strip above the keys.

TYPE
Fast two-thumb typing, suggestions as you go, and fixes for clear typos when you press space (English and French for now). Press delete straight after a fix to put back what you typed.

SMALL THINGS
• Slide along the space bar to move the cursor
• Swipe left from delete to remove whole words
• Choose how strongly the keys vibrate, from off to 5
• English, French, Chinese, Spanish, German, Italian, Portuguese, Japanese and Korean for voice. Switch with one tap.

PRIVATE BY DESIGN
The keyboard has no internet permission at all. What you type and say cannot leave your phone through it, and what you type is never recorded except as word pairs that help suggest the next word. Those stay on your phone, can be cleared in the app, and passwords and email fields are never learned.

FREE
No subscription and no account. L.O.B.A is paid for by one short sponsor a day, shown in the L.O.B.A app (never inside the keyboard), from your second week. Every ad is approved by hand and nothing about you is tracked.

Voice typing needs Android 12 or later with on-device speech recognition, which most phones have. The app shows whether your languages are ready to use offline.
```

**Graphics** (in this folder):

| Slot | File |
|---|---|
| App icon (512 × 512) | `icon-512.png` |
| Feature graphic (1024 × 500) | `feature-1024x500.png` |
| Phone screenshots (2 to 8) | Take these on your phone, see below |

Screenshots worth taking (power + volume down), in this order:
1. The keyboard open in a chat, with a half-typed message and suggestions on the strip.
2. The mic listening, words appearing on the strip.
3. A glide in progress (the trail across the letters).
4. The L.O.B.A app screen with the setup steps all done.

**Category:** Productivity. **Contact:** `reach@asmbly.tech`, website `https://asmbly.store/loba`.

## 3. App content (Policy → App content)

| Question | Answer |
|---|---|
| Privacy policy | `https://asmbly.store/privacy` (deploy the site first: it now has the L.O.B.A section) |
| App access | All functionality is available without special access |
| Ads | **Yes, my app contains ads** |
| Content rating | Category: All Other App Types. Answer No to every question about violence, sexuality, language, controlled substances, gambling, user interaction and sharing location. Expect Everyone / PEGI 3. |
| Target audience | 13 and over (13 to 15, 16 to 17, 18 and over). Not under 13, which would bring in the Families rules. |
| News app | No |
| Data safety: does the app collect or share any user data? | **No.** Voice is turned into text on the device and never sent; typing never leaves the phone; there is no network access at all. |
| Government app, financial features, health | No |

## 4. Release (Test and release → Production → Create new release)

1. Accept **Play App Signing** when asked (Google keeps the app signing key; ours is only the upload key).
2. Upload `LOBA-Keyboard-play.aab`, from the newest GitHub run of
   **L.O.B.A Keyboard (Android)** → Artifacts → `LOBA-Keyboard-play-…`.
   It only appears once the two upload-key secrets are in GitHub.
3. Release notes:
   ```
   First release: voice typing on your phone, glide typing, voice in nine languages, suggestions and typo fixes in English and French.
   ```
4. Countries: all. **Review release → Start rollout to Production.**

The first review usually takes a few days. Keyboards get a closer look, so the
privacy answers above must match the app, and they do: no internet permission,
microphone only while you dictate.

## The upload key

Made once and kept in GitHub as two repository secrets
(Settings → Secrets and variables → Actions):

- `LOBA_UPLOAD_KEYSTORE`: the key file, base64
- `LOBA_UPLOAD_PASSWORD`: its password

Keep your own copy somewhere safe (a password manager). If it is ever lost,
Google can reset the upload key from Play Console; the app itself is not lost.
Certificate SHA-256:
`1B:84:60:10:61:AD:74:A2:71:1B:39:D9:88:FD:AB:32:6A:32:AE:95:6B:3D:CB:B5:19:75:98:F8:24:F4:24:51`
