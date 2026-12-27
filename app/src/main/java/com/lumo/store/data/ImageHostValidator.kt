package com.lumo.store.data

import android.content.Context
import android.net.Uri
import android.util.Base64
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.forms.submitForm
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.parameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URI

enum class ImageHostKind(val displayName: String) {
    CLOUDINARY("Cloudinary"),
    IMGUR("Imgur"),
    POSTIMAGES("Postimages"),
    IMGBB("ImgBB"),
    IMAGEKIT("ImageKit"),
    FIREBASE_STORAGE("Firebase Storage"),
    SUPABASE_STORAGE("Supabase Storage"),
    GITHUB_RAW("GitHub"),
    GITLAB_OR_CODEBERG("Git Forge"),
    CUSTOM_HTTPS("Direct HTTPS"),
    INVALID("Invalid URL")
}

data class ImageValidationResult(
    val isValid: Boolean,
    val normalizedUrl: String,
    val hostKind: ImageHostKind,
    val hostLabel: String = hostKind.displayName,
    val warningMessage: String? = null,
    val errorMessage: String? = null
)

/**
 * Validates, normalizes, and identifies developer-provided image URLs across
 * Cloudinary, Imgur, Postimages, ImgBB, ImageKit, Firebase Storage, Supabase Storage,
 * GitHub/GitLab/Codeberg, and developer websites, plus optional unsigned upload.
 */
object ImageHostValidator {

    private val allowedExtensions = setOf("jpg", "jpeg", "png", "webp")
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val uploadClient by lazy {
        HttpClient {
            install(HttpTimeout) {
                requestTimeoutMillis = 25_000
                connectTimeoutMillis = 12_000
            }
        }
    }

    fun normalizeUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return ""

        // Convert GitHub blob URLs to direct raw URLs
        var normalized = if (trimmed.contains("github.com") && trimmed.contains("/blob/")) {
            trimmed.replace("github.com", "raw.githubusercontent.com").replace("/blob/", "/")
        } else {
            trimmed
        }

        // Convert GitLab blob URLs to raw
        if ((normalized.contains("gitlab.") || normalized.contains("/-/blob/")) && normalized.contains("/-/blob/")) {
            normalized = normalized.replace("/-/blob/", "/-/raw/")
        }

        // Normalize bare imgur page links (e.g. https://imgur.com/abc123 -> https://i.imgur.com/abc123.png)
        val imgurMatch = Regex("^https?://(?:www\\.)?imgur\\.com/([A-Za-z0-9]{5,12})$").find(normalized)
        if (imgurMatch != null) {
            normalized = "https://i.imgur.com/${imgurMatch.groupValues[1]}.png"
        }

        // Dropbox share links -> direct render
        if (normalized.contains("dropbox.com") && normalized.contains("dl=0")) {
            normalized = normalized.replace("dl=0", "raw=1")
        }

        return normalized
    }

    fun validate(rawUrl: String): ImageValidationResult {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) {
            return ImageValidationResult(
                isValid = false,
                normalizedUrl = "",
                hostKind = ImageHostKind.INVALID,
                errorMessage = "Enter an HTTPS image URL."
            )
        }

        val normalized = normalizeUrl(trimmed)
        val parsed = runCatching { URI(normalized) }.getOrNull()
        val scheme = parsed?.scheme?.lowercase() ?: ""
        val host = parsed?.host?.lowercase() ?: ""

        if (scheme != "https" && scheme != "http") {
            return ImageValidationResult(
                isValid = false,
                normalizedUrl = normalized,
                hostKind = ImageHostKind.INVALID,
                errorMessage = "Image URL must start with https://"
            )
        }
        if (host.isBlank() || !host.contains(".")) {
            return ImageValidationResult(
                isValid = false,
                normalizedUrl = normalized,
                hostKind = ImageHostKind.INVALID,
                errorMessage = "Invalid domain name."
            )
        }

        val hostKind = classifyHost(host, normalized)
        val path = (parsed?.path ?: "").lowercase()
        val ext = path.substringAfterLast('/', "").substringAfterLast('.', "")
        val hasKnownExtension = ext in allowedExtensions

        var warning: String? = null
        var error: String? = null

        if (scheme == "http") {
            warning = "Insecure http:// may fail on Android 9+. Prefer https://"
        }

        // Catch HTML landing pages instead of direct CDN image assets
        when {
            host == "ibb.co" -> {
                warning = "Use the direct image URL (i.ibb.co/...) rather than the HTML viewer link."
            }
            host == "postimg.cc" || host == "postimages.org" -> {
                warning = "Use the Direct Link (i.postimg.cc/...) so hotlinking loads reliably."
            }
            host == "imgur.com" && (path.startsWith("/a/") || path.startsWith("/gallery/")) -> {
                error = "Imgur album/gallery URLs are HTML pages. Paste a direct i.imgur.com image link."
            }
            ext.isNotBlank() && ext !in allowedExtensions && hostKind == ImageHostKind.CUSTOM_HTTPS -> {
                warning = "Extension .$ext detected. Recommended formats: JPG, JPEG, PNG, WebP."
            }
            !hasKnownExtension && !isDynamicCdnUrl(hostKind, path, normalized) -> {
                warning = "No .png/.jpg/.webp extension detected — ensure this URL returns raw image bytes."
            }
        }

        return ImageValidationResult(
            isValid = error == null,
            normalizedUrl = normalized,
            hostKind = if (error != null) ImageHostKind.INVALID else hostKind,
            hostLabel = hostKind.displayName,
            warningMessage = warning,
            errorMessage = error
        )
    }

    private fun classifyHost(host: String, fullUrl: String): ImageHostKind = when {
        host.contains("cloudinary.com") -> ImageHostKind.CLOUDINARY
        host == "i.imgur.com" || host.endsWith(".imgur.com") || host == "imgur.com" -> ImageHostKind.IMGUR
        host.contains("postimg.cc") || host.contains("postimages.org") -> ImageHostKind.POSTIMAGES
        host.contains("ibb.co") -> ImageHostKind.IMGBB
        host.contains("imagekit.io") -> ImageHostKind.IMAGEKIT
        host.contains("firebasestorage.googleapis.com") || host.contains("firebasestorage.app") -> ImageHostKind.FIREBASE_STORAGE
        host.contains("supabase.co") && fullUrl.contains("/storage/", ignoreCase = true) -> ImageHostKind.SUPABASE_STORAGE
        host == "raw.githubusercontent.com" || host == "github.com" || host.contains("githubusercontent.com") -> ImageHostKind.GITHUB_RAW
        host.contains("gitlab") || host.contains("codeberg.org") -> ImageHostKind.GITLAB_OR_CODEBERG
        else -> ImageHostKind.CUSTOM_HTTPS
    }

    private fun isDynamicCdnUrl(kind: ImageHostKind, path: String, fullUrl: String): Boolean {
        return when (kind) {
            ImageHostKind.CLOUDINARY -> path.contains("/image/upload") || path.contains("/image/fetch")
            ImageHostKind.IMAGEKIT -> true
            ImageHostKind.FIREBASE_STORAGE -> fullUrl.contains("alt=media", ignoreCase = true)
            ImageHostKind.SUPABASE_STORAGE -> path.contains("/object/public/")
            ImageHostKind.GITHUB_RAW -> fullUrl.endsWith(".png", ignoreCase = true) || path.count { it == '/' } == 1
            else -> false
        }
    }

    fun hasConfiguredUploadProvider(context: Context): Boolean {
        val imgbb = StorePreferences.getImgBbKey(context)
        val cloud = StorePreferences.getCloudinaryCloud(context)
        val preset = StorePreferences.getCloudinaryPreset(context)
        return imgbb.isNotBlank() || (cloud.isNotBlank() && preset.isNotBlank())
    }

    suspend fun uploadImageUri(context: Context, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        val bytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull() ?: return@withContext Result.failure(IllegalStateException("Could not read selected image."))

        if (bytes.size > 12 * 1024 * 1024) {
            return@withContext Result.failure(IllegalArgumentException("Image exceeds 12 MB limit."))
        }

        val cloud = StorePreferences.getCloudinaryCloud(context)
        val preset = StorePreferences.getCloudinaryPreset(context)
        val imgbbKey = StorePreferences.getImgBbKey(context)

        if (cloud.isNotBlank() && preset.isNotBlank()) {
            return@withContext uploadToCloudinary(cloud, preset, bytes)
        }
        if (imgbbKey.isNotBlank()) {
            return@withContext uploadToImgBb(imgbbKey, bytes)
        }
        Result.failure(IllegalStateException("Configure an ImgBB API key or Cloudinary unsigned preset first."))
    }

    private suspend fun uploadToCloudinary(cloudName: String, uploadPreset: String, bytes: ByteArray): Result<String> {
        return runCatching {
            val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            val dataUri = "data:image/png;base64,$base64"
            val response = uploadClient.submitForm(
                url = "https://api.cloudinary.com/v1_1/$cloudName/image/upload",
                formParameters = parameters {
                    append("file", dataUri)
                    append("upload_preset", uploadPreset)
                }
            )
            val body = response.bodyAsText()
            if (response.status != HttpStatusCode.OK) {
                error("Cloudinary upload failed (${response.status.value})")
            }
            val parsed = json.parseToJsonElement(body).jsonObject
            parsed["secure_url"]?.jsonPrimitive?.content
                ?: parsed["url"]?.jsonPrimitive?.content
                ?: error("Cloudinary response missing image URL")
        }
    }

    private suspend fun uploadToImgBb(apiKey: String, bytes: ByteArray): Result<String> {
        return runCatching {
            val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            val response = uploadClient.submitForm(
                url = "https://api.imgbb.com/1/upload?key=$apiKey",
                formParameters = parameters {
                    append("image", base64)
                }
            )
            val body = response.bodyAsText()
            if (response.status != HttpStatusCode.OK) {
                error("ImgBB upload failed (${response.status.value})")
            }
            val root = json.parseToJsonElement(body).jsonObject
            val data = root["data"]?.jsonObject
            data?.get("url")?.jsonPrimitive?.content
                ?: data?.get("display_url")?.jsonPrimitive?.content
                ?: error("ImgBB response missing image URL")
        }
    }
}
