package com.lumo.store.platform

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.PermissionInfo
import android.os.Build
import java.io.ByteArrayInputStream
import java.io.File
import java.security.MessageDigest
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.util.zip.ZipFile

/**
 * Offline APK X-Ray Inspector.
 * Analyzes frameworks, native libraries, 16 KB page alignment, tracker SDKs,
 * permissions (and newly added permissions vs installed version), SDK targets,
 * signing certificate SHA-256, and APK size breakdown completely on-device.
 */
object ApkInspector {
    data class NativeLib(
        val name: String,
        val abi: String,
        val size: Long,
        val align: Long?,
        val knownPurpose: String?
    )

    data class PermissionEntry(
        val name: String,
        val label: String,
        val dangerous: Boolean,
        val isNew: Boolean
    )

    data class ComponentSummary(
        val kind: String,
        val total: Int,
        val exported: Int
    )

    data class Report(
        val packageName: String,
        val versionName: String,
        val frameworks: List<String>,
        val abis: List<String>,
        val compatibleWithDevice: Boolean,
        val libs: List<NativeLib>,
        val page16kReady: Boolean?,
        val trackers: List<Pair<String, String>>,
        val dexCount: Int,
        val classCount: Int,
        val sizeBreakdown: List<Pair<String, Long>>,
        val minSdk: Int,
        val targetSdk: Int,
        val permissions: List<PermissionEntry>,
        val components: List<ComponentSummary>,
        val signerSha256: String?,
        val fileSha256: String = "",
        val debugSigned: Boolean,
        val debuggable: Boolean,
        val testOnly: Boolean
    ) {
        val newPermissions: List<PermissionEntry> get() = permissions.filter { it.isNew }
        val dangerousPermissions: List<PermissionEntry> get() = permissions.filter { it.dangerous }
        val unalignedLibs: List<NativeLib>
            get() = libs.filter { it.abi in ABI64 && it.align != null && it.align < PAGE_16K }
    }

    const val PAGE_16K = 16_384L
    val ABI64 = setOf("arm64-v8a", "x86_64")

    private val KNOWN_LIBS = listOf(
        "libflutter" to "Flutter engine",
        "libapp.so" to "Flutter compiled code",
        "libhermes" to "Hermes JS engine",
        "libreactnative" to "React Native",
        "libunity" to "Unity engine",
        "libil2cpp" to "Unity IL2CPP",
        "libgodot" to "Godot engine",
        "libmonodroid" to ".NET / MAUI runtime",
        "libc++_shared" to "C++ standard library",
        "libsqlcipher" to "SQLCipher encrypted DB",
        "libsqlite" to "SQLite",
        "libmmkv" to "MMKV storage",
        "libtensorflowlite" to "TensorFlow Lite",
        "libonnxruntime" to "ONNX Runtime",
        "libopencv" to "OpenCV",
        "libavcodec" to "FFmpeg",
        "libavformat" to "FFmpeg",
        "libffmpeg" to "FFmpeg",
        "libvlc" to "VLC media engine",
        "libmpv" to "mpv player",
        "libsentry" to "Sentry crash reporting",
        "libcrashlytics" to "Firebase Crashlytics",
        "libssl" to "OpenSSL",
        "libcrypto" to "OpenSSL",
        "libcronet" to "Cronet networking",
        "libconscrypt" to "Conscrypt TLS",
        "libwg-go" to "WireGuard",
        "libtor" to "Tor",
        "libsodium" to "libsodium crypto",
        "libzstd" to "Zstandard compression",
        "libandroidx.graphics.path" to "AndroidX Graphics"
    )

    private val TRACKERS = listOf(
        Triple("com/google/firebase/analytics", "Google Firebase Analytics", "Analytics"),
        Triple("com/google/android/gms/analytics", "Google Analytics", "Analytics"),
        Triple("com/google/android/gms/tagmanager", "Google Tag Manager", "Analytics"),
        Triple("com/google/firebase/crashlytics", "Firebase Crashlytics", "Crash reporting"),
        Triple("com/crashlytics", "Firebase Crashlytics", "Crash reporting"),
        Triple("com/google/firebase/perf", "Firebase Performance", "Profiling"),
        Triple("com/google/android/gms/ads", "Google AdMob", "Ads"),
        Triple("com/facebook/appevents", "Facebook Analytics", "Analytics"),
        Triple("com/facebook/ads", "Facebook Audience Network", "Ads"),
        Triple("com/appsflyer", "AppsFlyer", "Attribution"),
        Triple("com/adjust/sdk", "Adjust", "Attribution"),
        Triple("io/branch", "Branch", "Attribution"),
        Triple("com/kochava", "Kochava", "Attribution"),
        Triple("com/amplitude", "Amplitude", "Analytics"),
        Triple("com/mixpanel", "Mixpanel", "Analytics"),
        Triple("com/segment/analytics", "Segment", "Analytics"),
        Triple("com/flurry", "Flurry", "Analytics"),
        Triple("io/sentry", "Sentry", "Crash reporting"),
        Triple("com/bugsnag", "Bugsnag", "Crash reporting"),
        Triple("com/instabug", "Instabug", "Crash reporting"),
        Triple("com/microsoft/appcenter", "App Center", "Analytics"),
        Triple("com/microsoft/clarity", "Microsoft Clarity", "Profiling"),
        Triple("com/onesignal", "OneSignal", "Notifications"),
        Triple("com/clevertap", "CleverTap", "Profiling"),
        Triple("com/braze", "Braze", "Profiling"),
        Triple("com/applovin", "AppLovin", "Ads"),
        Triple("com/unity3d/ads", "Unity Ads", "Ads"),
        Triple("com/ironsource", "ironSource", "Ads"),
        Triple("com/vungle", "Vungle", "Ads"),
        Triple("com/bytedance/sdk/openadsdk", "Pangle", "Ads"),
        Triple("com/yandex/metrica", "AppMetrica", "Analytics"),
        Triple("org/matomo", "Matomo", "Analytics"),
        Triple("com/posthog", "PostHog", "Analytics"),
        Triple("ly/count/android", "Countly", "Analytics")
    )

    private val SENSITIVE_PERMS = setOf(
        "android.permission.SYSTEM_ALERT_WINDOW",
        "android.permission.MANAGE_EXTERNAL_STORAGE",
        "android.permission.REQUEST_INSTALL_PACKAGES",
        "android.permission.QUERY_ALL_PACKAGES",
        "android.permission.PACKAGE_USAGE_STATS",
        "android.permission.WRITE_SETTINGS",
        "android.permission.BIND_DEVICE_ADMIN",
        "android.permission.REQUEST_DELETE_PACKAGES",
        "android.permission.SCHEDULE_EXACT_ALARM",
        "android.permission.USE_FULL_SCREEN_INTENT"
    )

    private const val MAX_DEX_BYTES = 96L * 1024 * 1024
    private val DEX_REGEX = Regex("""classes\d*\.dex""")

    fun detectFrameworks(entries: Collection<String>, packages: Set<String>): List<String> {
        val libs = entries.filter { it.startsWith("lib/") }.map { it.substringAfterLast('/') }.toSet()
        fun hasLib(vararg names: String) = names.any { it in libs }
        fun hasFile(prefix: String) = entries.any { it.startsWith(prefix) }
        fun hasPkg(prefix: String) = packages.any { it == prefix || it.startsWith("$prefix/") }

        return buildList {
            if (hasLib("libflutter.so") || hasFile("assets/flutter_assets/")) add("Flutter")
            if (hasLib("libreactnativejni.so", "libreactnative.so") || hasFile("assets/index.android.bundle")) {
                add(if (hasLib("libhermes.so")) "React Native (Hermes)" else "React Native")
            }
            if (hasLib("libunity.so")) add(if (hasLib("libil2cpp.so")) "Unity (IL2CPP)" else "Unity")
            if (hasLib("libgodot_android.so")) add("Godot")
            if (hasLib("libmonodroid.so", "libmonosgen-2.0.so") || hasFile("assemblies/")) add(".NET MAUI")
            if (libs.any { it.startsWith("libQt5Core") || it.startsWith("libQt6Core") }) add("Qt")
            if (hasFile("assets/capacitor.config.json")) add("Capacitor")
            else if (hasFile("assets/www/cordova.js")) add("Cordova")
            if (hasPkg("androidx/compose/runtime") || hasFile("META-INF/androidx.compose.runtime_runtime.version")) {
                add("Jetpack Compose")
            }
            if (hasPkg("kotlin") || hasFile("kotlin/kotlin.kotlin_builtins")) add("Kotlin")
        }
    }

    fun detectTrackers(packages: Set<String>): List<Pair<String, String>> = TRACKERS
        .filter { (pkg, _, _) -> packages.any { it == pkg || it.startsWith("$pkg/") } }
        .map { it.second to it.third }
        .distinct()

    fun knownLib(name: String): String? =
        KNOWN_LIBS.firstOrNull { name.startsWith(it.first) }?.second

    private fun u16(b: ByteArray, o: Int, le: Boolean): Int =
        if (le) (b[o].toInt() and 0xff) or ((b[o + 1].toInt() and 0xff) shl 8)
        else ((b[o].toInt() and 0xff) shl 8) or (b[o + 1].toInt() and 0xff)

    private fun u32(b: ByteArray, o: Int, le: Boolean): Long =
        (0 until 4).fold(0L) { acc, i ->
            acc or ((b[o + i].toLong() and 0xff) shl (8 * if (le) i else 3 - i))
        }

    private fun u64(b: ByteArray, o: Int, le: Boolean): Long =
        if (le) u32(b, o, true) or (u32(b, o + 4, true) shl 32)
        else (u32(b, o, false) shl 32) or u32(b, o + 4, false)

    fun elfLoadAlign(headerBytes: ByteArray): Long? = runCatching {
        if (headerBytes.size < 52 ||
            headerBytes[0] != 0x7f.toByte() ||
            headerBytes[1] != 'E'.code.toByte() ||
            headerBytes[2] != 'L'.code.toByte() ||
            headerBytes[3] != 'F'.code.toByte()
        ) return null

        val is64 = headerBytes[4] == 2.toByte()
        val le = headerBytes[5] == 1.toByte()
        val phoff = (if (is64) u64(headerBytes, 0x20, le) else u32(headerBytes, 0x1C, le)).toInt()
        val entSize = u16(headerBytes, if (is64) 0x36 else 0x2A, le)
        val count = u16(headerBytes, if (is64) 0x38 else 0x2C, le)

        var minAlign: Long? = null
        for (i in 0 until count) {
            val offset = phoff + i * entSize
            if (offset < 0 || offset + entSize > headerBytes.size) return minAlign
            if (u32(headerBytes, offset, le) == 1L) {
                val align = if (is64) u64(headerBytes, offset + 0x30, le) else u32(headerBytes, offset + 0x1C, le)
                minAlign = minOf(minAlign ?: align, align)
            }
        }
        minAlign
    }.getOrNull()

    fun dexPackages(dexBytes: ByteArray, into: MutableSet<String>): Int = runCatching {
        if (dexBytes.size < 0x70 ||
            dexBytes[0] != 'd'.code.toByte() ||
            dexBytes[1] != 'e'.code.toByte() ||
            dexBytes[2] != 'x'.code.toByte()
        ) return 0

        val strOff = u32(dexBytes, 0x3C, true).toInt()
        val typeCount = u32(dexBytes, 0x40, true).toInt()
        val typeOff = u32(dexBytes, 0x44, true).toInt()
        var classes = 0

        for (t in 0 until typeCount) {
            val ti = typeOff + 4 * t
            if (ti + 4 > dexBytes.size) break
            val si = strOff + 4 * u32(dexBytes, ti, true).toInt()
            if (si + 4 > dexBytes.size || si < 0) continue
            var p = u32(dexBytes, si, true).toInt()
            if (p < 0 || p >= dexBytes.size) continue
            while (p < dexBytes.size && dexBytes[p].toInt() and 0x80 != 0) p++
            p++
            if (p >= dexBytes.size || dexBytes[p] != 'L'.code.toByte()) continue
            var e = p
            while (e < dexBytes.size && dexBytes[e] != 0.toByte()) e++
            val desc = String(dexBytes, p + 1, e - p - 1, Charsets.UTF_8)
            val slash = desc.lastIndexOf('/')
            if (slash > 0) into += desc.substring(0, slash)
            classes++
        }
        classes
    }.getOrDefault(0)

    fun sizeGroup(entry: String): String = when {
        entry.endsWith(".dex") -> "Code (DEX)"
        entry.startsWith("lib/") -> "Native Libs"
        entry.startsWith("res/") || entry == "resources.arsc" -> "Resources"
        entry.startsWith("assets/") -> "Assets"
        else -> "Other"
    }

    @Suppress("DEPRECATION")
    fun inspect(ctx: Context, file: File): Report? = runCatching {
        val pm = ctx.packageManager
        val flags = PackageManager.GET_PERMISSIONS or
                PackageManager.GET_ACTIVITIES or
                PackageManager.GET_SERVICES or
                PackageManager.GET_RECEIVERS or
                PackageManager.GET_PROVIDERS or
                if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES

        val pi = pm.getPackageArchiveInfo(file.absolutePath, flags) ?: return null
        val ai = pi.applicationInfo
        val libs = ArrayList<NativeLib>()
        val packages = HashSet<String>()
        val sizes = LinkedHashMap<String, Long>()
        var dexCount = 0
        var classCount = 0
        var dexBytesRead = 0L
        val names = ArrayList<String>()

        ZipFile(file).use { zip ->
            for (entry in zip.entries()) {
                if (entry.isDirectory) continue
                val n = entry.name
                names += n
                sizes.merge(sizeGroup(n), entry.compressedSize.coerceAtLeast(0L), Long::plus)
                if (n.startsWith("lib/") && n.endsWith(".so") && n.count { it == '/' } == 2) {
                    val head = zip.getInputStream(entry).use { stream ->
                        val buf = ByteArray(64 * 1024)
                        var read = 0
                        while (read < buf.size) {
                            val r = stream.read(buf, read, buf.size - read)
                            if (r < 0) break
                            read += r
                        }
                        buf.copyOf(read)
                    }
                    val libName = n.substringAfterLast('/')
                    val abi = n.split('/')[1]
                    libs += NativeLib(libName, abi, entry.size, elfLoadAlign(head), knownLib(libName))
                } else if (n.matches(DEX_REGEX)) {
                    dexCount++
                    if (dexBytesRead + entry.size <= MAX_DEX_BYTES) {
                        dexBytesRead += entry.size
                        classCount += dexPackages(zip.getInputStream(entry).use { it.readBytes() }, packages)
                    }
                }
            }
        }

        val abis = libs.map { it.abi }.distinct().sortedBy { if (it in ABI64) 0 else 1 }
        val supported = Build.SUPPORTED_ABIS.toSet()
        val libs64 = libs.filter { it.abi in ABI64 }

        val installedPerms = runCatching {
            pm.getPackageInfo(pi.packageName, PackageManager.GET_PERMISSIONS).requestedPermissions?.toSet()
        }.getOrNull()

        val perms = pi.requestedPermissions.orEmpty().distinct().map { p ->
            val level = runCatching {
                pm.getPermissionInfo(p, 0).protectionLevel and PermissionInfo.PROTECTION_MASK_BASE
            }.getOrNull()
            PermissionEntry(
                name = p,
                label = permLabel(p),
                dangerous = level == PermissionInfo.PROTECTION_DANGEROUS || p in SENSITIVE_PERMS,
                isNew = installedPerms != null && p !in installedPerms
            )
        }.sortedWith(compareByDescending<PermissionEntry> { it.isNew }.thenByDescending { it.dangerous }.thenBy { it.label })

        fun <T> comp(kind: String, arr: Array<T>?, exported: (T) -> Boolean) =
            ComponentSummary(kind, arr?.size ?: 0, arr?.count(exported) ?: 0)

        val cert = signerCert(pi)

        Report(
            packageName = pi.packageName.orEmpty(),
            versionName = pi.versionName.orEmpty(),
            frameworks = detectFrameworks(names, packages),
            abis = abis,
            compatibleWithDevice = abis.isEmpty() || abis.any { it in supported },
            libs = libs.sortedWith(compareBy({ it.abi !in ABI64 }, { it.abi }, { it.name })),
            page16kReady = if (libs64.isEmpty()) null else libs64.all { (it.align ?: PAGE_16K) >= PAGE_16K },
            trackers = detectTrackers(packages),
            dexCount = dexCount,
            classCount = classCount,
            sizeBreakdown = sizes.entries.sortedByDescending { it.value }.map { it.key to it.value },
            minSdk = ai?.minSdkVersion ?: 0,
            targetSdk = ai?.targetSdkVersion ?: 0,
            permissions = perms,
            components = listOf(
                comp("Activities", pi.activities) { it.exported },
                comp("Services", pi.services) { it.exported },
                comp("Receivers", pi.receivers) { it.exported },
                comp("Providers", pi.providers) { it.exported }
            ),
            signerSha256 = cert?.let {
                MessageDigest.getInstance("SHA-256").digest(it.encoded).joinToString(":") { b -> "%02X".format(b) }
            },
            fileSha256 = computeFileSha256(file),
            debugSigned = cert?.subjectX500Principal?.name?.contains("CN=Android Debug") == true,
            debuggable = ai != null && (ai.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0,
            testOnly = ai != null && (ai.flags and ApplicationInfo.FLAG_TEST_ONLY) != 0
        )
    }.getOrNull()

    @Suppress("DEPRECATION")
    private fun signerCert(pi: PackageInfo): X509Certificate? = runCatching {
        val sig = if (Build.VERSION.SDK_INT >= 28) {
            pi.signingInfo?.let {
                if (it.hasMultipleSigners()) it.apkContentsSigners else it.signingCertificateHistory
            }?.lastOrNull()
        } else {
            pi.signatures?.firstOrNull()
        }
        sig?.let {
            CertificateFactory.getInstance("X.509").generateCertificate(ByteArrayInputStream(it.toByteArray())) as X509Certificate
        }
    }.getOrNull()

    fun permLabel(permission: String): String =
        permission.substringAfterLast('.').lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }

    fun computeFileSha256(file: File): String = runCatching {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                digest.update(buf, 0, read)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }.getOrDefault("")

    fun matchesReleaseChecksum(fileSha256: String, releaseNotes: String): Boolean {
        val cleanHash = fileSha256.replace(":", "").replace(" ", "").trim().lowercase()
        if (cleanHash.length != 64 || releaseNotes.isBlank()) return false
        val candidates = Regex("""\b[0-9a-fA-F]{64}\b""").findAll(releaseNotes).map { it.value.lowercase() }
        return candidates.any { it == cleanHash }
    }

    fun androidVersionName(api: Int): String = when (api) {
        0 -> "?"
        in 1..20 -> "4.x"
        21, 22 -> "5"
        23 -> "6"
        24, 25 -> "7"
        26, 27 -> "8"
        28 -> "9"
        29, 30, 31 -> (api - 19).toString()
        32 -> "12L"
        else -> (api - 20).toString()
    }
}
