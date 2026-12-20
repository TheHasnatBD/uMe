<div align="center">
  <img src="files/ume-logo-rounded.svg" alt="uMe Logo" width="96" height="96" />
  <h1>uMe</h1>
  <p><strong>Connect, share moments, and chat with the people who matter most.</strong></p>
  <p>
    <strong>uMe</strong> is a modern cross-platform social network and messaging app built with Kotlin Multiplatform, Compose Multiplatform, and Supabase.
  </p>
  <p>
    <img src="https://img.shields.io/badge/uMe-v1.0.0-8C52FF?style=flat-square" alt="uMe v1.0.0" />
    <img src="https://img.shields.io/badge/Kotlin-Multiplatform-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin Multiplatform" />
    <img src="https://img.shields.io/badge/UI-Compose%20Multiplatform-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white" alt="Compose Multiplatform" />
    <img src="https://img.shields.io/badge/Backend-Supabase-3ECF8E?style=flat-square&logo=supabase&logoColor=white" alt="Supabase" />
    <img src="https://img.shields.io/badge/DI-Koin%204.2.2-F39C12?style=flat-square" alt="Koin" />
  </p>
  <p>
    <a href="#downloads">Downloads</a> •
    <a href="#features">Features</a> •
    <a href="#supported-platforms">Platforms</a> •
    <a href="#getting-started">Getting Started</a> •
    <a href="#running--testing">Run & Test</a>
  </p>
</div>

---

## Downloads

<!-- UME-DOWNLOADS-START -->
| Platform | Download | Details |
| --- | --- | --- |
| **Web (Live)** | [Open uMe Web](https://ume.abdullahalhasnat.workers.dev/) | Runs in modern Chrome, Firefox, Safari 18.2+ |
| **Android (`.apk`)** | [Download `uMe-demo-debug.apk`](https://github.com/TheHasnatBD/uMe/releases/download/latest/uMe-demo-debug.apk) (25.6 MB) | Installable demo APK |
| **Linux (`.deb`)** | [Download `uMe-linux-amd64.deb`](https://github.com/TheHasnatBD/uMe/releases/download/latest/uMe-linux-amd64.deb) (152.0 MB) | Ubuntu / Debian native installer (`amd64`) |
| **Windows (`.msi`)** | [Download `uMe-windows-x64.msi`](https://github.com/TheHasnatBD/uMe/releases/download/latest/uMe-windows-x64.msi) (172.3 MB) | Windows native installer (`x64`) |

<sub>Latest release: [latest](https://github.com/TheHasnatBD/uMe/releases/tag/latest) • Updated automatically by GitHub Actions on 2026-12-20 12:14 UTC</sub>
<!-- UME-DOWNLOADS-END -->

---

## Features

- **Home Feed**
  - Create, edit, and delete posts with confirmation modals and overflow action menus
  - Photo attachments rendered at their dynamic aspect ratio with a fullscreen viewer
  - Likes, comments sheet, selectable text, and real author names & avatars
- **Direct Messaging**
  - Private conversations with fast auto-refresh polling (`1.2s` active chat / `2.5s` inbox list)
  - Send text and compressed photos with in-app crop and rotate editing
  - Message timestamps, optional **Enter to send**, unread badges, and live online / last-active presence
- **Friends & Discovery**
  - Search uMe members across **Discover**, **Requests**, **Friends**, and **Sent** tabs
  - Accept, decline, cancel requests, and unfriend with confirmation dialogs
  - Self-request prevention and badge counts strictly tracking incoming friend requests
- **Profiles**
  - Dedicated **Edit Profile** screen with avatar upload and bio editing
  - Public profile detail views with live presence, post history, and context-aware friend/message actions
- **Notifications**
  - Notification center with unread indicators, actor profile navigation, and delete confirmation
- **Cross-Platform Media Pipeline**
  - Native image picker across Android, Desktop, iOS, and Web
  - Built-in **uMe Photo Editor** with rotation, aspect-ratio crop presets (`Original`, `1:1`, `4:3`, `16:9`, `3:4`), and drag-to-pan
  - Automatic resizing and progressive JPEG compression before upload to manage storage efficiently
  - In-memory image cache with one-tap clearing from Settings
- **Settings, Auth & UX**
  - Email/password authentication (sign up, login, password reset, email verification flow) with OAuth hooks
  - System / Light / Dark theme switching, privacy toggles, and photo upload quality preferences
  - Adaptive Material 3 navigation (bottom bar on compact screens, rail/sidebar on wider screens)
  - Clean browser History API routes on Web (`/home`, `/messages`, `/friends`, `/profile`, `/user/<id>`, etc.)
  - Smooth scrolling, native browser right-click context menu, and keyboard shortcuts

---

## Supported Platforms

| Platform | Module | Notes |
| --- | --- | --- |
| **Android** | [`androidApp`](./androidApp) | Adaptive launcher & monochrome themed icons |
| **Desktop (JVM)** | [`desktopApp`](./desktopApp) | Native file dialog image picker & Skiko codec |
| **iOS** | [`iosApp`](./iosApp) | `iosArm64` & `iosSimulatorArm64` (macOS + Xcode required) |
| **Web (Wasm)** | [`webApp`](./webApp) | Compiled to Kotlin/Wasm with clean URL routing |

---

## Tech Stack

- **Language & Build:** Kotlin Multiplatform with the [Kotlin Toolchain](https://kotlin-toolchain.org/dev/) (`./kotlin` wrapper)
- **UI Framework:** Compose Multiplatform, Material 3, Material Icons Extended
- **Architecture:** Clean feature-based modular structure (`core` + `features`), MVVM with `StateFlow`
- **Dependency Injection:** Koin (`4.2.2` — `koin-core`, `koin-compose`, `koin-compose-viewmodel`)
- **Backend:** Supabase Kotlin (`3.9.0` — `auth-kt`, `postgrest-kt`, `storage-kt`)
- **Networking & Serialization:** Ktor (`3.6.0`), `kotlinx-serialization-json` (`1.11.0`)
- **Async & Time:** `kotlinx-coroutines` (`1.11.0`), `kotlinx-datetime` (`0.8.0`)
- **Lifecycle:** AndroidX Lifecycle ViewModel & Runtime Compose (`2.11.1`)

---

## Project Structure

```text
uMe/
├── androidApp/                 # Android entry point & adaptive launcher icons
├── desktopApp/                 # Desktop (JVM) entry point
├── iosApp/                     # iOS entry point & Xcode project
├── webApp/                     # Kotlin/Wasm web app, index.html, favicon & styles
├── shared/
│   ├── src/com/lamidaz/ume/
│   │   ├── app/                # Root uMe app shell (UMeApp) & navigation wiring
│   │   ├── core/               # DI, config, theme, media, navigation, storage, shared UI
│   │   └── features/           # auth, feed, friends, messages, notifications, profile, settings
│   ├── src@android/            # Android actual implementations (picker, codec, router, storage)
│   ├── src@ios/                # iOS actual implementations
│   ├── src@jvm/                # Desktop actual implementations
│   ├── src@wasmJs/             # Web actual implementations
│   └── composeResources/       # uMe brand vector drawables & shared Compose resources
├── supabase/
│   └── migrations/             # Ordered PostgreSQL schema, RLS & storage migrations (00001–00005)
├── files/                      # Official uMe SVG logo assets
├── libs.versions.toml          # Centralized dependency version catalog
└── project.yaml                # Module declarations
```

---

## Getting Started

### 1. Prerequisites

- **No manual toolchain setup required:** The `./kotlin` (macOS/Linux) and `kotlin.bat` (Windows) wrappers automatically bootstrap the pinned Kotlin Toolchain on first run.
- A [Supabase](https://supabase.com/) project (free tier works out of the box).
- **macOS with Xcode** (only required to build/run `iosApp`).

### 2. Configure Supabase Credentials

Copy the template file to the git-ignored credentials file and fill in your Supabase project values:

```bash
cp shared/src/com/lamidaz/ume/core/config/SupabaseCredentials.kt.example \
   shared/src/com/lamidaz/ume/core/config/SupabaseCredentials.kt
```

Update `SUPABASE_URL` and `SUPABASE_ANON_KEY` in `SupabaseCredentials.kt`:

```kotlin
object SupabaseCredentials {
    const val SUPABASE_URL = "https://your-project.supabase.co"
    const val SUPABASE_ANON_KEY = "your-anon-key-here"
}
```

> **Security:** `SupabaseCredentials.kt` is already excluded in `.gitignore` so your credentials are never committed to GitHub.

### 3. Apply Database & Storage Migrations

Run the SQL migrations in [`supabase/migrations/`](./supabase/migrations) **in order** using the Supabase Dashboard SQL Editor or Supabase CLI:

1. `00001_initial_auth_and_profiles.sql` — Auth hooks & user profiles
2. `00002_social_networking.sql` — Friendships, posts, likes, and comments
3. `00003_realtime_messaging.sql` — Conversations, participants, messages, and reactions
4. `00004_notifications_and_preferences.sql` — Notifications & user preferences
5. `00005_media_storage_and_integrity.sql` — `ume-media` bucket (5 MB cap + RLS), self-friendship guard, delete/update policies, auto-notification triggers, and indexes

> **Auth Email Tip:** Supabase's default built-in SMTP is rate-limited for testing (~2 emails/hour). For local development, you can disable **Confirm email** under **Authentication → Providers → Email**. For production, configure a free custom SMTP provider (such as Resend or Brevo) under **SMTP Settings**.

---

## Running & Testing

Run any uMe target from your IDE run configurations or via the command line:

```bash
# Run individual uMe apps
./kotlin run -m androidApp
./kotlin run -m desktopApp
./kotlin run -m iosApp
./kotlin run -m webApp

# Build all modules
./kotlin build

# Run tests
./kotlin test
./kotlin test -m shared
```

### Web Deployment Note

uMe's web app uses clean **History API** URLs (`/home`, `/messages`, `/friends`, `/profile/edit`, `/user/<id>`, etc.) rather than hash URLs (`/#/...`). When deploying to a static host, configure a SPA fallback that serves `index.html` for unknown paths so direct page reloads work smoothly.

---

## uMe Brand Identity

| Asset | Value / Location |
| --- | --- |
| **App Name** | `uMe` |
| **Primary Brand Color** | `#8C52FF` |
| **SVG Logo Variants** | [`files/`](./files) (`logo.svg`, `ume-logo-white.svg`, `ume-logo-brand.svg`, `ume-logo-rounded.svg`) |
| **Compose Drawables** | [`shared/composeResources/drawable/`](./shared/composeResources/drawable) |

---

## Learn More

- [Kotlin Multiplatform](https://www.jetbrains.com/help/kotlin-multiplatform-dev/get-started.html)
- [Compose Multiplatform](https://kotlinlang.org/compose-multiplatform/)
- [Kotlin/Wasm](https://kotl.in/wasm/)
- [Kotlin Toolchain](https://kotlin-toolchain.org/dev/)
- [Supabase Kotlin](https://supabase.com/docs/reference/kotlin/introduction)

---

<div align="center">
  <sub><strong>uMe</strong> — Connect, share moments, and chat with the people who matter most.</sub>
</div>
