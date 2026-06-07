# OWASP Notes

Dokumen ini melengkapi requirement OWASP di `specs.md`, khususnya:
- M4: Insufficient Input/Output Validation
- M8: Security Misconfiguration
- M9: Insecure Data Storage

Selain analisis, bagian ini juga menunjukkan implementasi yang benar-benar dipasang di kode.

## Praktik Keamanan Yang Diimplementasikan

### 1. Input validation

Validasi client-side dipasang pada login, edit profile, create family, join code, broadcast notification, dan greeting.

Contoh pada [AppViewModel.kt](app/src/main/java/com/example/nayakaghanasubrata/app/AppViewModel.kt):

```kotlin
private fun isValidCampusEmail(email: String): Boolean {
    val regex = Regex("^[0-9]+@std\\.stei\\.itb\\.ac\\.id$")
    return regex.matches(email)
}
```

```kotlin
if (name.length !in 3..60) {
    setFeedback("Display name must be between 3 and 60 characters.")
    return
}
```

Contoh pada [FamilyViewModel.kt](app/src/main/java/com/example/nayakaghanasubrata/feature/family/presentation/FamilyViewModel.kt):

```kotlin
if (name.length !in 3..40 || !name.matches(Regex("^[A-Za-z0-9 ]+$"))) {
    setFeedback("Family name must be 3-40 characters and use letters, numbers, or spaces only.")
    return
}
```

```kotlin
if (sanitizedMessage.length !in 3..200) {
    setFeedback("Pesan harus berisi 3 sampai 200 karakter.")
    return
}
```

Join code juga dibatasi ke karakter aman dan panjang tepat 6:

```kotlin
val sanitized = value.uppercase().filter { it.isLetterOrDigit() }.take(6)
```

### 2. Penyimpanan data sensitif secara aman

Token auth, expiry, dan data identitas inti tidak lagi ditaruh di preference biasa. Penyimpanan dilakukan dengan `EncryptedSharedPreferences` di [SessionManager.kt](app/src/main/java/com/example/nayakaghanasubrata/core/session/SessionManager.kt).

Contoh implementasi:

```kotlin
return EncryptedSharedPreferences.create(
    PREFERENCES_NAME,
    masterKeyAlias,
    appContext,
    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
)
```

Penyimpanan session:

```kotlin
suspend fun saveSession(token: String, expiresAt: String) {
    encryptedPreferences.edit {
        putString(TOKEN_KEY, token)
        putString(EXPIRES_AT_KEY, expiresAt)
    }
}
```

### 3. HTTPS enforcement

Sesuai asumsi bahwa server harus diperlakukan hati-hati, semua koneksi REST dan WebSocket diarahkan ke transport aman:

- REST: `https://mad.labpro.hmif.dev`
- WebSocket: `wss://mad.labpro.hmif.dev/ws/live`

Contoh dari [ApiClientFactory.kt](app/src/main/java/com/example/nayakaghanasubrata/core/network/ApiClientFactory.kt):

```kotlin
private const val BASE_URL = "https://mad.labpro.hmif.dev"
```

Contoh dari [WebsocketManager.kt](app/src/main/java/com/example/nayakaghanasubrata/core/websocket/WebsocketManager.kt):

```kotlin
private const val WS_URL = "wss://mad.labpro.hmif.dev/ws/live"
```

Manifest juga mematikan cleartext traffic:

```xml
<application
    ...
    android:usesCleartextTraffic="false">
```

### 4. Error handling tanpa membocorkan detail sensitif

Exception teknis dicatat ke Logcat, tetapi pesan ke user dibuat generik agar tidak mengekspos stack trace, detail backend, atau struktur request internal.

Contoh:

```kotlin
Log.e(TAG, "AppViewModel request failed", throwable)
feedbackMessage = "We couldn't finish that request right now. Please try again."
```

Untuk kasus session expired, aplikasi juga memaksa invalidasi session:

```kotlin
if (e.code() == 401) {
    sessionManager.clearSession()
    throw SessionExpiredException()
}
```

### 5. Rate limiting login berbasis device

Login dilindungi dengan pembatasan percobaan gagal di sisi device. Setelah 5 kali salah email/password, aplikasi akan memblokir percobaan login dari device tersebut selama 20 menit tanpa memanggil endpoint `/api/login`.

Implementasi terdapat pada [LoginRateLimiter.kt](app/src/main/java/com/example/nayakaghanasubrata/feature/auth/data/LoginRateLimiter.kt) dan dipasang pada [AppViewModel.kt](app/src/main/java/com/example/nayakaghanasubrata/app/AppViewModel.kt).



Hanya kegagalan kredensial (`401 Unauthorized`) yang dihitung sebagai failed attempt. Error jaringan, server error, email tidak valid, dan password kosong tidak menambah counter. Jika login berhasil, counter di-reset.

Catatan: mekanisme ini adalah mitigasi client-side berbasis device. Rate limiting berbasis IP dan proteksi terhadap client yang dimodifikasi tetap harus dilakukan di backend/API gateway pada sistem produksi.

## Analisis Risiko

### M4: Insufficient Input/Output Validation

Risiko:
- Input kosong, terlalu panjang, atau berisi karakter tidak terduga dapat masuk ke login, update profile, create family, dan notification API.
- Join code yang tidak difilter dapat mengirim payload kotor ke backend.

Perbaikan:
- Validasi format email kampus.
- Validasi panjang dan pola nama family.
- Validasi panjang pesan broadcast/greeting.
- Sanitasi join code ke uppercase alfanumerik.

Status:
- Sudah diperbaiki di sisi client.
- Risiko residual tetap ada bila client dimodifikasi secara manual, sehingga server-side validation tetap dibutuhkan pada sistem produksi.

### M8: Security Misconfiguration

Risiko:
- Firebase dipasang tanpa plugin `google-services`, sehingga konfigurasi `google-services.json` tidak terproses benar.
- Service background dan file sharing dapat terlalu terbuka jika manifest tidak dibatasi.
- Cleartext traffic akan menurunkan jaminan keamanan transport.

Perbaikan:
- Menambahkan plugin Gradle `com.google.gms.google-services`.
- Menambahkan `android:usesCleartextTraffic="false"`.
- Menandai service internal sebagai `exported="false"`.
- CSV export menggunakan `FileProvider`, bukan path file langsung.

Contoh file terkait:
- [build.gradle.kts](build.gradle.kts)
- [app/build.gradle.kts](app/build.gradle.kts)
- [AndroidManifest.xml](app/src/main/AndroidManifest.xml)
- [file_paths.xml](app/src/main/res/xml/file_paths.xml)

### M9: Insecure Data Storage

Risiko:
- Token auth dapat bocor jika disimpan plaintext.
- File export analytics/history dan custom pin menambah data lokal yang tersimpan.

Perbaikan:
- Token dan data sensitif dipindah ke encrypted preferences.
- Custom pin disimpan di direktori private aplikasi.
- CSV export dibuat di `cacheDir`, sehingga tetap sandboxed sampai user benar-benar melakukan share.

Contoh:

```kotlin
val file = File(appContext.cacheDir, "analytics_export.csv")
```

```kotlin
val directory = File(context.filesDir, "custom_pins").apply { mkdirs() }
```

## Catatan Tambahan

- Integrasi FCM sekarang menggunakan `google-services.json` di `app/` dan plugin `google-services`.
- Notifikasi user dapat diaktif/nonaktifkan dari profile, dan state-nya disimpan lokal melalui [AppPreferencesRepository.kt](app/src/main/java/com/example/nayakaghanasubrata/core/preferences/AppPreferencesRepository.kt).
