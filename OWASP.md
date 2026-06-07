# OWASP 

Dokumen ini melengkapi requirement OWASP khususnya pada:
- M4: Insufficient Input/Output Validation
- M8: Security Misconfiguration
- M9: Insecure Data Storage

Selain analisis, bagian ini juga menunjukkan implementasi yang benar-benar dikerjakan pada source code perangkat lunak.

---

## Ringkasan

### Praktik Keamanan Yang Diimplementasikan

| Praktik | Dilakukan di Section |
|---------|---------------------|
| Input validation pada form | M4: Fix 1-6 |
| Penyimpanan data sensitif secara aman | M9: Fix 1-5 |
| Penggunaan koneksi aman (HTTPS) | M9: Fix 3 |
| Error handling tanpa ekspos informasi sensitif | M8: Fix 1-6 |
| Rate limiting login berbasis device | M3: Fix 1 |

### Analisis Risiko

| Vulnerability | Section |
|---------------|---------|
| M3: Insufficient Authentication / Authorization | M3 |
| M4: Insufficient Input/Output Validation | M4 |
| M8: Security Misconfiguration | M8 |
| M9: Insecure Data Storage | M9 |

---

## M3: Insufficient Authentication / Authorization

### Fix 1: Login Rate Limiting Berbasis Device

#### Status Sebelum

Sebelum perbaikan, endpoint login dapat dipanggil berulang kali dari aplikasi tanpa pembatasan jumlah percobaan. Validasi lokal hanya memastikan email berbentuk email kampus dan password tidak kosong, tetapi aplikasi belum menyimpan jumlah percobaan login gagal.

Jika user memasukkan email/password yang salah berkali-kali, aplikasi tetap akan mengirim request ke `/api/login` selama device masih online. Tidak ada cooldown, lockout, atau mekanisme lokal untuk menghentikan percobaan brute force dari device yang sama.

#### Temuan Celah

Kondisi tersebut berkaitan dengan M3: Insecure Authentication/Authorization karena flow autentikasi belum memiliki kontrol anti-abuse pada sisi client. Tanpa rate limiting, attacker yang menggunakan aplikasi normal dapat melakukan percobaan password berulang terhadap satu akun atau banyak akun.

Dampaknya adalah peningkatan risiko brute force dan credential stuffing. Selain itu, request login yang terus dikirim juga dapat membebani backend. Walaupun server tetap menjadi tempat utama untuk enforce authentication security, aplikasi client juga perlu mengurangi kemungkinan abuse sesuai asumsi tugas bahwa server diperlakukan tidak sepenuhnya aman.

#### Prinsip yang Diterapkan

Rate limiting diterapkan secara device-based. Aplikasi menyimpan jumlah kegagalan login dan waktu lockout pada storage lokal device. Setelah 5 kali gagal login karena kredensial salah, device tersebut diblokir dari percobaan login selama 20 menit.

Hanya kegagalan kredensial dari server (`401 Unauthorized`) yang dihitung sebagai failed attempt. Error validasi lokal seperti email tidak valid atau password kosong tidak menambah counter. Error jaringan dan server error juga tidak dihitung, karena bukan bukti brute force credential. Jika login berhasil, counter di-reset.

Mekanisme ini dibuat sebagai defense-in-depth di sisi client. Risiko residual tetap ada karena client Android dapat dimodifikasi, sehingga rate limiting berbasis IP, account, atau global tetap harus diterapkan di backend/API gateway untuk sistem produksi.

#### Fix

Implementasi terdapat pada [LoginRateLimiter.kt](app/src/main/java/com/example/nayakaghanasubrata/feature/auth/data/LoginRateLimiter.kt) dan dipasang pada flow login di [AppViewModel.kt](app/src/main/java/com/example/nayakaghanasubrata/app/AppViewModel.kt).

Konfigurasi jumlah percobaan dan durasi lockout:

```kotlin
private const val MAX_FAILED_ATTEMPTS = 5
private const val LOCKOUT_DURATION_MS = 20 * 60 * 1000L
```

Sebelum request login dikirim ke `/api/login`, aplikasi mengecek apakah device masih berada dalam periode lockout:

```kotlin
val rateLimitState = loginRateLimiter.currentState()
if (rateLimitState.isLocked) {
    _uiState.update {
        it.copy(feedbackMessage = loginLockoutMessage(rateLimitState.remainingMillis))
    }
    return
}
```

Ketika login gagal karena kredensial salah, aplikasi mencatat failed attempt. Jika jumlah gagal mencapai batas, aplikasi langsung mengaktifkan lockout:

```kotlin
val invalidCredentials = isInvalidCredentials(throwable)
val feedbackMessage = if (invalidCredentials) {
    val updatedRateLimitState = loginRateLimiter.recordFailedAttempt()
    if (updatedRateLimitState.isLocked) {
        loginLockoutMessage(updatedRateLimitState.remainingMillis)
    } else {
        "Email atau password salah. Sisa kesempatan: ${updatedRateLimitState.remainingAttempts}."
    }
} else {
    resolveLoginErrorMessage(throwable)
}
```

Jika login berhasil, state rate limiter dihapus supaya user yang sudah berhasil autentikasi tidak tetap terkena sisa percobaan gagal sebelumnya:

```kotlin
loginRateLimiter.reset()
```

### Status akhir

risiko brute force dari aplikasi normal berkurang karena percobaan login berulang dibatasi di sisi device. Percobaan ke-6 setelah 5 kali kegagalan tidak lagi memanggil endpoint `/api/login`, melainkan langsung menampilkan pesan lockout dengan sisa waktu tunggu.

---

## M4: Insufficient Input/Output Validation

### Status Sebelum

Email login sudah divalidasi dengan regex kampus `^[0-9]+@std\.stei\.itb\.ac\.id$`. Password hanya dicek apakah kosong atau tidak, tanpa panjang minimum atau filter karakter. Ini keputusan desain karena server yang mendefinisikan kredensial valid (format NIM), jadi client hanya perlu sanity check.

Family name sudah divalidasi dengan panjang 3-40 karakter dan filter `[A-Za-z0-9 ]`. Join code sudah disanitasi real-time menjadi uppercase alphanumeric dengan panjang tepat 6 karakter.

Display name hanya dicek `.isBlank()` dan panjang 3-60 karakter, tanpa character filter. Broadcast message hanya dicek panjang 3-200 karakter, tanpa content filtering.

### Temuan Celah

Password tidak memiliki persyaratan kompleksitas, tapi ini acceptable karena server yang kontrol validasi kredensial. Display name tidak ada character filter, berpotensi mengandung karakter khusus yang bisa merusak tampilan. Broadcast message tidak ada content filtering, meskipun tidak ada XSS vector di native app, tetap berisiko kalau di masa depan ada WebView.

Join code dari deeplink (`nimons360://family/{id}?code={code}`) tidak melewati sanitasi yang sama seperti jalur ketik manual. Sanitasi hanya diterapkan di `onJoinFamilyCodeChanged` (UI), sedangkan code dari URI query parameter langsung masuk ke `joinFamilyCodeInput` tanpa filter alphanumeric. Karakter spesial seperti `!@#$%^&*()` bisa lolos ke server. Selain itu, `familyId` dari deeplink tidak divalidasi batas bawah; `toIntOrNull()` menerima nilai negatif dan nol, menyebabkan request API dengan ID tidak valid.

Remote image URL dari `profileImageUrl` di-load tanpa validasi domain. Fungsi `toAbsoluteImageUrl()` menerima semua URL berawalan `https://` tanpa memeriksa apakah domain-nya adalah `mad.labpro.hmif.dev`. Jika server (asumsi tidak aman) mengembalikan URL malicious, aplikasi akan membuka koneksi ke domain arbitrary, mengekspos IP pengguna (client-side SSRF).

### Prinsip yang Diterapkan

Semua validasi dilakukan client-side sebelum request dikirim ke server. Validasi mencakup format (regex untuk email), panjang minimum dan maksimum, serta character whitelist untuk mencegah injection. Join code disanitasi real-time di UI layer, bukan hanya di ViewModel, sehingga user tidak bisa memasukkan karakter invalid dari awal. Validasi juga diterapkan di semua entry point termasuk deeplink (IPC), bukan hanya form UI, sehingga tidak ada bypass dari intent eksternal. Remote image URL divalidasi domain untuk mencegah koneksi ke server luar. Server-side validation tetap diperlukan karena client bisa dimodifikasi manual.

### Fix

Validasi client-side dipasang pada login, edit profile, create family, join code, broadcast notification, greeting, dan deeplink handler.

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

Join code dibatasi ke karakter aman dan panjang tepat 6:

```kotlin
val sanitized = value.uppercase().filter { it.isLetterOrDigit() }.take(6)
```

#### Fix 1: Deeplink Sanitization + familyId Validation

**File:** [MainActivity.kt](app/src/main/java/com/example/nayakaghanasubrata/MainActivity.kt)

**Before:**
```kotlin
private fun handleDeepLink(intent: Intent?) {
    val uri = intent?.data ?: return
    if (uri.scheme != "nimons360" || uri.host != "family") return
    val familyId = uri.lastPathSegment?.toIntOrNull() ?: return
    val code = uri.getQueryParameter("code") ?: ""
    appViewModel.handleDeepLink(familyId, code)
}
```

**After:**
```kotlin
private fun handleDeepLink(intent: Intent?) {
    val uri = intent?.data ?: return
    if (uri.scheme != "nimons360" || uri.host != "family") return
    val familyId = uri.lastPathSegment?.toIntOrNull()?.takeIf { it > 0 } ?: return
    val code = uri.getQueryParameter("code")
        ?.uppercase()
        ?.filter { it.isLetterOrDigit() }
        ?.take(6)
        ?: ""
    appViewModel.handleDeepLink(familyId, code)
}
```

Deeplink code sekarang disanitasi identik dengan `onJoinFamilyCodeChanged`: uppercase, filter alphanumeric, maksimal 6 karakter. `familyId` juga divalidasi harus > 0.

**File:** [FamilyViewModel.kt](app/src/main/java/com/example/nayakaghanasubrata/feature/family/presentation/FamilyViewModel.kt)

**Before:**
```kotlin
fun openJoinDialog() {
    if (uiState.value.currentFamilyDetail?.isMember != false) return
    val pendingCode = uiState.value.pendingDeepLinkJoinCode
    _uiState.update {
        it.copy(
            joinDialogVisible = true,
            joinFamilyCodeInput = pendingCode.ifBlank { "" },
            ...
        )
    }
}
```

**After:**
```kotlin
fun openJoinDialog() {
    if (uiState.value.currentFamilyDetail?.isMember != false) return
    val pendingCode = uiState.value.pendingDeepLinkJoinCode
    val sanitized = pendingCode.uppercase().filter { it.isLetterOrDigit() }.take(6)
    _uiState.update {
        it.copy(
            joinDialogVisible = true,
            joinFamilyCodeInput = sanitized.ifBlank { "" },
            ...
        )
    }
}
```

Lapisan tambahan sanitasi di `openJoinDialog` sebagai defense-in-depth, sehingga jika ada codepath lain yang mengisi `pendingDeepLinkJoinCode`, code tetap tersanitasi saat dialog dibuka.

#### Fix 2: Remote Image URL Domain Validation (SSRF Prevention)

**File:** [FamilyDetailScreen.kt](app/src/main/java/com/example/nayakaghanasubrata/feature/family/presentation/FamilyDetailScreen.kt) dan [AppRoot.kt](app/src/main/java/com/example/nayakaghanasubrata/app/AppRoot.kt)

`toAbsoluteImageUrl()` sebelumnya menerima semua URL yang berawalan `https://` tanpa validasi domain. Jika server mengembalikan `profileImageUrl` malicious (misal `https://attacker.com/collect?ip=`), aplikasi akan membuka koneksi ke domain arbitrary, mengekspos IP pengguna.

**Before:**
```kotlin
private fun String.toAbsoluteImageUrl(): String {
    if (isBlank()) return ""
    return if (startsWith("https://")) {
        this  // <- semua https URL diterima tanpa validasi domain
    } else if (startsWith("http://")) {
        ""
    } else {
        "https://mad.labpro.hmif.dev${if (startsWith("/")) this else "/$this"}"
    }
}
```

**After:**
```kotlin
private fun String.toAbsoluteImageUrl(): String {
    if (isBlank()) return ""
    return if (startsWith("https://")) {
        if (startsWith("https://mad.labpro.hmif.dev")) this else ""
    } else if (startsWith("http://")) {
        ""
    } else {
        "https://mad.labpro.hmif.dev${if (startsWith("/")) this else "/$this"}"
    }
}
```

URL external yang bukan dari domain `mad.labpro.hmif.dev` akan dikembalikan sebagai string kosong, sehingga tidak ada koneksi yang dibuat. Fix diterapkan di kedua file yang memiliki duplikasi fungsi `toAbsoluteImageUrl()`.

### Status Akhir

Semua form input (email, display name, family name, join code, broadcast message, greeting) sudah divalidasi di client-side. Deeplink entry point sekarang juga menerapkan sanitasi yang identik dengan form UI, sehingga tidak ada bypass via intent eksternal. `familyId` dari deeplink divalidasi harus bilangan bulat positif. Remote image URL sekarang divalidasi domain sebelum koneksi dibuka untuk mencegah SSRF. Semua risiko input validation sekarang Low.

---

## M8: Security Misconfiguration

### Status Sebelum

Cleartext traffic sudah dimatikan di manifest dengan `usesCleartextTraffic="false"`. Tapi HttpLoggingInterceptor aktif di semua build type, termasuk release. Log.e() dengan full stack trace juga aktif di production. WebSocket manager me-log raw payload yang berisi PII seperti email, nama, dan koordinat GPS.

Selain itu, release build tidak memiliki code obfuscation (`isMinifyEnabled = false`) sehingga APK bisa di-decompile dengan mudah. FileProvider mengekspos seluruh cache directory (`path="."`) tanpa restriksi subdirectory.

### Temuan Celah

HttpLoggingInterceptor aktif di release build membuat URL dan response code terekspos di logcat semua device. Log.e() dengan full stack trace di production membuat detail exception bisa dibaca via logcat. WebSocket raw payload logging mengekspos PII (email, nama, GPS coordinates) di logcat.

Selain itu, `isMinifyEnabled = false` di release build berarti tidak ada code obfuscation, sehingga APK release mengandung semua nama class, method, dan hardcoded string (API URL, deeplink scheme) yang bisa dibaca dengan mudah via decompiler. FileProvider juga mengekspos seluruh cache directory (`path="."`) sehingga aplikasi penerima URI permission grant bisa mengakses file apa pun di cache, bukan hanya file yang dibagikan.

### Prinsip yang Diterapkan

Semua logging sekarang build-type aware. Detail lengkap hanya muncul di debug builds untuk troubleshooting, sementara release builds hanya menampilkan pesan minimal tanpa data sensitif. Exception object tidak di-pass ke Log di release builds untuk mencegah stack trace leakage. Raw payload tidak di-log, hanya metadata seperti type dan size yang aman.

### Fix

#### Fix 1: HTTP Logging Interceptor - Guard dengan BuildConfig.DEBUG

**File:** [ApiClientFactory.kt](app/src/main/java/com/example/nayakaghanasubrata/core/network/ApiClientFactory.kt)

**Before:**
```kotlin
val logging = HttpLoggingInterceptor().apply {
    level = HttpLoggingInterceptor.Level.BASIC
}
```

**After:**
```kotlin
val logging = HttpLoggingInterceptor().apply {
    level = if (com.example.nayakaghanasubrata.BuildConfig.DEBUG) {
        HttpLoggingInterceptor.Level.BASIC
    } else {
        HttpLoggingInterceptor.Level.NONE
    }
}
```

Debug builds dapat `Level.BASIC` untuk development, release builds dapat `Level.NONE` sehingga tidak ada HTTP logging sama sekali. Ini mencegah kebocoran informasi API usage di production.

---

#### Fix 2: WebSocket Manager - Raw Payload Logging

**File:** [WebsocketManager.kt](app/src/main/java/com/example/nayakaghanasubrata/core/websocket/WebsocketManager.kt)

**Before:**
```kotlin
"error" -> {
    Log.w(TAG, "WS error event: $text")
}

else -> Log.w(TAG, "Unknown WS message type: $type, raw=$text")
```

**After:**
```kotlin
"error" -> {
    if (BuildConfig.DEBUG) Log.w(TAG, "WS error event received, size=${text.length}")
    else Log.w(TAG, "WS error event received")
}

else -> {
    if (BuildConfig.DEBUG) Log.w(TAG, "Unknown WS message type: $type, size=${text.length}")
    else Log.w(TAG, "Unknown WS message type: $type")
}
```

Raw payload `$text` tidak lagi di-log. Hanya metadata yang di-log yaitu `type` dan `size` yang aman dan tidak berisi PII. Stack trace tidak di-pass ke Log di release builds.

---

#### Fix 3: WebSocket Manager - Connection Failure Logging

**File:** [WebsocketManager.kt](app/src/main/java/com/example/nayakaghanasubrata/core/websocket/WebsocketManager.kt)

**Before:**
```kotlin
override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
    Log.e(TAG, "WebSocket failure: ${t.message}", t)
    isOpen = false
    this@WebSocketManager.webSocket = null
}
```

**After:**
```kotlin
override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
    if (BuildConfig.DEBUG) Log.e(TAG, "WebSocket failure: ${t.javaClass.simpleName}, code=${response?.code}")
    else Log.e(TAG, "WebSocket failure")
    isOpen = false
    this@WebSocketManager.webSocket = null
}
```

`t.message` diganti dengan `t.javaClass.simpleName` yang hanya nama exception type dan aman. Response code di-log untuk debugging karena tidak sensitif. Stack trace hanya muncul di debug builds.

---

#### Fix 4: Presence Sync Service - Location Data Exposure

**File:** [PresenceSyncService.kt](app/src/main/java/com/example/nayakaghanasubrata/feature/map/background/PresenceSyncService.kt)

**Before:**
```kotlin
} catch (error: Exception) {
    Log.e(TAG, "Failed to publish background presence", error)
}
```

**After:**
```kotlin
} catch (error: Exception) {
    if (BuildConfig.DEBUG) Log.e(TAG, "Failed to publish background presence: ${error.javaClass.simpleName}")
    else Log.e(TAG, "Failed to publish background presence")
}
```

Exception object tidak lagi di-pass ke Log sehingga tidak ada stack trace di release. Hanya exception class name yang di-log di debug builds. Koordinat GPS dan user data tidak terekspos.

#### Fix 5: Release Build Code Obfuscation

**File:** [build.gradle.kts](app/build.gradle.kts)

Release build sebelumnya memiliki `isMinifyEnabled = false`, artinya R8/ProGuard code shrinking dan obfuscation mati total. APK release mengandung semua nama class, method, field, dan hardcoded string (API base URL, deeplink scheme, redirect URL) yang bisa dibaca dengan mudah via decompiler.

**Before:**
```kotlin
release {
    isMinifyEnabled = false
    proguardFiles(
        getDefaultProguardFile("proguard-android-optimize.txt"),
        "proguard-rules.pro"
    )
}
```

**After:**
```kotlin
release {
    isMinifyEnabled = true
    isShrinkResources = true
    proguardFiles(
        getDefaultProguardFile("proguard-android-optimize.txt"),
        "proguard-rules.pro"
    )
}
```

`isMinifyEnabled = true` mengaktifkan R8 untuk code shrinking, obfuscation (mengganti nama class/method dengan karakter pendek), dan optimization. `isShrinkResources = true` menghapus resource yang tidak digunakan. Ini mempersulit reverse engineering dan mengurangi ukuran APK.

#### Fix 6: FileProvider Path Restriction

**File:** [file_paths.xml](app/src/main/res/xml/file_paths.xml), [FamilyDetailScreen.kt](app/src/main/java/com/example/nayakaghanasubrata/feature/family/presentation/FamilyDetailScreen.kt), [MapToolsViewModel.kt](app/src/main/java/com/example/nayakaghanasubrata/feature/map/presentation/MapToolsViewModel.kt)

FileProvider sebelumnya mengekspos seluruh cache directory (`path="."`) untuk shared QR dan CSV export, sehingga semua file di cache bisa diakses oleh aplikasi eksternal yang menerima URI permission grant.

**Before (`file_paths.xml`):**
```xml
<cache-path name="shared_qr" path="." />
<cache-path name="cache_exports" path="." />
```

**After (`file_paths.xml`):**
```xml
<cache-path name="shared_qr" path="shared_qr/" />
<cache-path name="cache_exports" path="cache_exports/" />
```

File yang dibagikan sekarang ditulis ke subdirectory spesifik:
- QR code → `cacheDir/shared_qr/nimons360_qr.png`
- CSV export → `cacheDir/cache_exports/analytics_export.csv` dan `cacheDir/cache_exports/location_history_export.csv`

Ini membatasi akses aplikasi penerima hanya ke file di subdirectory terkait, bukan seluruh cache.

### Status Akhir

Cleartext traffic tetap dimatikan di manifest. HttpLoggingInterceptor sekarang guarded dengan BuildConfig.DEBUG sehingga hanya aktif di debug builds. Log.e() di production juga guarded dengan BuildConfig.DEBUG. WebSocket raw payload logging diganti dengan metadata-only logging. Release build sekarang di-obfuscate dengan R8, making reverse engineering lebih sulit. FileProvider paths dibatasi ke subdirectory spesifik untuk mencegah akses ke file yang tidak relevan. Semua risiko security misconfiguration sekarang Low.

---

## M9: Insecure Data Storage

### Status Sebelum

Auth token disimpan dengan EncryptedSharedPreferences menggunakan AES-256 SIV/GCM, risiko Low. Room DB (SQLite) tidak terenkripsi dan menyimpan location history serta favorites, risiko Medium. Plain SharedPreferences menyimpan toggle preferences dan pin IDs, risiko Low. Backup rules sudah exclude session data tapi belum exclude Room DB, sehingga location history bisa ikut tersimpan di Google Drive backup.

### Temuan Celah

Room DB tidak terenkripsi sehingga location history bisa dibaca via rooted device file access di `/data/data/.../databases/`, ADB backup jika device Android di bawah 12, atau physical device extraction tools.

![Room DB tidak terenkripsi terlihat di DB Browser for SQLite](docs/foto_aplikasi/room_db_unencrypted.png)

Room DB juga tidak di-exclude dari backup sehingga location history bisa ikut tersimpan di Google Drive backup. Keduanya sudah diatasi: Room DB sekarang terenkripsi dengan SQLCipher (Fix 5) dan di-exclude dari backup (Fix 2).

### Fix

#### Fix 1: Auth Token Storage dengan EncryptedSharedPreferences

Token auth, expiry, dan data identitas inti disimpan dengan `EncryptedSharedPreferences` di [SessionManager.kt](app/src/main/java/com/example/nayakaghanasubrata/core/session/SessionManager.kt).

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

---

#### Fix 2: Room DB Backup Exclusion

Tambahkan `<exclude domain="database">` ke `data_extraction_rules.xml` dan `backup_rules.xml`:

**Sebelum (`data_extraction_rules.xml`):**
```xml
<?xml version="1.0" encoding="utf-8"?>
<data-extraction-rules>
    <cloud-backup>
        <!-- TODO: Use <include> and <exclude> to control what is backed up.
        <include .../>
        <exclude .../>
        -->
    </cloud-backup>
    <!--
    <device-transfer>
        <include .../>
        <exclude .../>
    </device-transfer>
    -->
</data-extraction-rules>
```

**Sesudah (`data_extraction_rules.xml`):**
```xml
<?xml version="1.0" encoding="utf-8"?>
<data-extraction-rules>
    <cloud-backup>
        <exclude domain="sharedpref" path="secure_session.xml" />
        <exclude domain="file" path="datastore/session.preferences_pb" />
        <exclude domain="database" path="family_local.db" />
    </cloud-backup>
    <device-transfer>
        <exclude domain="sharedpref" path="secure_session.xml" />
        <exclude domain="file" path="datastore/session.preferences_pb" />
        <exclude domain="database" path="family_local.db" />
    </device-transfer>
</data-extraction-rules>
```

**Sebelum (`backup_rules.xml`):**
```xml
<?xml version="1.0" encoding="utf-8"?>
<full-backup-content>
    <exclude domain="sharedpref" path="secure_session.xml" />
    <exclude domain="file" path="datastore/session.preferences_pb" />
</full-backup-content>
```

**Sesudah (`backup_rules.xml`):**
```xml
<?xml version="1.0" encoding="utf-8"?>
<full-backup-content>
    <exclude domain="sharedpref" path="secure_session.xml" />
    <exclude domain="file" path="datastore/session.preferences_pb" />
    <exclude domain="database" path="family_local.db" />
</full-backup-content>
```

---

#### Fix 3: HTTPS Enforcement

Sesuai asumsi bahwa server harus diperlakukan hati-hati, semua koneksi REST dan WebSocket diarahkan ke transport aman. REST menggunakan `https://mad.labpro.hmif.dev`, WebSocket menggunakan `wss://mad.labpro.hmif.dev/ws/live`.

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

---

#### Fix 4: Local File Storage

Custom pin disimpan di direktori private aplikasi:

```kotlin
val directory = File(context.filesDir, "custom_pins").apply { mkdirs() }
```

CSV export dibuat di `cacheDir`, sehingga tetap sandboxed sampai user benar-benar melakukan share:

```kotlin
val file = File(appContext.cacheDir, "analytics_export.csv")
```

---

#### Fix 5: Room DB Encryption dengan SQLCipher

Room DB (`family_local.db`) sebelumnya tidak terenkripsi, sehingga location history, favorite locations, marked locations, dan foto bisa dibaca langsung dari file SQLite di `/data/data/.../databases/` pada rooted device atau melalui physical extraction tools.

Enkripsi diimplementasikan menggunakan SQLCipher (`net.zetetic:android-database-sqlcipher`) dengan passphrase 256-bit yang di-generate secara acak dan disimpan di `EncryptedSharedPreferences` (AES-256 SIV/GCM), sehingga passphrase terlindungi oleh Android Keystore.

**File:** [DatabaseEncryptionHelper.kt](app/src/main/java/com/example/nayakaghanasubrata/core/database/DatabaseEncryptionHelper.kt)

```kotlin
object DatabaseEncryptionHelper {
    private const val PREFS_NAME = "db_encryption_prefs"
    private const val DB_PASSPHRASE_KEY = "db_passphrase_hex"
    private const val PASSPHRASE_LENGTH = 32

    fun getSupportFactory(context: Context): SupportFactory {
        val passphrase = getOrCreatePassphrase(context.applicationContext)
        val passphraseBytes = passphrase.toByteArray(Charsets.UTF_8)
        return SupportFactory(passphraseBytes)
    }

    private fun getOrCreatePassphrase(context: Context): String {
        val prefs = createEncryptedPrefs(context)
        val existing = prefs.getString(DB_PASSPHRASE_KEY, null)
        if (existing != null) return existing

        val bytes = ByteArray(PASSPHRASE_LENGTH)
        SecureRandom().nextBytes(bytes)
        val hex = bytes.joinToString("") { "%02x".format(it) }

        prefs.edit().putString(DB_PASSPHRASE_KEY, hex).apply()
        return hex
    }
}
```

**File:** [FamilyLocalDatabase.kt](app/src/main/java/com/example/nayakaghanasubrata/feature/family/data/local/FamilyLocalDatabase.kt)

```kotlin
Room.databaseBuilder(
    context.applicationContext,
    FamilyLocalDatabase::class.java,
    "family_local.db",
).openHelperFactory(DatabaseEncryptionHelper.getSupportFactory(context))
    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
    .fallbackToDestructiveMigration()
    .build()
```

Passphrase di-generate sekali saat pertama kali database dibuka, kemudian disimpan di `EncryptedSharedPreferences` yang di-backup oleh Android Keystore. Pada pembukaan database berikutnya, passphrase yang sama diambil dari storage dan digunakan untuk mendekripsi. File database lama (plaintext) akan otomatis di-wipe oleh `fallbackToDestructiveMigration()` karena tidak bisa dibuka dengan SQLCipher.

![Room DB terenkripsi — header sudah tidak SQLite format](docs/foto_aplikasi/room_db_encrypted.png)

**Bukti enkripsi:** 256 byte pertama file DB menunjukkan ciphertext acak (`FF FE 16 00 7A...`), bukan header SQLite `53 71 6C 69 74 65 20 66 6F 72 6D 61 74 20 33 00` (`SQLite format 3\0`). File tidak bisa dibaca tanpa passphrase SQLCipher.

![Dump kode fungsi enkripsi database](docs/foto_aplikasi/room_db_dump_encrypt_function.png)

Fungsi `dumpTables()` pada `FamilyLocalDatabase.kt` digunakan untuk memverifikasi bahwa data di dalam Room DB dapat dibaca oleh aplikasi setelah dienkripsi. Fungsi ini melakukan query `SELECT *` pada setiap tabel (`pinned_families`, `favorite_locations`, `location_history`, `marked_locations`, `location_photos`) dan mencetak hasilnya ke logcat. Jika enkripsi berhasil, fungsi ini akan mengembalikan data yang terbaca karena aplikasi memiliki passphrase yang benar. Jika enkripsi gagal atau passphrase salah, query akan menghasilkan error atau data kosong.

![Logcat eksekusi fungsi enkripsi database](docs/foto_aplikasi/room_db_envrypt_function_execution.png)

Logcat di atas menunjukkan hasil eksekusi `dumpTables()` setelah database dienkripsi. Terlihat bahwa semua tabel berhasil di-query dan data ditampilkan dengan benar (misalnya `location_history` menampilkan 19 baris data koordinat). Ini membuktikan bahwa: (1) enkripsi SQLCipher berjalan dengan baik, (2) passphrase berhasil di-generate dan disimpan di `EncryptedSharedPreferences`, dan (3) aplikasi dapat mendekripsi dan membaca data secara normal melalui fungsi `getSupportFactory()`.

### Status Akhir

EncryptedSharedPreferences tetap menggunakan AES-256 SIV/GCM untuk token JWT dan PII, risiko Low. Room DB sekarang terenkripsi dengan SQLCipher menggunakan passphrase 256-bit yang disimpan di EncryptedSharedPreferences (dilindungi Android Keystore), risiko Low. Plain SharedPreferences untuk toggle prefs dan pin IDs tetap risiko Low. Backup rules sekarang exclude session dan database, risiko Low. Room DB di backup sekarang excluded, risiko Low.
