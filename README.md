<h1 align="center">LiquidSurf</h1>

<p align="center">
  <a href="https://github.com/enes-github/LiquidSurf/releases/latest"><img src="https://img.shields.io/github/v/release/enes-github/LiquidSurf?label=download&color=3F6F8F"></a>
  <img src="https://img.shields.io/badge/Android-12%2B-34C759">
  <img src="https://img.shields.io/badge/license-GPL--3.0-0A84FF">
</p>

<p align="center">
  A fast, private Android browser with a "Liquid Glass" look, built on the Chromium WebView.<br>
  Kotlin · Jetpack Compose · Chromium WebView
</p>

<p align="center">
  <img src="docs/screenshots/home.jpg" width="200">
  <img src="docs/screenshots/news-feed.jpg" width="200">
  <img src="docs/screenshots/browsing.jpg" width="200">
  <img src="docs/screenshots/tabs.jpg" width="200">
</p>

> A personal project, not affiliated with Google, Apple or Microsoft. Pages are rendered by
> Android's own Chromium WebView; LiquidSurf is the interface around it.

---

## ✨ Features

### 🏠 A Start Page that is yours
A calm page with a greeting, the date and your favorites — and the news one pull away.

- **Free-form favorites.** Hold a tile and drag it to *any* cell; whoever is in the way
  slides over to make room, like a phone launcher. Icons are fetched from each site.
- **Suggestions you can pin.** Empty spots fill with the sites you open most; pin one and
  it stays.
- **Frequently visited, Reading list and Bookmarks**, each switchable, with your own
  counts, icon shape and background colour style.

<p align="center">
  <img src="docs/screenshots/home-light.jpg" width="220">
  <img src="docs/screenshots/edit-favorites.jpg" width="220">
  <img src="docs/screenshots/start-page-settings.jpg" width="220">
</p>

### 📰 A news feed that feels physical
Top stories sit at the bottom of the Start Page, one pull away.

- **Resistance that reads your swipe.** A slow pull resists; a fast flick gives way.
  Grab the header and it follows your finger exactly.
- **Your language, your provider.** Google News, BBC, Deutsche Welle, Tagesschau, El País,
  Hürriyet and Sabah, filtered by the language you pick, with photos where the provider has them.
- **Topics** (Top, World, Business, Technology, Sports…) and a **For You** topic built from what you
  read in the browser — computed on the device.

<p align="center">
  <img src="docs/screenshots/news-light.jpg" width="220">
  <img src="docs/screenshots/news-settings.jpg" width="220">
  <img src="docs/screenshots/turkish-news.jpg" width="220">
</p>

### 🗂️ Tabs, done properly
- A switcher with a glass filter: **All · Private · Groups**.
- **Groups** (drag one tab onto another), pin, duplicate, move, search, and **Recently Closed**.
- **Hold** a tab for its menu, **swipe** it away to close, **swipe the address bar** to flip tabs.
- Press and hold the Tabs button for a new tab, with a ring that fills as you hold.

<p align="center">
  <img src="docs/screenshots/tabs.jpg" width="220">
  <img src="docs/screenshots/private-tabs.jpg" width="220">
  <img src="docs/screenshots/menu.jpg" width="220">
</p>

### 🔒 Privacy
- **Ad and tracker blocking**: ~3,600 known hosts plus cosmetic hiding of leftover ad slots —
  switchable per site.
- **Per-site settings**: JavaScript, desktop mode, ad blocking, camera / microphone / location,
  and *clear this site's cookies when I close the app*.
- **Private tabs** are hidden from screenshots and the recent-apps preview, and can ask for your
  fingerprint or screen lock.
- HTTPS-only mode, Do Not Track, Global Privacy Control, Safe Browsing and a Safety Check.

### 🌍 Languages
English, **Türkçe**, **Deutsch** and **Español** across the whole app — also available from Android's own
*per-app language* setting. The news follows the language you choose.

<p align="center">
  <img src="docs/screenshots/turkish-home.jpg" width="220">
  <img src="docs/screenshots/settings.jpg" width="220">
</p>

### 🧭 Gestures you can actually find
A built-in **Gesture Guide** (Settings → Help & Feedback) shows every swipe, hold and drag as a looping
animation, and **Report a Problem** opens a GitHub issue pre-filled with your app and Android version.

<p align="center">
  <img src="docs/screenshots/gesture-guide.jpg" width="220">
  <img src="docs/screenshots/gesture-guide-2.jpg" width="220">
  <img src="docs/screenshots/help.jpg" width="220">
</p>

### 📱 Made for Android
- **App shortcuts** (New tab, New private tab, Search) and a **home-screen search widget**.
- **Predictive back** on Settings, Library, Downloads and the tab switcher.
- **Picture-in-picture** for fullscreen video, and media that **keeps playing** with a Pause button
  after you leave the app.
- **Downloads** with live progress, share, delete and retry. **Listen to a page** read aloud.
- **Themed icon** support (Android 13+).

### ☁️ Sync, import and updates
- **Drive sync** between your own devices (bookmarks, history, sent pages, open tabs) through a
  private Google Drive app folder — see [Drive sync setup](#-drive-sync-setup).
- **Import** a Chrome bookmarks file or a whole Google Takeout archive; **export** your bookmarks
  and history.
- **Updates** straight from GitHub: Settings → About → *Check for Updates*.

---

## 📥 Install

Download the latest APK from [**Releases**](https://github.com/enes-github/LiquidSurf/releases/latest)
and open it on your phone (allow installing from your browser or file manager when asked).
Android 12 or newer. After that, LiquidSurf can update itself from *Settings → About*.

## 🛠️ Build

- Android Studio (Ladybug or newer), JDK 17
- minSdk 31 (Android 12; needed for the RenderEffect glass blur)

```sh
./gradlew :app:assembleDebug      # debug build
./gradlew :app:assembleRelease    # smaller, minified build
```

Releases are built and signed by GitHub Actions: push a tag such as `v1.0.7` and the workflow in
`.github/workflows/release.yml` attaches `LiquidSurf-1.0.7.apk` to a release. A local release build uses
`keystore.properties` (not in the repo) if it exists, otherwise the debug key.

## ☁️ Drive sync setup

Drive sync uses a private app-data folder, so it needs a Google Cloud OAuth client. Only the person
publishing the app does this once:

1. In the [Google Cloud console](https://console.cloud.google.com/) create a project and enable the
   **Google Drive API**.
2. Configure the **OAuth consent screen** (add the scope `…/auth/drive.appdata`) and add your account as a
   **test user**.
3. Create an **OAuth client ID → Android** with package `io.github.enesgithub.liquidsurf` and the SHA-1 of the key
   the APK is signed with. Official releases are signed with the LiquidSurf release key:
   `66:02:8F:C9:63:EC:3C:F9:3D:34:31:C9:E8:B9:C6:3E:30:F0:CE:CA` (Settings → Sync shows the SHA-1 of the build you are running).

If sign-in fails, the Sync row in Settings tells you which of these is missing.

## 🗂️ Project layout

| Path | What's inside |
| --- | --- |
| `app/.../ui/` | Compose screens: browser, tab switcher, Start Page, news feed, settings, gesture guide |
| `app/.../ui/glass/` | The Liquid Glass material (blur + lens shader) |
| `app/.../web/` | Tab model, WebView engine hooks, ad blocker, site permissions, media service |
| `app/.../data/` | Settings, library, favorites, news, sync, import / export, updates |
| `app/src/main/assets/` | The bundled ad / tracker host list |

## 🤝 Feedback

Found a bug or have an idea? Open an [issue](https://github.com/enes-github/LiquidSurf/issues) — or use
*Settings → Help & Feedback* in the app, which pre-fills one for you.

## 📄 License

LiquidSurf is free software under the [GNU General Public License v3.0](LICENSE).
You can use, change and share it; versions you share must stay open source under the same license.
The bundled ad-host list is [Peter Lowe's list](https://pgl.yoyo.org/adservers/).
