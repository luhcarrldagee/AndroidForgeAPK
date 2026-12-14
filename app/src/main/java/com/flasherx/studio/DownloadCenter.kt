package com.flasherx.studio

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

private data class FirmwareAsset(
    val name: String,
    val url: String,
    val size: Long,
    val digest: String?
)
private data class FirmwareRelease(
    val repository: String,
    val description: String,
    val tag: String,
    val published: String,
    val url: String,
    val assets: List<FirmwareAsset>
)

@Composable
internal fun DownloadCenter(context: Context) {
    var codename by remember { mutableStateOf("boston") }
    var category by remember { mutableStateOf("ROMs") }
    var releases by remember { mutableStateOf<List<FirmwareRelease>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Search GitHub releases for this device. Results are candidates until you verify the maintainer's compatibility notes.") }
    var queryNote by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val categories = listOf("ROMs", "Recoveries", "Boot images", "Factory firmware", "Tools")

    fun searchReleases() {
        val device = codename.trim().lowercase(Locale.ROOT)
        if (!device.matches(Regex("[a-z0-9_-]{2,40}"))) {
            status = "Enter a valid device codename using letters, numbers, hyphens or underscores."
            return
        }
        loading = true
        releases = emptyList()
        status = "Searching GitHub repositories and published releases…"
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) { findReleases(device, category) }
                releases = result
                status = if (result.isEmpty()) {
                    "No public releases with downloadable assets were found for this search. Try another category or check the maintainer links below."
                } else {
                    "Found ${result.size} release candidates. Review each device target, Android base, firmware requirement and checksum before downloading."
                }
            } catch (e: Exception) {
                status = "Catalog search failed: ${e.message ?: "network error"}. Check internet access and try again later."
            } finally {
                loading = false
            }
        }
    }

    Column(
        Modifier.fillMaxWidth().background(Color(0xFF171B22), RoundedCornerShape(18.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("DOWNLOADS & FIRMWARE CENTER", color = Color(0xFF31D7FF), fontSize = 13.sp)
        Text("Live public GitHub release search • direct asset downloads • saved to Android Downloads", color = Color(0xFFA7B0BC), fontSize = 11.sp)
        OutlinedTextField(
            value = codename, onValueChange = { codename = it },
            label = { Text("Exact device codename") },
            supportingText = { Text("Examples: boston (Moto G Stylus 5G 2024), bluejay (Pixel 6a)") },
            modifier = Modifier.fillMaxWidth(), singleLine = true
        )
        Text("FILE TYPE", color = Color(0xFF31D7FF), fontSize = 10.sp)
        categories.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                row.forEach { value ->
                    FilterChip(selected = category == value, onClick = { category = value }, label = { Text(value, fontSize = 10.sp) })
                }
            }
        }
        Button(onClick = { searchReleases() }, enabled = !loading && codename.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
            Text(if (loading) "SEARCHING RELEASES…" else "SEARCH DEVICE RELEASES")
        }
        Text(status, color = if (status.startsWith("Catalog search failed")) Color(0xFFFFC46B) else Color(0xFFA7B0BC), fontSize = 11.sp)
        if (releases.isNotEmpty()) {
            Text("${releases.size} RELEASE CANDIDATES", color = Color(0xFF31D7FF), fontSize = 11.sp)
            releases.forEach { release ->
                Column(
                    Modifier.fillMaxWidth().background(Color(0xFF202833), RoundedCornerShape(12.dp)).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(release.repository, color = Color.White, fontSize = 13.sp)
                    Text("${release.tag} • ${release.published.ifBlank { "publication date unavailable" }}", color = Color(0xFF31D7FF), fontSize = 10.sp)
                    if (release.description.isNotBlank()) Text(release.description, color = Color(0xFFA7B0BC), fontSize = 11.sp)
                    Text("Maintainer release page: ${release.url}", color = Color(0xFF9AABC2), fontSize = 9.sp)
                    if (release.assets.isEmpty()) {
                        Text("No downloadable assets attached to this release.", color = Color(0xFFFFC46B), fontSize = 10.sp)
                    }
                    release.assets.forEach { asset ->
                        Divider(color = Color(0xFF35404D))
                        Text(asset.name, color = Color.White, fontSize = 11.sp)
                        Text(formatBytes(asset.size), color = Color(0xFFA7B0BC), fontSize = 10.sp)
                        Text("SHA-256: ${asset.digest ?: "Not published by GitHub for this asset"}", color = Color(0xFFA7B0BC), fontSize = 9.sp)
                        Button(
                            onClick = {
                                val queued = enqueueDownload(context, asset)
                                status = if (queued) "Download queued: ${asset.name}. Check Android notifications or Downloads." else "Could not queue this download. Check the asset URL and available storage."
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("DOWNLOAD FILE") }
                    }
                    TextButton(onClick = { openExternal(context, release.url) }) { Text("OPEN MAINTAINER RELEASE NOTES") }
                }
            }
        }
        Divider(color = Color(0xFF35404D))
        Text("TRUSTED PROJECT DIRECTORIES", color = Color(0xFF31D7FF), fontSize = 11.sp)
        val links = listOf(
            "LineageOS downloads" to "https://download.lineageos.org/",
            "TWRP devices" to "https://twrp.me/Devices/",
            "OrangeFox" to "https://orangefox.download/",
            "SHRP" to "https://shrp.github.io/",
            "Motorola Rescue Assistant" to "https://en-us.support.motorola.com/app/rsa",
            "Google factory images" to "https://developers.google.com/android/images",
            "Google full OTA images" to "https://developers.google.com/android/ota",
            "Android Platform Tools" to "https://developer.android.com/tools/releases/platform-tools",
            "Magisk releases" to "https://github.com/topjohnwu/Magisk/releases"
        )
        links.forEach { (label, url) -> TextButton(onClick = { openExternal(context, url) }) { Text(label) } }
        Text(
            "Safety: GitHub search results are not proof of device support. Verify exact codename, model, Android version, firmware base, partition layout and maintainer instructions. SHA-256 is an integrity check, not proof of authenticity. DroidForge never flashes a downloaded file automatically.",
            color = Color(0xFFFFC46B), fontSize = 10.sp
        )
    }
}

private fun findReleases(device: String, category: String): List<FirmwareRelease> {
    val terms = when (category) {
        "ROMs" -> "android rom"
        "Recoveries" -> "android recovery"
        "Boot images" -> "boot image firmware"
        "Factory firmware" -> "stock firmware factory image"
        else -> "android platform tools"
    }
    val query = URLEncoder.encode("$device $terms", "UTF-8")
    val search = getJson("https://api.github.com/search/repositories?q=$query&sort=updated&order=desc&per_page=8")
    val repos = search.optJSONArray("items") ?: JSONArray()
    val output = mutableListOf<FirmwareRelease>()
    for (i in 0 until repos.length()) {
        val repo = repos.optJSONObject(i) ?: continue
        val fullName = repo.optString("full_name")
        if (fullName.isBlank()) continue
        val releaseArray = try {
            getArray("https://api.github.com/repos/$fullName/releases?per_page=1")
        } catch (_: Exception) { continue }
        if (releaseArray.length() == 0) continue
        val release = releaseArray.optJSONObject(0) ?: continue
        val assetsJson = release.optJSONArray("assets") ?: JSONArray()
        val assets = mutableListOf<FirmwareAsset>()
        for (j in 0 until assetsJson.length()) {
            val asset = assetsJson.optJSONObject(j) ?: continue
            val downloadUrl = asset.optString("browser_download_url")
            if (!downloadUrl.startsWith("https://")) continue
            val digest = asset.optString("digest").takeIf { it.startsWith("sha256:") }
            assets.add(FirmwareAsset(
                asset.optString("name", "download.bin"),
                downloadUrl,
                asset.optLong("size", 0L),
                digest
            ))
        }
        output.add(FirmwareRelease(
            fullName,
            repo.optString("description"),
            release.optString("tag_name", "untagged"),
            release.optString("published_at").take(10),
            release.optString("html_url", "https://github.com/$fullName/releases"),
            assets
        ))
    }
    return output
}

private fun getJson(url: String): JSONObject {
    val connection = (URL(url).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 12000
        readTimeout = 15000
        setRequestProperty("Accept", "application/vnd.github+json")
        setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
        setRequestProperty("User-Agent", "DroidForge-Beta-Android")
    }
    try {
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val body = stream.bufferedReader().use { it.readText() }
        if (code !in 200..299) {
            val detail = runCatching { JSONObject(body).optString("message") }.getOrNull().orEmpty()
            throw IllegalStateException("GitHub API HTTP $code ${detail.ifBlank { body.take(160) }}")
        }
        return JSONObject(body)
    } finally { connection.disconnect() }
}

private fun getArray(url: String): JSONArray {
    val connection = (URL(url).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 12000
        readTimeout = 15000
        setRequestProperty("Accept", "application/vnd.github+json")
        setRequestProperty("User-Agent", "DroidForge-Beta-Android")
    }
    try {
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val body = stream.bufferedReader().use { it.readText() }
        if (code !in 200..299) throw IllegalStateException("GitHub release API HTTP $code")
        return JSONArray(body)
    } finally { connection.disconnect() }
}

private fun enqueueDownload(context: Context, asset: FirmwareAsset): Boolean = runCatching {
    val uri = Uri.parse(asset.url)
    require(uri.scheme == "https")
    val safeName = asset.name.substringAfterLast('/').replace(Regex("[^A-Za-z0-9._-]"), "_").take(140)
    val request = DownloadManager.Request(uri)
        .setTitle(safeName)
        .setDescription("DroidForge firmware download • verify compatibility and checksum before use")
        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
        .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "DroidForge/$safeName")
        .setAllowedOverMetered(true)
        .setAllowedOverRoaming(false)
    val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
    manager.enqueue(request)
    true
}.getOrDefault(false)

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "Size not reported"
    val mb = bytes / (1024.0 * 1024.0)
    return String.format(Locale.US, "%.1f MB", mb)
}

private fun openExternal(context: Context, url: String) {
    runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(url))) }
}
