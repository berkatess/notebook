# Notebook

A lightweight, offline-first note-taking Android app published on the Google Play Store.

[<img src="https://play.google.com/intl/en_us/badges/static/images/badges/en_badge_web_generic.png" alt="Get it on Google Play" height="60"/>](https://play.google.com/store/apps/details?id=com.ba.notebook)

---

## Overview

Notebook is a modern Android note-taking app built with Kotlin and Jetpack Compose.

It supports local guest usage, Google sign-in, Firestore cloud backup, automatic background sync, and account deletion with cloud-data removal.

The app follows an offline-first approach: notes are always written to the local Room database first, then synced with Firestore when cloud sync is available.

---

## Features

- Create, edit, delete, search, and categorize notes
- Colour-coded note categories
- Full-text search across note titles and content
- Offline-first local storage with Room
- Optional Google sign-in with Firestore cloud backup
- Automatic background sync with WorkManager
- Guest mode for local-only usage
- Light and dark theme support
- Account deletion with permanent Firestore data removal

---

## Screenshots

<table>
  <tr>
    <td align="center"><strong>Notes List</strong></td>
    <td align="center"><strong>Note Detail</strong></td>
    <td align="center"><strong>Settings</strong></td>
    <td align="center"><strong>Note Category</strong></td>
  </tr>
  <tr>
    <td align="center">
      <img src="assets/note-list.jpg" alt="Notes List" width="220">
    </td>
    <td align="center">
      <img src="assets/note-detail.jpg" alt="Note Detail" width="220">
    </td>
    <td align="center">
      <img src="assets/settings.jpg" alt="Settings" width="220">
    </td>
    <td align="center">
      <img src="assets/note-category.jpg" alt="Note Category" width="220">
    </td>
  </tr>
</table>

---

## Tech Stack

| Layer | Technology |
|---|---|
| Language | Kotlin |
| UI | Jetpack Compose, Material 3 |
| Architecture | MVVM, Clean Architecture |
| Dependency Injection | Hilt |
| Local Storage | Room |
| Remote Storage | Firebase Firestore |
| Authentication | Firebase Auth, Google Sign-In, Credential Manager |
| Background Sync | WorkManager, Hilt Work |
| Navigation | Jetpack Navigation Compose |
| State & Concurrency | Kotlin Coroutines, Flow |
| Build | Gradle Kotlin DSL, Version Catalog |

---

## Architecture

The project is structured with a modular Clean Architecture approach:

- `app` contains the Compose UI, ViewModels, navigation, and dependency injection bindings.
- `domain` contains use cases, repository interfaces, and domain models.
- `data` contains repository implementations, Room, Firestore, and DataStore integrations.
- `core` contains shared utilities such as result handling, error models, logging, dispatchers, and sync schedulers.

---

## Project Structure

```text
notebook-app/
├── app/      # Compose UI, ViewModels, Navigation, DI
├── domain/   # Use cases, repository interfaces, domain models
├── data/     # Repository implementations, Room, Firestore, DataStore
└── core/     # Shared utilities, error handling, logging, dispatchers, sync
```

---

## Run Locally

This project requires a Firebase configuration file to run with authentication and cloud sync enabled.

1. Clone the repository:

   ```bash
   git clone https://github.com/berkatess/notebook.git
   cd notebook
   ```

2. Add your Firebase configuration file:

   ```text
   app/google-services.json
   ```

3. Register your SHA-1 fingerprint in Firebase for Google Sign-In:

   ```bash
   ./gradlew signingReport
   ```

4. Build the debug version:

   ```bash
   ./gradlew :app:assembleDebug
   ```

---

## Privacy

Notebook supports guest mode for local-only usage and provides account deletion with permanent Firestore data removal.
