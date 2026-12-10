<p align="center">
  <img src="docs/banner.png" alt="GestuBernS: multi-touch gestures for your whole phone" width="100%">
</p>

<p align="center">
  <a href="../../releases/latest"><img alt="Latest beta" src="https://img.shields.io/github/v/release/bersoage/GestuBernS?label=latest%20beta&color=FFA70A&style=for-the-badge"></a>
  <a href="../../releases"><img alt="Downloads" src="https://img.shields.io/github/downloads/bersoage/GestuBernS/total?label=downloads&color=FFC107&style=for-the-badge"></a>
  <a href="../../actions/workflows/build.yml"><img alt="Build" src="https://img.shields.io/github/actions/workflow/status/bersoage/GestuBernS/build.yml?branch=main&label=build&style=for-the-badge"></a>
  <img alt="Android 10 to 17" src="https://img.shields.io/badge/Android-10%20to%2017-3DDC84?style=for-the-badge&logo=android&logoColor=white">
</p>

<p align="center">
  <a href="../../releases/latest/download/GestuBernS.apk"><b>⬇️ Download GestuBernS.apk</b></a>
</p>

<p align="center"><b>English</b> · <a href="README.es.md">Español</a></p>

---

**GestuBernS** controls your whole phone with multi-finger gestures: swipe with 3 fingers to go back,
pinch with 4 to go home, tap with 4 to turn on the flashlight, or swipe from an edge to open WhatsApp.
It works **in every app**.

It was born to replace **GMD Gesture Control**, which was abandoned in 2018 and breaks a little more with every
new Android (32-bit binaries, old permissions, `targetSdk 25`). GestuBernS is built from scratch, with modern
64-bit code, and designed for **HyperOS** and Android 16/17.

## 📸 How it looks

<p align="center">
  <img src="docs/capturas/gestos.png" width="19%" alt="Your gestures">
  <img src="docs/capturas/editor.png" width="19%" alt="Gesture editor">
  <img src="docs/capturas/launchpad.png" width="19%" alt="Floating launchpad with the Q'app strip">
  <img src="docs/capturas/estado.png" width="19%" alt="Status">
  <img src="docs/capturas/ajustes.png" width="19%" alt="Settings">
</p>
<p align="center"><sub>Your gestures · Editor with live preview · Launchpad with the Q'app strip · Status · Settings</sub></p>
## 🌍 In 13 languages
English, Español, Português (Brasil), 简体中文, 日本語, 한국어, Deutsch, Français, Italiano, Русский, Türkçe, Bahasa Indonesia and हिन्दी. It follows your phone's language, or pick one in **Settings › Language** — look for the translate icon (two speech bubbles, 文 and A), so you can find it even if the menus are in a language you can't read. Spotted a bad translation? Tap **Translation mistake?** in Settings, or [open an issue](https://github.com/bersoage/GestuBernS/issues).

## ✨ What it does

| | |
|---|---|
| 🖐️ **1 to 5 finger gestures** | Swipe in 8 directions, pinch, spread, rotate, tap, double and triple tap, and long press. |
| 📍 **Areas and edges** | Make a gesture count only when it starts at an edge or in one half of the screen. |
| ⚡ **Instant or on release** | Run the action as soon as the gesture is recognized, without waiting for your fingers to lift. |
| 📱 **Per-app actions** | The same gesture does something else (or nothing) depending on the open app. |
| 🏠 **Where it works** | Home screen, apps, notification shade and lock screen; with or without the keyboard. |
| 🎯 **33 actions** | Back, home, recents, notifications, screenshot, lock, open apps, shortcuts, launchpad, previous app, close app, media, flashlight, Wi-Fi, Bluetooth, mobile data, rotation, Do Not Disturb, web pages, searches, keys, shell commands and Tasker. |
| 🚀 **Floating launchpad** | A window with your recent apps, folders, shortcuts and actions, with the columns, rows, sizes, position and colors you like. |
| 🎨 **Themes** | Smoked glass (the default), light, midnight blue, charcoal, OLED black or follow system; 8 accent colors, your own, or Material You. |
| 🪟 **Split screen** | One gesture splits the screen between two apps, with a fallback through the system keyboard shortcut when the phone won't allow it. |
| 💾 **Backup** | Automatic copy in `Downloads/GestuBernS`, export/import and backup to your Google account: it survives a factory reset. |
| 🔄 **Updates itself** | Checks GitHub for new betas and, with root or Shizuku, installs them without asking. |
| 🛡️ **Stays alive** | Restarts itself if HyperOS kills it, and when the phone reboots. |

## ❄️ Better with Q'app

GestuBernS and **[Q'app (QuarentenApp)](https://github.com/bersoage/QarentenApp)** are separate apps by the same author
that, together, change how you use your phone:

- **Q'app** freezes the apps you barely use: they don't drain battery or memory, don't listen to the microphone,
  don't read the screen and don't flood you with ads, offers or pings.
- **GestuBernS** opens them right when you need them, with a gesture or from the **launchpad**,
  which works like a launcher at hand on any screen.

How they work together:

- **Groups by gesture:** choose *Action → Q'app group* and one gesture unfreezes and opens a whole group (Banking, Games, Work…).
- **Q'app strip in the launchpad:** at the very bottom, with your group icons (the same pastel icons as Q'app). One tap and the group opens.
- **Sync:** import your groups from the Launchpad tab or from a Q'app backup. With root they update themselves every time you open the launchpad, and they're always in alphabetical order.

Have 100 apps installed, with none of them bothering you in the background. Both are free and ad-free.

<p align="center"><a href="https://github.com/bersoage/QarentenApp/releases/latest"><b>⬇️ Get Q'app</b></a></p>

## 🔐 Root, Shizuku or accessibility

GestuBernS reads raw screen touches (`/dev/input`) with the system's own `cat`, no weird binaries.
That needs **root** or **Shizuku**. You choose how the service runs in *Settings → Engine → Service mode*:

| What you have | Multi-finger gestures anywhere | 1-finger gestures from the edges | How it runs |
|---|:---:|:---:|---|
| **Root** (Magisk, KernelSU, APatch) | ✅ | ✅ | Without accessibility, like GMD (persistent notification), or with accessibility |
| **Shizuku** | ✅ | ✅ | Same as root. You have to start Shizuku again after every reboot |
| **Accessibility only** | ❌ | ✅ | Invisible strips along the edges |

> Without root or Shizuku there's no way to read multi-finger gestures across the whole screen without blocking touches to apps.
> That's an Android limit, not the app's.

## 🚀 Install

1. Download **[GestuBernS.apk](../../releases/latest/download/GestuBernS.apk)** on your phone and install it.
2. Open it and grant **root** (or **Shizuku**) when asked.
3. In **Status**, tap **Start** (without accessibility) or **Use accessibility**.
4. In **Gestures**, tap **NEW** and choose the action, the movement and the fingers.
5. Try the gesture and check **"Last gesture"** in the Status tab.

From then on, updates arrive by themselves.

### 📲 On Xiaomi / HyperOS

**Status** has direct buttons for each of these settings:

- **Autostart:** on.
- **Battery:** *No restrictions*.
- **Other permissions:** *Display pop-up windows while running in the background*, to open apps with gestures.
- If you use **3 fingers ↓**, turn off the 3-finger screenshot in *Settings → Additional settings → Gesture shortcuts*.
- If Android won't let you turn on accessibility: *App info → ⋮ → Allow restricted settings*.

## 🗺️ Roadmap

- [x] Root/Shizuku engine, multi-touch gestures, actions, backup, updater and themes
- [x] GMD-style gesture editor: areas and edges, per-app actions, instant or on release
- [x] No-accessibility mode (like GMD) and edge strips without root
- [x] Floating **launchpad**: folders, recents, sections, shortcuts, sizes, positions, colors and transparency
- [x] Drawn icons for every gesture and action, triple tap
- [x] 13 languages, with a picker in Settings
- [ ] Animated previous/next app
- [ ] **Drawn** gestures (letters and shapes)
- [ ] **Touch passthrough**: the app underneath doesn't receive the gesture (root)
- [ ] Import GMD settings

## 🛠️ For developers

- Kotlin + Jetpack Compose, `minSdk 29`, `targetSdk 35`.
- `app/src/main/java/app/gestuberns/engine/`: the engine (`input_event` reading, multi-touch protocol A/B and
  gesture recognizer), in plain Kotlin with tests (`app/src/test`).
- `service/`: the shared brain (`Brain`), the foreground service (`EngineService`) and the accessibility service (`GestuService`).
- Every push to `main` runs the tests, builds and publishes the beta in **Releases** (`.github/workflows/build.yml`).
  If something fails, the error log is published.

```bash
gradle :app:testReleaseUnitTest :app:assembleRelease
```

## 💛 Help GestuBernS keep growing

GestuBernS is free and ad-free. Your support helps us maintain the project, make improvements and build new features.

<p>
  <a href="https://paypal.me/bersoage"><img src="docs/apoyo/paypal.svg" height="44" alt="PayPal"></a>&nbsp;
  <a href="https://cafecito.app/bersoage"><img src="docs/apoyo/cafecito.svg" height="44" alt="Cafecito"></a>
</p>

**PayPal:** from any country, with a card or PayPal account · **Cafecito:** from Argentina, with Mercado Pago

<p align="center">
  <img src="docs/icon.png" width="96" alt="GestuBernS icon"><br>
  <sub>Made so we never have to depend on a 2018 ghost again.</sub>
</p>
