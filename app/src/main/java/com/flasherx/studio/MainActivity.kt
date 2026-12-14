package com.flasherx.studio

import android.content.Context
import android.app.PendingIntent
import android.content.Intent
import android.hardware.usb.UsbManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flyfishxu.kadb.Kadb
import com.flyfishxu.kadb.usb.KadbUsb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.security.MessageDigest

private val Ink = Color(0xFF090B0F)
private val Panel = Color(0xFF171B22)
private val Cyan = Color(0xFF279BE8)
private val Violet = Color(0xFF73849A)
private val Muted = Color(0xFFA7B0BC)
private val DividerTone = Color(0xFF303844)

class MainActivity : ComponentActivity() {
 override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { FlasherXApp(this) } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FlasherXApp(context: Context) {
 val scope = rememberCoroutineScope()
 val usbManager = remember { context.getSystemService(UsbManager::class.java) }
 var tab by remember { mutableStateOf("Overview") }
 var status by remember { mutableStateOf("No device connected") }
 var adbConnectionMode by remember { mutableStateOf("None") }
 var deviceName by remember { mutableStateOf("Waiting for device") }
 var log by remember { mutableStateOf("DroidForge Beta ready.\n") }
 var busy by remember { mutableStateOf(false) }
 var terminalCommand by remember { mutableStateOf("") }
 var partitions by remember { mutableStateOf(listOf<Pair<String,String>>()) }
 var selectedPartition by remember { mutableStateOf<Pair<String,String>?>(null) }
 var host by remember { mutableStateOf("") }
 var port by remember { mutableStateOf("5555") }
 var pairPort by remember { mutableStateOf("") }
 var pairCode by remember { mutableStateOf("") }
 var fileUri by remember { mutableStateOf<Uri?>(null) }
 var fileName by remember { mutableStateOf("No file selected") }
 var confirmAction by remember { mutableStateOf<String?>(null) }
 fun append(message: String) { log += "$message\n" }
 var moduleOutput by remember { mutableStateOf("") }
 suspend fun runUsbShell(command: String): String {
  if (adbConnectionMode == "Wireless") {
   if (host.isBlank()) throw IllegalStateException("Wireless ADB is marked connected, but its IP address is missing. Reconnect from the Connect tab.")
   return withContext(Dispatchers.IO) { Kadb.create(host.trim(), port.toIntOrNull() ?: 5555).use { it.shell(command).output.trim() } }
  }
  val dev = withContext(Dispatchers.IO) { KadbUsb.devices(usbManager).firstOrNull() }
   ?: throw IllegalStateException("No USB ADB device detected. Connect and authorize the target first.")
  if (!usbManager.hasPermission(dev)) throw IllegalStateException("USB permission is missing. Open Connect and approve the USB permission prompt.")
  return withContext(Dispatchers.IO) { KadbUsb.create(context, dev).use { it.shell(command).output.trim() } }
 }


 // Automatically watch for a phone entering USB Fastboot while the Connect tab is open.
 LaunchedEffect(tab) {
  if (tab == "Connect") {
   var permissionRequestedFor: String? = null
   var lastFailureFor: String? = null
   while (true) {
    try {
     val device = withContext(Dispatchers.IO) { FastbootUsb.attachedDevices(usbManager).firstOrNull() }
     if (device == null) {
      permissionRequestedFor = null
      lastFailureFor = null
      if (!busy && status.startsWith("Connected • USB FASTBOOT")) status = "Waiting for Fastboot device"
     } else {
      val key = "${device.deviceName}:${device.vendorId}:${device.productId}"
      if (usbManager.hasPermission(device)) {
       permissionRequestedFor = null
       if (!busy && status != "Connected • USB FASTBOOT") {
        try {
         val result = withContext(Dispatchers.IO) { FastbootUsb.handshake(usbManager, device) }
         deviceName = result.product
         status = "Connected • USB FASTBOOT"
         append("Auto-connected Fastboot device: " + result.product)
         append("Bootloader version: " + result.version)
         lastFailureFor = null
        } catch (e: Exception) {
         status = "Fastboot device detected; handshake failed"
         if (lastFailureFor != key) {
          append("Fastboot auto-connect: " + e.message)
          lastFailureFor = key
         }
        }
       }
      } else if (permissionRequestedFor != key) {
       val pi = PendingIntent.getBroadcast(
        context, 45,
        Intent(context, UsbPermissionReceiver::class.java).setAction("com.flasherx.studio.FASTBOOT_USB_PERMISSION"),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
       )
       FastbootUsb.requestPermission(usbManager, device, pi)
       permissionRequestedFor = key
       status = "Fastboot detected • waiting for USB permission"
       append("Fastboot device detected. Approve the Android USB permission dialog; connection will continue automatically.")
      }
     }
    } catch (e: Exception) {
     if (!busy) status = "Fastboot auto-detect: " + (e.message ?: "USB scan error")
    }
    delay(1200)
   }
  }
 }
 val modules = listOf(
  "Device Intelligence Scanner" to "Identify model, codename, Android build and hardware",
  "System Health Monitor" to "Inspect battery, memory, storage and thermal readings",
  "Partition Explorer" to "Browse partition names, paths and backup readiness",
  "Compatibility Intelligence" to "Match builds against device and firmware requirements",
  "Boot Image Studio" to "Inspect boot, init_boot and vendor_boot images",
  "Smart Flash Engine" to "Guided flashing workflow with preflight safety checks",
  "Backup Vault" to "Organize partition backup and restore records",
  "Command Terminal" to "Run authorized ADB shell commands",
  "ROM Comparison" to "Compare Android versions, builds and maintainers",
  "Recovery Finder" to "Browse recovery builds by device codename",
  "Update Watcher" to "Track catalog releases and compatible updates",
  "Developer Marketplace" to "Discover ROM and recovery maintainers",
  "Rescue Center" to "Device-specific recovery and bootloop guidance",
  "Slot Manager" to "Inspect active A/B slot and slot metadata",
  "Log Analyzer" to "Review connection, shell and install logs",
  "Driver Assistant" to "Troubleshoot USB host and device authorization",
  "Device History" to "Review recently connected device profiles",
  "Build Verification" to "Check package metadata and file integrity",
  "Developer Profiles" to "View maintainer identity and published builds",
  "Community Support" to "Find device-specific help and documentation"
 )
 val moduleDetails = mapOf(
  "Device Intelligence Scanner" to "Live hardware and build inspection is available after connecting through ADB. Fastboot identity is read separately from the bootloader.",
  "System Health Monitor" to "Battery, memory, storage and thermal readings require an authorized ADB connection. Some values are restricted by Android or the device vendor.",
  "Partition Explorer" to "The current partition screen can enumerate by-name partitions on supported devices. Raw image backup requires root and sufficient storage.",
  "Compatibility Intelligence" to "Compatibility must be established using exact device codename, Android base, firmware, partition layout and maintainer requirements. No unverified build is marked compatible.",
  "Boot Image Studio" to "Choose a boot image to begin metadata inspection. Unpacking and repacking are separate operations and require format-specific validation.",
  "Smart Flash Engine" to "Preflight and review screens are being established. Flash execution remains locked until transport and device-specific partition validation pass.",
  "Backup Vault" to "Backup records will include device identity, partition, timestamp, image size and SHA-256. Existing backup commands require root and manual verification.",
  "Command Terminal" to "The existing terminal runs authorized USB ADB shell commands. Fastboot commands use a separate bootloader transport.",
  "ROM Comparison" to "Catalog comparisons will show Android base, build date, security patch, maintainer, firmware requirements and known issues.",
  "Recovery Finder" to "Recovery entries will be indexed by exact device codename, Android base, partition type and maintainer source.",
  "Update Watcher" to "Release monitoring requires a connected catalog service. This build does not yet claim live update notifications.",
  "Developer Marketplace" to "Developer submissions will require source links, checksums, device targets and moderation before public listing.",
  "Rescue Center" to "Provides guided, device-specific recovery procedures. It will not issue destructive commands automatically.",
  "Slot Manager" to "A/B slot state can be queried on supported devices. Slot switching is a high-risk operation and remains review-gated.",
  "Log Analyzer" to "Connection and command output is shown in the activity log. Structured recovery and install-log parsing is planned for the next integration step.",
  "Driver Assistant" to "Android USB host devices generally use system USB host support. This assistant helps diagnose cable, OTG, permission and interface problems.",
  "Device History" to "Saved device profiles and local history storage are planned; this screen is currently a workspace preview.",
  "Build Verification" to "A release is not considered verified until its checksum, source, target device and maintainer metadata are checked.",
  "Developer Profiles" to "Maintainer profiles will include verified identity status, supported devices, release history and source links.",
  "Community Support" to "Community discussions and support links will be connected after the catalog service is configured."
 )
 val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
  fileUri = uri; fileName = uri?.lastPathSegment ?: "No file selected"; if (uri != null) log += "Selected: $fileName\n"
 }
 MaterialTheme(colorScheme = darkColorScheme(primary = Cyan, secondary = Violet, background = Ink, surface = Panel, onBackground = Color(0xFFE9EDF2), onSurface = Color(0xFFE9EDF2), outline = DividerTone)) {
  Scaffold(containerColor = Ink, topBar = { TopAppBar(title = { Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(38.dp).background(Color(0xFF202833), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) { Text("DF", color = Cyan, fontWeight = FontWeight.Black, fontSize = 17.sp) }; Spacer(Modifier.width(10.dp)); Column { Text("DroidForge Beta", fontWeight = FontWeight.Bold, letterSpacing = 0.2.sp); Text("ANDROID DEVICE TOOLKIT", color = Muted, fontSize = 9.sp, letterSpacing = 1.2.sp) } } }, colors = TopAppBarDefaults.topAppBarColors(containerColor = Ink)) }) { padding ->
   LazyColumn(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 28.dp)) {
    item {
     Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(18.dp)).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
      Column(Modifier.weight(1f)) { Text("CONNECTED DEVICE", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp); Text(deviceName, fontSize = 20.sp, fontWeight = FontWeight.Bold); Text(status, color = Muted, fontSize = 12.sp) }
      Icon(Icons.Default.Smartphone, null, tint = Cyan, modifier = Modifier.size(34.dp))
     }
    }
    item { Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("Overview","Connect","Downloads","Flash","Sideload","Tools","Terminal","Partitions").forEach { FilterChip(selected = tab == it, onClick = { tab = it }, label = { Text(it, fontSize = 10.sp) }) } } }
    when(tab) {
     "Overview" -> {
      item { Section("START HERE", "Follow these steps to use DroidForge safely") }
      item { CardBox {
       Text("YOUR DEVICE WORKFLOW", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
       Text("1  CONNECT  •  Link your phone by USB ADB, wireless ADB, or USB Fastboot.", color = Color(0xFFE9EDF2), fontSize = 12.sp)
       Text("2  IDENTIFY  •  Read the exact model, codename, Android version and active slot.", color = Muted, fontSize = 12.sp)
       Text("3  FIND FILES  •  Open trusted ROM, recovery or firmware sources for that device.", color = Muted, fontSize = 12.sp)
       Text("4  CHECK FIRST  •  Verify the source, device match and SHA-256 before any install.", color = Muted, fontSize = 12.sp)
       Text("DroidForge currently provides device scans, source links and review screens. Flashing and recovery transfer are not enabled in this beta.", color = Color(0xFFFFC46B), fontSize = 11.sp)
      } }
      item { Section("CONNECTION TYPES", "Choose the connection that matches your phone's screen") }
      item { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Metric("ADB", "Android running • USB / Wi-Fi", Modifier.weight(1f)); Metric("FASTBOOT", "Bootloader screen • USB OTG", Modifier.weight(1f)) } }
      item { Action("Connect device", "Step 1 • Choose USB, wireless ADB or bootloader Fastboot", Icons.Default.Usb) { tab = "Connect" } }
      item { Action("Downloads & Firmware", "Step 2 • Open official and maintainer download sources", Icons.Default.Download) { tab = "Downloads" } }
      item { Action("Flash image", "Review image and target details • flashing is not enabled yet", Icons.Default.Memory) { tab = "Flash" } }
      item { Action("ADB sideload", "Review a recovery ZIP • package transfer is not enabled yet", Icons.Default.SystemUpdate) { tab = "Sideload" } }
      item { Section("ACTIVITY LOG", "Plain record of scans, connections and actions performed") }
      item { LogPanel(log) }
      item { Section("ALL TOOLS", "Tap a panel to see what it does, what it needs and its current beta status") }
      modules.forEach { (name, subtitle) ->
       item { Action(name, subtitle, Icons.Default.Settings) { tab = name } }
      }
      item { CardBox {
       Text("DEVELOPED & OWNED BY", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
       Text("Luhhcarrl2x", color = Cyan, fontSize = 20.sp, fontWeight = FontWeight.Bold)
       Text("DroidForge Beta • Independent Android development", color = Muted, fontSize = 11.sp)
      } }
     }
     "Connect" -> {
      item { Section("DEVICE CONNECTION", "Pick one method below. The instructions explain what to do on both phones.") }
      item { CardBox {
       Text("WHICH CONNECTION SHOULD I USE?", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
       Text("USB ADB: use while Android is running, with USB debugging enabled.", color = Muted, fontSize = 12.sp)
       Text("Wireless ADB: use the IP address and pairing/connect ports shown by Android Wireless debugging.", color = Muted, fontSize = 12.sp)
       Text("USB Fastboot: use when the target phone is on its bootloader / Fastboot screen. USB debugging is not required in this mode.", color = Muted, fontSize = 12.sp)
      } }
      item { CardBox {
       Text("USB ADB • OTG", fontWeight = FontWeight.Bold)
       Text("Step 1: On the target phone open Developer Options and enable USB debugging. Step 2: connect both devices with a data-capable OTG cable. Step 3: approve this app's USB permission and the target's RSA authorization prompt.", color = Muted, fontSize = 12.sp)
       OutlinedButton(onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) }.onFailure { append("Could not open Developer Options: " + it.message) } }, modifier = Modifier.fillMaxWidth()) { Text("OPEN DEVELOPER OPTIONS") }
       Button(onClick = { scope.launch { busy = true; try {
        val devices = withContext(Dispatchers.IO) { KadbUsb.devices(usbManager) }
        val device = devices.firstOrNull()
        if (device == null) { status = "No ADB USB interface found"; append("No ADB interface. Check OTG, cable and USB debugging.") }
        else if (!usbManager.hasPermission(device)) { val pi = PendingIntent.getBroadcast(context, 41, Intent(context, UsbPermissionReceiver::class.java).setAction("com.flasherx.studio.USB_PERMISSION"), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE); usbManager.requestPermission(device, pi); status = "USB permission requested"; append("Approve the Android USB permission dialog, then tap Scan / Connect USB again.") }
        else { val model = withContext(Dispatchers.IO) { KadbUsb.create(context, device).use { it.shell("getprop ro.product.model").output.trim() } }; deviceName = model.ifBlank { "Android device" }; status = "Connected • USB ADB"; adbConnectionMode = "USB"; append("USB ADB connected: $deviceName") }
       } catch(e: Exception) { status = "USB connection error"; append("USB: ${e.message}") }; busy = false } }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "SCANNING…" else "SCAN / CONNECT USB") }
      } }
      item { CardBox {
       Text("FASTBOOT USB • BOOTLOADER MODE", fontWeight = FontWeight.Bold)
       Text("Fastboot is separate from USB debugging. On the target, use Developer Options / ADB to run 'adb reboot bootloader', or use the hardware key combination. The target must show its bootloader screen before connecting.", color = Muted, fontSize = 12.sp)
       Button(onClick = { scope.launch { busy = true; try {
        val device = withContext(Dispatchers.IO) { FastbootUsb.attachedDevices(usbManager).firstOrNull() }
            ?: throw IllegalStateException("No Fastboot USB interface detected. Reboot the target into bootloader / Fastboot mode and reconnect OTG.")
        if (!usbManager.hasPermission(device)) {
         val pi = PendingIntent.getBroadcast(context, 45, Intent(context, UsbPermissionReceiver::class.java).setAction("com.flasherx.studio.FASTBOOT_USB_PERMISSION"), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
         FastbootUsb.requestPermission(usbManager, device, pi)
         append("Fastboot USB permission requested. Approve it, then tap CONNECT FASTBOOT again.")
         status = "Waiting for Fastboot USB permission"
        } else {
         val result = withContext(Dispatchers.IO) { FastbootUsb.handshake(usbManager, device) }
         deviceName = result.product
         status = "Connected • USB FASTBOOT"
         append("Fastboot connected: " + result.product)
         append("Bootloader version: " + result.version)
        }
       } catch(e: Exception) { status = "Fastboot connection failed"; append("Fastboot: " + e.message) }; busy = false } }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "DETECTING FASTBOOT..." else "DETECT / CONNECT FASTBOOT USB") }
       Text("Fastboot connection is verified by a bootloader getvar response. This build supports detection and read-only getvar queries; image flashing is not enabled yet.", color = Color(0xFFFFC46B), fontSize = 11.sp)
      } }
      item { CardBox {
       Text("WIRELESS ADB", fontWeight = FontWeight.Bold)
       OutlinedTextField(host, { host = it }, label = { Text("Device IP address") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
       OutlinedTextField(port, { port = it }, label = { Text("Connect port (often 5555)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
       Button(onClick = { scope.launch { busy = true; try { val model = withContext(Dispatchers.IO) { Kadb.create(host.trim(), port.toInt()).use { it.shell("getprop ro.product.model").output.trim() } }; deviceName = model.ifBlank { host }; status = "Connected • Wireless ADB"; adbConnectionMode = "Wireless"; append("Connected to ${host.trim()}:${port.trim()}") } catch(e: Exception) { status = "Wireless connection failed"; append("Wireless ADB: ${e.message}") }; busy = false } }, enabled = !busy && host.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("CONNECT OVER WI-FI") }
       Divider(color = Color(0xFF29364A))
       Text("ANDROID 11+ PAIRING", color = Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
       OutlinedTextField(pairPort, { pairPort = it }, label = { Text("Pairing port") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
       OutlinedTextField(pairCode, { pairCode = it }, label = { Text("6-digit pairing code") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
       Button(onClick = { scope.launch { busy = true; try { withContext(Dispatchers.IO) { Kadb.pair(host.trim(), pairPort.toInt(), pairCode.trim()) }; append("Pairing complete. Use the Wireless debugging connection port above to connect.") ; status = "Paired • ready to connect" } catch(e: Exception) { append("Pairing failed: ${e.message}") }; busy = false } }, enabled = !busy && host.isNotBlank() && pairPort.isNotBlank() && pairCode.length == 6, modifier = Modifier.fillMaxWidth()) { Text("PAIR DEVICE") }
      } }
     }
     "Downloads" -> {
      item { DownloadCenter(context) }
     }
     "Terminal" -> {
      item { Section("ADB COMMAND TERMINAL", "Manual USB or wireless shell command console") }
      item { CardBox {
       OutlinedTextField(value = terminalCommand, onValueChange = { terminalCommand = it }, label = { Text("ADB shell command") }, placeholder = { Text("getprop ro.product.model") }, modifier = Modifier.fillMaxWidth())
       Button(onClick = { val cmd = terminalCommand.trim(); if (cmd.isNotBlank()) scope.launch { busy = true; try { val out = runUsbShell(cmd.removePrefix("adb shell ").trim()); append("adb shell " + cmd); append(out.ifBlank { "(No output)" }); status = "ADB command completed" } catch (e: Exception) { append("Command failed: " + e.message); status = "ADB command failed" }; busy = false } }, enabled = !busy && terminalCommand.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text(if (busy) "RUNNING..." else "EXECUTE COMMAND") }
       Text("COMMAND MENU", color = Cyan, fontWeight = FontWeight.Bold)
       listOf("Model" to "getprop ro.product.model", "Android version" to "getprop ro.build.version.release", "Serial" to "getprop ro.serialno", "Storage" to "ls -la /sdcard", "Reboot" to "reboot", "Recovery" to "reboot recovery", "Bootloader" to "reboot bootloader").forEach { (label, cmd) -> OutlinedButton(onClick = { terminalCommand = cmd }, modifier = Modifier.fillMaxWidth()) { Text(label + " • " + cmd) } }
       Text("Fastboot uses a separate bootloader USB protocol. ADB shell commands use the currently selected USB or wireless ADB session.", color = Color(0xFFFFC46B), fontSize = 11.sp)
      } }
      item { LogPanel(log) }
     }
     "Partitions" -> {
      item { Section("PARTITION EXPLORER", "View device partitions and create root-level image backups") }
      item { CardBox {
       Text("Partition list", fontWeight = FontWeight.Bold)
       Text("Connect the target with USB ADB. Reading partition names is available on stock devices; creating raw image backups normally requires root access (su).", color = Muted, fontSize = 12.sp)
       Button(onClick = { scope.launch { busy = true; try {
        val raw = runUsbShell("for p in /dev/block/by-name/*; do [ -e \"\$p\" ] && echo \"$(basename \"\$p\")|$(readlink -f \"\$p\")\"; done")
        partitions = raw.lines().mapNotNull { line -> val parts = line.trim().split("|", limit = 2); if (parts.size == 2 && parts[0].matches(Regex("[A-Za-z0-9_.-]+")) && parts[1].startsWith("/dev/block/")) parts[0] to parts[1] else null }.distinctBy { it.first }.sortedBy { it.first }
        append("Partition scan found " + partitions.size + " entries.")
        status = "Partition scan complete"
       } catch (e: Exception) { append("Partition scan failed: " + e.message); status = "Partition scan failed" }; busy = false } }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "SCANNING..." else "VIEW PARTITIONS") }
       if (partitions.isEmpty()) Text("No partitions loaded. Tap View Partitions.", color = Muted, fontSize = 12.sp)
       partitions.forEach { part ->
        Row(Modifier.fillMaxWidth().background(Color(0xFF0A1423), RoundedCornerShape(10.dp)).clickable { selectedPartition = part }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
         Column(Modifier.weight(1f)) { Text(part.first, fontWeight = FontWeight.Bold); Text(part.second, color = Muted, fontSize = 10.sp) }
         RadioButton(selected = selectedPartition == part, onClick = { selectedPartition = part })
        }
       }
       if (selectedPartition != null) {
        Text("Selected: " + selectedPartition!!.first, color = Cyan, fontWeight = FontWeight.Bold)
        Button(onClick = { val part = selectedPartition!!; scope.launch { busy = true; try {
         val safeName = part.first.replace(Regex("[^A-Za-z0-9_.-]"), "_")
         val path = "/sdcard/FlasherXBackups/" + safeName + ".img"
         val command = "su -c \"mkdir -p /sdcard/FlasherXBackups && dd if='" + part.second + "' of='" + path + "' bs=4M\""
         val result = runUsbShell(command)
         append("Backup requested for " + part.first + " → " + path)
         append(result.ifBlank { "No dd output. Verify root permission and check the backup file on the target device." })
         status = "Backup command finished; verify file size"
        } catch (e: Exception) { append("Partition backup failed: " + e.message); status = "Backup failed" }; busy = false } }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "BACKING UP..." else "SAVE PARTITION IMAGE TO DEVICE") }
        Text("Backup destination on the connected Android device: /sdcard/FlasherXBackups/" + selectedPartition!!.first + ".img. Root approval is required. Verify the resulting file exists and has a non-zero size before relying on it.", color = Color(0xFFFFC46B), fontSize = 11.sp)
       }
      } }
     }
     "Flash" -> {
      item { Section("FLASHING REVIEW", "Choose an image and inspect the safety requirements") }
      item { CardBox {
       Text("WHAT THIS SCREEN DOES", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
       Text("This beta lets you select an image and review the target partition. It does not write or flash anything to your phone.", color = Muted, fontSize = 12.sp)
       Text("Before flashing is enabled, the app must verify the exact device codename, image type, partition layout, connection and backup.", color = Color(0xFFFFC46B), fontSize = 11.sp)
      } }
      item { CardBox {
       Text("SELECT IMAGE", fontWeight = FontWeight.Bold); Text(fileName, color = Muted, fontSize = 12.sp)
       OutlinedButton(onClick = { picker.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) { Text("CHOOSE IMAGE / ZIP") }
       Text("Partition targets", color = Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
       listOf("boot","init_boot","vendor_boot","recovery","dtbo","vbmeta","system / vendor (device-dependent)").forEach { Text("• $it", color = Muted, fontSize = 12.sp) }
       Text("Fastboot flashing requires USB OTG and a target in bootloader/fastboot mode. Wireless ADB cannot flash bootloader partitions.", color = Color(0xFFFFC46B), fontSize = 11.sp)
       Button(onClick = { confirmAction = "Flash selected image" }, enabled = fileUri != null, modifier = Modifier.fillMaxWidth()) { Text("REVIEW FLASH OPERATION") }
      } }
      item { Text("Safety status: flashing execution is intentionally disabled in this initial build until Fastboot transport and device-specific partition validation are implemented and hardware-tested.", color = Muted, fontSize = 11.sp) }
     }
     "Sideload" -> {
      item { Section("RECOVERY PACKAGE REVIEW", "Understand the ZIP and prepare a compatible recovery") }
      item { CardBox {
       Text("WHAT IS ADB SIDELOAD?", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
       Text("Sideload sends an update ZIP from this app to a compatible recovery on the connected phone. This beta only lets you select and review the ZIP; it does not transfer or install it yet.", color = Muted, fontSize = 12.sp)
      } }
      item { CardBox {
       Text("RECOVERY UPDATE PACKAGE", fontWeight = FontWeight.Bold); Text(fileName, color = Muted, fontSize = 12.sp)
       OutlinedButton(onClick = { picker.launch(arrayOf("application/zip","application/octet-stream","*/*")) }, modifier = Modifier.fillMaxWidth()) { Text("SELECT ZIP PACKAGE") }
       Text("Boot the target into a compatible recovery and select its ADB Sideload option. Connect by USB.", color = Muted, fontSize = 12.sp)
       Button(onClick = { confirmAction = "Start ADB sideload" }, enabled = fileUri != null, modifier = Modifier.fillMaxWidth()) { Text("REVIEW SIDELOAD") }
      } }
      item { Text("Safety status: the recovery sideload transport is not yet enabled. The app will not claim a package was sent until this protocol is implemented and tested.", color = Color(0xFFFFC46B), fontSize = 11.sp) }
     }
     else -> {
      val description = moduleDetails[tab] ?: "DroidForge module workspace."
      item { Section(tab.uppercase(), "DROIDFORGE BETA • MODULE WORKSPACE") }
      item { CardBox {
       Text("WHAT THIS TOOL DOES", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 11.sp)
       Text(description, color = Color(0xFFE9EDF2), fontSize = 13.sp)
       Text("CURRENT BETA STATUS", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 11.sp)
       Text(when (tab) {
        "Device Intelligence Scanner", "System Health Monitor", "Slot Manager" -> "Live scan available when an authorized ADB connection is active."
        "Partition Explorer", "Backup Vault" -> "Partition listing may be available. Raw backup needs root access and file verification."
        "Boot Image Studio", "Build Verification" -> "File selection and SHA-256 are available. This does not prove compatibility."
        "Command Terminal" -> "Authorized ADB shell only. Commands can change the device; understand each command before running it."
        "Smart Flash Engine" -> "Review-only. Flashing is disabled in this beta."
        "Recovery Finder", "ROM Comparison", "Update Watcher", "Developer Marketplace", "Developer Profiles", "Compatibility Intelligence" -> "Catalog connection is not configured. No listing is being presented as verified."
        else -> "Workspace preview. Some features are not implemented or connected yet."
       }, color = Color(0xFFFFC46B), fontSize = 11.sp)
       Text("DEVICE CONTEXT", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 11.sp)
       Text(deviceName, fontWeight = FontWeight.SemiBold)
       Text(status, color = Muted, fontSize = 11.sp)
       if (tab == "Device Intelligence Scanner" || tab == "System Health Monitor" || tab == "Slot Manager") {
        Button(onClick = { scope.launch {
         busy = true
         moduleOutput = try {
          when (tab) {
           "Device Intelligence Scanner" -> runUsbShell("for p in ro.product.manufacturer ro.product.model ro.product.device ro.product.name ro.build.version.release ro.build.version.sdk ro.build.fingerprint ro.build.version.security_patch ro.bootloader ro.hardware ro.product.cpu.abi ro.boot.slot_suffix; do echo \"\$p: $(getprop \$p)\"; done")
           "System Health Monitor" -> runUsbShell("echo BATTERY; dumpsys battery; echo STORAGE; df -h /data; echo MEMORY; head -n 8 /proc/meminfo; echo THERMAL; dumpsys thermalservice")
           else -> runUsbShell("for p in ro.boot.slot_suffix ro.boot.slot ro.build.ab_update ro.boot.dynamic_partitions ro.virtual_ab.enabled; do echo \"\$p: $(getprop \$p)\"; done")
          }
         } catch (e: Exception) { "Scan failed: " + (e.message ?: "Unknown error") }
         busy = false
        } }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "SCANNING DEVICE..." else "RUN LIVE DEVICE SCAN") }
        Button(onClick = { tab = "Connect" }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Violet)) { Text("OPEN DEVICE CONNECTION") }
        if (moduleOutput.isNotBlank()) Text(moduleOutput, color = Color(0xFF9DE9CF), fontSize = 11.sp, lineHeight = 16.sp)
        Text("Live values come directly from the authorized device. Unsupported or restricted properties may return blank.", color = Muted, fontSize = 11.sp)
       } else if (tab == "Command Terminal") {
        Button(onClick = { tab = "Terminal" }, modifier = Modifier.fillMaxWidth()) { Text("OPEN ADB TERMINAL") }
       } else if (tab == "Partition Explorer" || tab == "Backup Vault") {
        Button(onClick = { tab = "Partitions" }, modifier = Modifier.fillMaxWidth()) { Text("OPEN PARTITION EXPLORER") }
       } else if (tab == "Boot Image Studio" || tab == "Build Verification" || tab == "Smart Flash Engine") {
        OutlinedButton(onClick = { picker.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) { Text("SELECT FIRMWARE FILE") }
        Text(fileName, color = Muted, fontSize = 11.sp)
        if (tab == "Build Verification" || tab == "Boot Image Studio") {
         Button(onClick = { scope.launch {
          busy = true
          moduleOutput = try {
           val uri = fileUri ?: throw IllegalStateException("Choose a file first.")
           withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.use { input ->
             val digest = MessageDigest.getInstance("SHA-256")
             val buffer = ByteArray(8192)
             var total = 0L
             var count = input.read(buffer)
             while (count >= 0) { if (count > 0) { digest.update(buffer, 0, count); total += count }; count = input.read(buffer) }
             "File: $fileName\nSize: $total bytes\nSHA-256: " + digest.digest().joinToString("") { "%02x".format(it) }
            } ?: throw IllegalStateException("Unable to open selected file.")
           }
          } catch (e: Exception) { "Verification failed: " + (e.message ?: "Unknown error") }
          busy = false
         } }, enabled = fileUri != null && !busy, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "CHECKING FILE..." else "CALCULATE SHA-256") }
        }
        if (moduleOutput.isNotBlank()) Text(moduleOutput, color = Color(0xFF9DE9CF), fontSize = 11.sp, lineHeight = 16.sp)
        Text("SHA-256 calculation verifies file identity only; it does not establish that a ROM or image is compatible or trustworthy. Image parsing and flash execution remain separate tasks.", color = Color(0xFFFFC46B), fontSize = 11.sp)
       } else if (tab == "Recovery Finder" || tab == "ROM Comparison" || tab == "Update Watcher" || tab == "Developer Marketplace" || tab == "Developer Profiles" || tab == "Compatibility Intelligence") {
        Text("CATALOG STATUS", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 11.sp)
        Text("Catalog service not connected • no live listings are being presented as verified.", color = Color(0xFFFFC46B), fontSize = 12.sp)
       } else if (tab == "Rescue Center" || tab == "Driver Assistant" || tab == "Log Analyzer" || tab == "Community Support" || tab == "Device History") {
        Text("GUIDANCE AND STATUS", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 11.sp)
        Text("This workspace is ready for the next service integration. Device-specific procedures and persisted records will be added before this module is marked complete.", color = Muted, fontSize = 12.sp)
       }
       OutlinedButton(onClick = { tab = "Overview" }, modifier = Modifier.fillMaxWidth()) { Text("BACK TO COMMAND CENTER") }
      } }
      if (tab == "Tools") {
       item { Section("ADB UTILITY COMMANDS", "Wireless ADB endpoint commands") }
       item { CardBox {
        Text("Wireless ADB commands", fontWeight = FontWeight.Bold)
        listOf("Read model" to "getprop ro.product.model","Android version" to "getprop ro.build.version.release","Read serial" to "getprop ro.serialno","Reboot system" to "reboot","Reboot recovery" to "reboot recovery","Reboot bootloader" to "reboot bootloader").forEach { (label, command) ->
         OutlinedButton(onClick = { scope.launch { try { val output = withContext(Dispatchers.IO) { Kadb.create(host.trim(), port.toIntOrNull() ?: 5555).use { it.shell(command).output.trim() } }; append("$label → ${output.ifBlank { "Command sent" }}") } catch(e: Exception) { append("$label failed: ${e.message}") } } }, modifier = Modifier.fillMaxWidth()) { Text(label) }
        }
       } }
      }
     }
    }
   }
  }
  if (confirmAction != null) AlertDialog(onDismissRequest = { confirmAction = null }, title = { Text("Confirm operation") }, text = { Text("$confirmAction can modify device software. Verify model, firmware compatibility and backup first. Execution remains disabled until transport validation is complete.") }, confirmButton = { TextButton(onClick = { append("$confirmAction reviewed; execution not enabled in this build."); confirmAction = null }) { Text("UNDERSTOOD") } }, dismissButton = { TextButton(onClick = { confirmAction = null }) { Text("CANCEL") } })
 }
}
@Composable private fun Section(title: String, subtitle: String) { Column(verticalArrangement = Arrangement.spacedBy(3.dp)) { Text(title, color = Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp); Text(subtitle, color = Muted, fontSize = 12.sp) } }
@Composable private fun CardBox(content: @Composable ColumnScope.() -> Unit) { Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(16.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content) }
@Composable private fun Metric(title: String, value: String, modifier: Modifier = Modifier) { Column(modifier.background(Panel, RoundedCornerShape(16.dp)).padding(14.dp)) { Text(title, color = Cyan, fontWeight = FontWeight.SemiBold, fontSize = 11.sp); Text(value, color = Muted, fontSize = 12.sp) } }
@Composable private fun Action(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) { Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(horizontal = 15.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) { Icon(icon, null, tint = Cyan, modifier = Modifier.size(25.dp)); Spacer(Modifier.width(14.dp)); Column { Text(title, fontWeight = FontWeight.Bold); Text(subtitle, color = Muted, fontSize = 11.sp) }; Spacer(Modifier.weight(1f)); Icon(Icons.Default.ChevronRight, null, tint = Muted) } }
@Composable private fun LogPanel(value: String) { Text(value, Modifier.fillMaxWidth().background(Color(0xFF050911), RoundedCornerShape(12.dp)).padding(14.dp), color = Color(0xFF8EE7C5), fontSize = 11.sp, lineHeight = 17.sp) }
