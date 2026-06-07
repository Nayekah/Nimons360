# if3210-ms1-tubes-2026

> Milestone 1+2 IF3210 - Mobile Application Development

<p align="center">
    <img src="app/src/main/res/drawable/app_logo.png" width="220" alt="Nimons360-NGS Logo">
</p>

## About <a name="about"></a>

<p align="justify">
Nimons360-NGS is an Android mobile app for managing families and live location presence in one experience. The app covers authentication, profile management, family discovery and membership, plus an interactive map with real-time member updates via WebSocket and bookmarked places.
</p>

<br/>

<div align="center">
  <h3>Tech Stacks and Libraries</h3>

  <p>
    <img src="https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin"/>
    <img src="https://img.shields.io/badge/Android-API%2030%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android"/>
    <img src="https://img.shields.io/badge/Jetpack%20Compose-UI-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose"/>
    <img src="https://img.shields.io/badge/Retrofit-2.11.0-3E4348?style=for-the-badge" alt="Retrofit"/>
    <img src="https://img.shields.io/badge/OkHttp-4.12.0-3E4348?style=for-the-badge" alt="OkHttp"/>
    <img src="https://img.shields.io/badge/Room-2.6.1-1B5E20?style=for-the-badge" alt="Room"/>
    <img src="https://img.shields.io/badge/Firebase%20Messaging-BOM%2034.0.0-FFCA28?style=for-the-badge&logo=firebase&logoColor=black" alt="Firebase Messaging"/>
    <img src="https://img.shields.io/badge/osmdroid-6.1.18-2E7D32?style=for-the-badge" alt="osmdroid"/>
    <img src="https://img.shields.io/badge/SQLCipher-4.5.4-455A64?style=for-the-badge" alt="SQLCipher"/>
    <img src="https://img.shields.io/badge/ZXing-3.5.3-1565C0?style=for-the-badge" alt="ZXing"/>
    <img src="https://img.shields.io/badge/WebSocket-Real--time-1565C0?style=for-the-badge" alt="WebSocket"/>
  </p>
</div>

<p align="center">
    <br />
    <a href="./openapi.yml">OpenAPI Spec</a>
    |
    <a href="./OWASP.md">OWASP Notes</a>
    |
    <a href="https://github.com/Labpro-22/ms1-k02-ngs">Repository</a>
    |
    <a href="https://github.com/Labpro-22/ms1-k02-ngs/releases">Releases</a>
</p>

<br/>

## Documentation
- [OWASP Security Documentation](./OWASP.md)
- [Accessibility Documentation](./ACCESSIBILITY.md)

## Page Showcase

### Authentication and Home

| Sign In | Invalid Sign In |
| --- | --- |
| ![Sign In](docs/foto_aplikasi/sign-in.jpeg) | ![Invalid Sign In](docs/foto_aplikasi/sign-in-wrong-password.jpeg) |

| Home Page | Sign Out |
| --- | --- |
| ![Home Page](docs/foto_aplikasi/home-page.jpeg) | ![Sign Out](docs/foto_aplikasi/sign-out.jpeg) |

### Profile

| Profile Page | Edit Profile |
| --- | --- |
| ![Profile Page](docs/foto_aplikasi/profile-page.jpeg) | ![Edit Profile](docs/foto_aplikasi/edit-profile.jpeg) |

| Analytics Page | Custom Pin Page |
| --- | --- |
| ![Analytics Page](docs/foto_aplikasi/analytics.jpeg) | ![Custom Pin Page](docs/foto_aplikasi/custom-pin.jpeg) |


### Family Management

| Families List | Search Families |
| --- | --- |
| ![Families List](docs/foto_aplikasi/families-list.jpeg) | ![Search Families](docs/foto_aplikasi/families-list-search.jpeg) |

| Pinned Families | Filtered My Families |
| --- | --- |
| ![Pinned Families](docs/foto_aplikasi/families-list-pinned.jpeg) | ![Filtered My Families](docs/foto_aplikasi/my-families-filtered.jpeg) |

| Create Family | Create Family Confirmation |
| --- | --- |
| ![Create Family](docs/foto_aplikasi/create-family-page.jpeg) | ![Create Family Confirmation](docs/foto_aplikasi/create-family-page-confirmation.jpeg) |

| Family Detail | Family Detail (Not a Member) |
| --- | --- |
| ![Family Detail](docs/foto_aplikasi/family-detail-page.jpeg) | ![Family Detail Not a Member](docs/foto_aplikasi/family-detail-page-not-a-family.jpeg) |

| QR Join Family | Send Broadcast |
| --- | --- |
| ![QR Join Family](docs/foto_aplikasi/family-qr-invite.jpeg) | ![Send Broadcast](docs/foto_aplikasi/send-message.jpeg) |

| Join Family | Leave Family |
| --- | --- |
| ![Join Family](docs/foto_aplikasi/join-family.jpeg) | ![Leave Family](docs/foto_aplikasi/leave-family.jpeg) |

### Map and Favorite Locations


| Initial Location Permission Request |Map user detail |
| --- | --- |
| ![Initial Location Permission Request](docs/foto_aplikasi/initial-location-permission-request-profile-page.jpeg) |  ![user detail](docs/foto_aplikasi/map-user-detail.jpeg) |

| Create mark | mark detail |
| --- | --- |
| ![Create Mark](docs/foto_aplikasi/map-mark-location.jpeg) |  ![mark detail](docs/foto_aplikasi/map-mark-detail.jpeg) |


| Map Page |
| --- |
| ![Map Page](docs/foto_aplikasi/map-page.jpeg) |

<br/>

## How to Run

### Requirements
- Git (2.39+) to clone the repository
- Android Studio (latest stable recommended) with Android SDK Platform 35 installed
- Java Development Kit (JDK) 11
- Android device/emulator with minimum Android API 30
- Internet connection and location service enabled (for map and live presence features)

### Dependencies
- **Build tools**: Android Gradle Plugin `8.13.2`, Gradle Wrapper `8.13`
- **Language/runtime**: Kotlin `2.0.21`, Kotlin Coroutines Android `1.9.0`
- **AndroidX core/lifecycle**: Core KTX `1.16.0`, Lifecycle Runtime/ViewModel/Service `2.9.4`, Activity Compose `1.10.1`
- **UI**: Jetpack Compose BOM `2024.09.00`, Compose UI/Graphics/ViewBinding/Tooling Preview, Compose Material, Material 3, Material 3 Adaptive Navigation Suite, AppCompat `1.6.1`, Material Components `1.11.0`, Fragment KTX `1.6.2`, SwipeRefreshLayout `1.1.0`
- **Navigation**: Navigation Compose `2.8.9`
- **Networking**: Retrofit `2.11.0`, Gson Converter, OkHttp `4.12.0`, OkHttp Logging Interceptor
- **Local storage**: Room `2.6.1`, DataStore Preferences `1.1.1`, SQLCipher `4.5.4`, AndroidX SQLite KTX `2.4.0`
- **Map & location**: osmdroid `6.1.18`, Google Play Services Location `21.0.1`
- **Security**: AndroidX Security Crypto `1.0.0`
- **Messaging**: Firebase Cloud Messaging with Firebase BOM `34.0.0` and Google Services plugin `4.4.4`
- **QR/barcode**: ZXing Core `3.5.3`
- **Testing**: JUnit `4.13.2`, AndroidX JUnit `1.3.0`, Espresso Core `3.7.0`, Compose UI Test JUnit4/Manifest

<br/>

### Installation
1. Clone this repository.
   ```bash
   git clone https://github.com/Labpro-22/ms1-k02-ngs.git
   ```

2. Navigate to the project directory.
   ```bash
   cd ms1-k02-ngs
   ```

3. Open the project in Android Studio, then wait for Gradle Sync to finish.

4. Make sure Android SDK Platform 35 is installed from Android Studio SDK Manager.

5. For Firebase Cloud Messaging, place the provided `google-services.json` inside `app/`.

6. Run the app on emulator/device.
   - Via Android Studio: click `Run app`
   - Via CLI (Windows):
     ```powershell
     .\gradlew.bat installDebug
     ```
   - Via CLI (macOS/Linux):
     ```bash
     ./gradlew installDebug
     ```

7. Build debug APK:
   ```powershell
   .\gradlew.bat assembleDebug
   ```

8. Install APK to connected Android device/emulator:
   - Manual install via `adb`:
     ```powershell
     adb install -r app\build\outputs\apk\debug\app-debug.apk
     ```

## Contributor

<div align="center">

| NIM | Name | Feature | Preparation Hours | Implementation Hours |
|:---:|:-----|:--------|:-----------------:|:--------------------:|
| 13523069 | M. Fariz Rifqi Rizqulloh | Families, Home, MVVM structuring, OpenAPI, auth/session improvements | 504 | 168 |
| 13523085 | Muhammad Jibril Ibrahim | Maps foundation, accessibility testing | 504 | 168 |
| 13523090 | Nayaka Ghana Subrata | Real-time map & WebSocket, favorite locations, map UX enhancements | 504 | 168 |
| 13523098 | Muhammad Adha Ridwan | Auth, profile, network monitoring, secure session management | 504 | 168 |

</div>

## Security Notes

OWASP analysis and implemented mitigations are documented in [OWASP.md](./OWASP.md). The current implementation covers:
- Client-side input validation for login, profile update, family creation, join code, and notification payloads
- Encrypted local storage for auth/session data
- HTTPS and WSS transport with cleartext traffic disabled
- Generic user-facing error messages with technical logging kept in Logcat
