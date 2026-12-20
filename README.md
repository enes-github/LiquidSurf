<h1 align="center">LiquidSurf</h1>

<p align="center">
  <a href="https://github.com/enes-github/LiquidSurf/releases/latest"><img src="https://img.shields.io/github/v/release/enes-github/LiquidSurf?label=download&color=1796F6"></a>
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

### 🏠 A calm Start Page, within thumb's reach
A greeting, one row of favorites, your most visited sites and the news at the end of the page.

- **One sliding row of favorites** by default (or two or three). Hold a tile to rearrange it; icons come from each site.
- **Favorite any page** (the star in the ••• menu) to put it on the Start Page, and get site suggestions while you type an address for a new favorite.
- **Start Page backgrounds**: a catalogue of soft, modern washes in categories (Modern, Classic, Deep, Scenes) that grows without app updates and follows your YılanSoft account, so the web player and your other apps wear the same one.
- **Frequently visited, Reading list and Bookmarks**, each switchable, with your own counts, icon shape and colour style.
- **Cards tinted by your background**: the Start Page's cards and buttons take a soft tint from the wallpaper, in light and dark.
- **Continue where another device stopped**, and pages sent to this phone, right on the Start Page.

<p align="center">
  <img src="docs/screenshots/home-light.jpg" width="220">
  <img src="docs/screenshots/edit-favorites.jpg" width="220">
  <img src="docs/screenshots/start-page-settings.jpg" width="220">
</p>

<p align="center">
  <img src="docs/screenshots/start-tint-dark.jpg" width="220">
  <img src="docs/screenshots/start-tint-light.jpg" width="220">
</p>

### 📰 A news feed that feels physical
The feed is the last part of the page, not a separate panel.

- **Resistance that reads your swipe.** A slow pull resists; a fast flick takes you in, with the header settling at the top.
- **Your language, your provider.** Google News, BBC, Deutsche Welle, Tagesschau, El País, Hürriyet and Sabah.
- **Topics** and a **For You** feed built from what you read, computed on the device.

<p align="center">
  <img src="docs/screenshots/news-feed.jpg" width="220">
  <img src="docs/screenshots/turkish-news.jpg" width="220">
</p>

### 🔎 A smarter address bar
- **Before you type:** recently and most visited sites.
- **As you type:** matching sites with their icons, popular websites for any name, and your past searches.
- **Voice search**, and swiping the bar to move between tabs. Grouped tabs stay within their group.

<p align="center">
  <img src="docs/screenshots/address-bar.jpg" width="220">
  <img src="docs/screenshots/menu.jpg" width="220">
  <img src="docs/screenshots/library-history.jpg" width="220">
</p>

- A tidier **••• menu**: New tab, Private, Pin and Share across the top, then grouped actions.
- **History by day**, with visit times, also in search results.

### 🧊 A toolbar that is yours and gets out of the way
- **Customize Toolbar**: a floating or docked bar, the address bar at the top or bottom, an optional tab bar, and the buttons you want (drag them into place; holds and the menu's quick row too).
- Folds to a single line by itself, after the delay you choose; small scrolls leave it alone. With **Expand Only When Tapped** it stays folded until you tap it. Slide it down to hide it completely.
- On video players and web apps it becomes a slim bar that **doesn't cover the page's controls**, and pages always end clear of it.

<p align="center">
  <img src="docs/screenshots/customize-toolbar.jpg" width="220">
  <img src="docs/screenshots/bar-top.jpg" width="220">
  <img src="docs/screenshots/docked.jpg" width="220">
</p>

<p align="center">
  <img src="docs/screenshots/browsing.jpg" width="220">
  <img src="docs/screenshots/toolbar-settings.jpg" width="220">
  <img src="docs/screenshots/appearance.jpg" width="220">
</p>

### 🗂️ Tabs, done properly
- A switcher with a glass filter: **All · Private · Groups**.
- **Select several tabs** to group, bookmark, copy, share, pin or close them.
- **Groups and pins are remembered**, and every tab keeps its last look **and the pages behind it** across restarts, so Back works where you left off.
- Hold a tab for its menu, swipe it away to close, and undo from the pill.
- **A tab bar** by the address bar: drag tabs to reorder, tap a group's name to fold it into one chip ("Name (n)"), drop a tab on it to add it.
- **Tabs from your other devices** in the switcher, and **Send to My Devices** from the menu.

<p align="center">
  <img src="docs/screenshots/tabs.jpg" width="220">
  <img src="docs/screenshots/select-tabs.jpg" width="220">
  <img src="docs/screenshots/private-tabs.jpg" width="220">
</p>

<p align="center">
  <img src="docs/screenshots/tab-bar-group.jpg" width="220">
  <img src="docs/screenshots/tab-bar-folded.jpg" width="220">
  <img src="docs/screenshots/tab-group-open.jpg" width="220">
</p>

<p align="center">
  <img src="docs/screenshots/devices-tabs.jpg" width="220">
  <img src="docs/screenshots/send-page.jpg" width="220">
</p>

### 🧭 Everything about a site, and calmer reading
- **Site panel** (tap the site's icon): blocked ads, text size, Reader, desktop site, translate, find, permissions and **Clear Data** for just that site.
- **Links open in their apps**, if you like: it asks once, and can remember your answer for each app.
- **Hide Items**: tap away boxes you never want to see; cookie banners are blocked by themselves.
- **Reader** with an Aa panel for font, size, colours, width and spacing, and **Listen** that keeps its place when you pause or change the speed.
- **Highlights and notes** on any page, and **extensions**: user scripts and simple Chrome extensions, with an Extension Store.

<p align="center">
  <img src="docs/screenshots/site-panel.jpg" width="220">
  <img src="docs/screenshots/clear-site-data.jpg" width="220">
  <img src="docs/screenshots/hide-items.jpg" width="220">
  <img src="docs/screenshots/open-in-app.jpg" width="220">
</p>

<p align="center">
  <img src="docs/screenshots/reader-aa.jpg" width="220">
  <img src="docs/screenshots/listen.jpg" width="220">
  <img src="docs/screenshots/highlight.jpg" width="220">
</p>

<p align="center">
  <img src="docs/screenshots/extensions.jpg" width="220">
  <img src="docs/screenshots/extension-store.jpg" width="220">
</p>

### ⬇️ Downloads
- Pause, resume and cancel from a notification with an accent-coloured progress bar; tap a finished one to open it.
- Search your downloads, and share, rename or delete them.

### 🔒 Privacy and safety
- **Ad and tracker blocking** with lists that update weekly, switchable per site.
- **Pop-up and redirect protection**, and Back steps over redirect traps.
- **Tracking parameters removed** from links.
- **Per-site settings**: JavaScript, desktop mode, ads, camera / microphone / location, text size and cookie clearing.
- **Private tabs** are hidden from screenshots and can ask for your fingerprint or screen lock.

### 🌍 Languages
English, **Türkçe**, **Deutsch** and **Español**, also from Android's *per-app language* setting.

<p align="center">
  <img src="docs/screenshots/turkish-home.jpg" width="220">
  <img src="docs/screenshots/settings.jpg" width="220">
</p>

### 🧭 Gestures you can actually find
A **Welcome Tour** and a **Gesture Guide** (Settings → Help & Feedback) show every swipe, hold and drag as a looping animation. Swipe back from either edge and the page you are going back to is already there; hold Back or Forward to jump through the history.

<p align="center">
  <img src="docs/screenshots/back-swipe.jpg" width="220">
  <img src="docs/screenshots/back-history.jpg" width="220">
  <img src="docs/screenshots/gesture-settings.jpg" width="220">
</p>

<p align="center">
  <img src="docs/screenshots/gesture-guide.jpg" width="220">
  <img src="docs/screenshots/gesture-guide-2.jpg" width="220">
  <img src="docs/screenshots/help.jpg" width="220">
</p>

The tour sets up the toolbar with you and shows what is new; **What's New** appears once after each update.

<p align="center">
  <img src="docs/screenshots/tour-toolbar.jpg" width="220">
  <img src="docs/screenshots/tour-new-tabs.jpg" width="220">
  <img src="docs/screenshots/tour-new-reading.jpg" width="220">
</p>

<p align="center">
  <img src="docs/screenshots/tour-welcome.jpg" width="220">
  <img src="docs/screenshots/whats-new.jpg" width="220">
</p>

### 📱 Made for Android
- App shortcuts, a home-screen search widget with voice search, and **Share to LiquidSurf**.
- **Predictive back**, picture-in-picture, background media with a Pause button, read-aloud and a themed icon.

### 🔑 A password manager that is yours
- **Saves and fills sign-ins** with the site's own icon, a search box, strong-password suggestions, and a check for weak or reused ones.
- **Imports CSV** from Google Password Manager, Chrome, Firefox, Edge, Bitwarden and 1Password. Showing or exporting a password asks for your fingerprint or screen lock.
- **Syncs between your devices, end-to-end encrypted.** The key is made on your device and never reaches the server. Add a device by scanning a QR code or typing a short code.
- **A recovery code** opens your synced passwords again if you ever lose every device.

<p align="center">
  <img src="docs/screenshots/passwords.jpg" width="220">
  <img src="docs/screenshots/password-sync.jpg" width="220">
  <img src="docs/screenshots/pair-device.jpg" width="220">
  <img src="docs/screenshots/account.jpg" width="220">
</p>

### 💾 Backups that bring everything back
- **Backup & Restore** keeps a copy of your open tabs, pinned tabs and groups, bookmarks, history, highlights, extensions and settings on your account about once a day, or in a file.
- **Sign in on a new phone** and it offers your newest backup. You see what is in it first, and nothing you have is deleted.

<p align="center">
  <img src="docs/screenshots/backup.jpg" width="220">
  <img src="docs/screenshots/restore-offer.jpg" width="220">
  <img src="docs/screenshots/restore-review.jpg" width="220">
  <img src="docs/screenshots/recovery-code.jpg" width="220">
</p>

### ☁️ Sync, import and updates
- **YılanSoft account sync** between your devices: bookmarks, reading list, history, favorites, settings, open tabs, sent pages, and optionally saved passwords, end-to-end encrypted with a key that stays on your devices (no passphrase).
- **Import** a Chrome bookmarks file or a Google Takeout archive; **export** your bookmarks and history.
- **Automatic update check** with in-place installation from GitHub, and a crash report you send only if you choose.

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

Releases are built and signed by GitHub Actions: push a tag such as `v1.0.9` and the workflow in
`.github/workflows/release.yml` attaches `LiquidSurf-1.0.9.apk` to a release. A local release build uses
`keystore.properties` (not in the repo) if it exists, otherwise the debug key.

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
The ad-host lists are [Peter Lowe's](https://pgl.yoyo.org/adservers/) and [Steven Black's](https://github.com/StevenBlack/hosts).
