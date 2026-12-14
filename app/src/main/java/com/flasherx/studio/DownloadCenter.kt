package com.flasherx.studio

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class DownloadSource(
    val title: String,
    val category: String,
    val description: String,
    val url: String
)

@Composable
internal fun DownloadCenter(context: Context) {
    var codename by remember { mutableStateOf("boston") }
    var search by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("All") }
    val categories = listOf("All", "ROMs", "Recoveries", "Boot images", "Factory firmware", "Tools")
    val sources = listOf(
        DownloadSource("LineageOS Downloads", "ROMs", "Official LineageOS download portal. Select the exact device before downloading.", "https://download.lineageos.org/"),
        DownloadSource("LineageOS Device Wiki", "ROMs", "Device support pages, installation instructions and firmware requirements.", "https://wiki.lineageos.org/devices/"),
        DownloadSource("Google Factory Images", "Factory firmware", "Official Pixel factory images. These are device-specific and may erase user data.", "https://developers.google.com/android/images"),
        DownloadSource("Google Full OTA Images", "Factory firmware", "Official Pixel OTA packages and build information.", "https://developers.google.com/android/ota"),
        DownloadSource("TWRP Device Catalog", "Recoveries", "Team Win device pages and supported recovery downloads.", "https://twrp.me/Devices/"),
        DownloadSource("OrangeFox Recovery", "Recoveries", "Official OrangeFox download portal. Confirm exact device and maintainer build.", "https://orangefox.download/"),
        DownloadSource("SHRP Recovery", "Recoveries", "SkyHawk Recovery project information and supported builds.", "https://shrp.github.io/"),
        DownloadSource("Motorola Rescue and Smart Assistant", "Factory firmware", "Motorola's official device rescue and software recovery resource.", "https://en-us.support.motorola.com/app/rsa"),
        DownloadSource("Android Platform Tools", "Tools", "Official ADB and Fastboot tools from Android Developers.", "https://developer.android.com/tools/releases/platform-tools"),
        DownloadSource("Android Flash Tool", "Tools", "Google's browser-based flashing tool for supported Pixel devices.", "https://flash.android.com/"),
        DownloadSource("Magisk Releases", "Boot images", "Official Magisk releases. Boot and init_boot patching must match exact firmware.", "https://github.com/topjohnwu/Magisk/releases"),
        DownloadSource("AOSP Build Information", "Boot images", "Android Open Source Project build and image documentation.", "https://source.android.com/docs/setup/about/build-numbers")
    )
    val filtered = sources.filter {
        (category == "All" || it.category == category) &&
            (search.isBlank() || (it.title + " " + it.description).contains(search, ignoreCase = true))
    }
    Column(
        Modifier.fillMaxWidth().background(Color(0xFF171B22), RoundedCornerShape(18.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("DOWNLOADS & FIRMWARE CENTER", color = Color(0xFF279BE8), fontSize = 12.sp)
        Text("Find ROMs, recoveries, boot images, factory firmware and servicing tools from vendor or maintainer sources.", color = Color(0xFFA7B0BC), fontSize = 12.sp)
        Text("HOW TO USE THIS PAGE", color = Color(0xFF279BE8), fontSize = 11.sp)
        Text("1. Enter the exact device codename. 2. Pick a file category. 3. Open a source and confirm the maintainer's device instructions. 4. Check the file checksum and firmware requirements before installing.", color = Color(0xFFA7B0BC), fontSize = 11.sp)
        OutlinedTextField(codename, { codename = it }, label = { Text("Device codename (boston, bluejay, etc.)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(search, { search = it }, label = { Text("Search source names or descriptions") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Text("CATEGORIES", color = Color(0xFF31D7FF), fontSize = 11.sp)
        categories.chunked(3).forEach { group ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                group.forEach { item ->
                    FilterChip(selected = category == item, onClick = { category = item }, label = { Text(item, fontSize = 9.sp) })
                }
            }
        }
        Button(
            onClick = {
                val term = when (category) {
                    "ROMs" -> "Android ROM"
                    "Recoveries" -> "custom recovery"
                    "Boot images" -> "boot init_boot vendor_boot image"
                    "Factory firmware" -> "factory firmware stock firmware"
                    "Tools" -> "Android platform tools"
                    else -> "Android ROM recovery firmware"
                }
                val query = Uri.encode(codename.trim() + " " + term)
                openExternal(context, "https://github.com/search?q=" + query + "&type=repositories")
            },
            enabled = codename.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) { Text("SEARCH GITHUB FOR THIS DEVICE") }
        Text(filtered.size.toString() + " SOURCE DIRECTORIES", color = Color(0xFF31D7FF), fontSize = 11.sp)
        filtered.forEach { source ->
            Column(
                Modifier.fillMaxWidth().background(Color(0xFF202833), RoundedCornerShape(12.dp)).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(source.title, modifier = Modifier.weight(1f), color = Color.White)
                    Text(source.category.uppercase(), color = Color(0xFF31D7FF), fontSize = 8.sp)
                }
                Text(source.description, color = Color(0xFF9AABC2), fontSize = 11.sp)
                TextButton(onClick = { openExternal(context, source.url) }) { Text("OPEN WEBSITE") }
            }
        }
        Text(
            "These are source directories, not a claim that every build supports your device. Confirm exact codename, Android base, firmware, partition layout, maintainer and checksum before downloading or flashing. DroidForge does not host or mirror firmware files.",
            color = Color(0xFFFFC46B), fontSize = 11.sp
        )
    }
}

private fun openExternal(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}
