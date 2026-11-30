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

private val Ink = Color(0xFF080D18)
private val Panel = Color(0xFF111B2C)
private val Cyan = Color(0xFF31D7FF)
private val Violet = Color(0xFF8B75FF)
private val Muted = Color(0xFF9AABC2)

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
 var deviceName by remember { mutableStateOf("Waiting for device") }
 var log by remember { mutableStateOf("Flasher X Studio ready.\n") }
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
         val product = withContext(Dispatchers.IO) { FastbootUsb.query(usbManager, device, "getvar:product") }
         val version = withContext(Dispatchers.IO) { FastbootUsb.query(usbManager, device, "getvar:version") }
         deviceName = product.removePrefix("OKAY ").ifBlank { "Fastboot device" }
         status = "Connected • USB FASTBOOT"
         append("Auto-connected Fastboot: $product")
         append("Bootloader version: $version")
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
 val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
  fileUri = uri; fileName = uri?.lastPathSegment ?: "No file selected"; if (uri != null) log += "Selected: $fileName\n"
 }
 fun append(message: String) { log += "$message\n" }
 MaterialTheme(colorScheme = darkColorScheme(primary = Cyan, secondary = Violet, background = Ink, surface = Panel, onBackground = Color.White, onSurface = Color.White)) {
  Scaffold(containerColor = Ink, topBar = { TopAppBar(title = { Column { Text("FLASHER X STUDIO", fontWeight = FontWeight.Black, letterSpacing = 1.5.sp); Text("BETA VERSION • ANDROID DEVICE COMMAND CENTER", color = Cyan, fontSize = 9.sp, letterSpacing = 1.4.sp) } }, colors = TopAppBarDefaults.topAppBarColors(containerColor = Ink)) }) { padding ->
   LazyColumn(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 28.dp)) {
    item {
     Row(Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(Color(0xFF132D43), Color(0xFF251C45))), RoundedCornerShape(20.dp)).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
      Column(Modifier.weight(1f)) { Text("DEVICE STATUS", color = Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold); Text(deviceName, fontSize = 20.sp, fontWeight = FontWeight.Bold); Text(status, color = Muted, fontSize = 12.sp) }
      Icon(Icons.Default.Bolt, null, tint = Cyan, modifier = Modifier.size(42.dp))
     }
    }
    item { Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("Overview","Connect","Flash","Sideload","Tools","Terminal","Partitions").forEach { FilterChip(selected = tab == it, onClick = { tab = it }, label = { Text(it, fontSize = 10.sp) }) } } }
    when(tab) {
     "Overview" -> {
      item { Section("COMMAND CENTER", "Quick access to device operations") }
      item { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Metric("ADB", "USB / Wi-Fi", Modifier.weight(1f)); Metric("FASTBOOT", "USB OTG", Modifier.weight(1f)) } }
      item { Action("Connect device", "USB debugging or wireless pairing", Icons.Default.Usb) { tab = "Connect" } }
      item { Action("Flash image", "Boot, init_boot, vendor_boot and recovery", Icons.Default.Memory) { tab = "Flash" } }
      item { Action("ADB sideload", "Send a recovery update package", Icons.Default.SystemUpdate) { tab = "Sideload" } }
      item { Section("ACTIVITY LOG", "Recent operation messages") }
      item { LogPanel(log) }
     }
     "Connect" -> {
      item { Section("DEVICE CONNECTION", "Connect to a target Android device") }
      item { CardBox {
       Text("USB ADB • OTG", fontWeight = FontWeight.Bold)
       Text("Step 1: On the target phone open Developer Options and enable USB debugging. Step 2: connect both devices with a data-capable OTG cable. Step 3: approve this app's USB permission and the target's RSA authorization prompt.", color = Muted, fontSize = 12.sp)
       OutlinedButton(onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) }.onFailure { append("Could not open Developer Options: " + it.message) } }, modifier = Modifier.fillMaxWidth()) { Text("OPEN DEVELOPER OPTIONS") }
       Button(onClick = { scope.launch { busy = true; try {
        val devices = withContext(Dispatchers.IO) { KadbUsb.devices(usbManager) }
        val device = devices.firstOrNull()
        if (device == null) { status = "No ADB USB interface found"; append("No ADB interface. Check OTG, cable and USB debugging.") }
        else if (!usbManager.hasPermission(device)) { val pi = PendingIntent.getBroadcast(context, 41, Intent(context, UsbPermissionReceiver::class.java).setAction("com.flasherx.studio.USB_PERMISSION"), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE); usbManager.requestPermission(device, pi); status = "USB permission requested"; append("Approve the Android USB permission dialog, then tap Scan / Connect USB again.") }
        else { val model = withContext(Dispatchers.IO) { KadbUsb.create(context, device).use { it.shell("getprop ro.product.model").output.trim() } }; deviceName = model.ifBlank { "Android device" }; status = "Connected • USB ADB"; append("USB ADB connected: $deviceName") }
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
         val product = withContext(Dispatchers.IO) { FastbootUsb.query(usbManager, device, "getvar:product") }
         val version = withContext(Dispatchers.IO) { FastbootUsb.query(usbManager, device, "getvar:version") }
         deviceName = product.removePrefix("OKAY ").ifBlank { "Fastboot device" }
         status = "Connected • USB FASTBOOT"
         append("Fastboot connected: $product")
         append("Bootloader version: $version")
        }
       } catch(e: Exception) { status = "Fastboot connection failed"; append("Fastboot: " + e.message) }; busy = false } }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "DETECTING FASTBOOT..." else "DETECT / CONNECT FASTBOOT USB") }
       Text("Fastboot connection is verified by a bootloader getvar response. This build supports detection and read-only getvar queries; image flashing is not enabled yet.", color = Color(0xFFFFC46B), fontSize = 11.sp)
      } }
      item { CardBox {
       Text("WIRELESS ADB", fontWeight = FontWeight.Bold)
       OutlinedTextField(host, { host = it }, label = { Text("Device IP address") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
       OutlinedTextField(port, { port = it }, label = { Text("Connect port (often 5555)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
       Button(onClick = { scope.launch { busy = true; try { val model = withContext(Dispatchers.IO) { Kadb.create(host.trim(), port.toInt()).use { it.shell("getprop ro.product.model").output.trim() } }; deviceName = model.ifBlank { host }; status = "Connected • Wireless ADB"; append("Connected to ${host.trim()}:${port.trim()}") } catch(e: Exception) { status = "Wireless connection failed"; append("Wireless ADB: ${e.message}") }; busy = false } }, enabled = !busy && host.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("CONNECT OVER WI-FI") }
       Divider(color = Color(0xFF29364A))
       Text("ANDROID 11+ PAIRING", color = Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
       OutlinedTextField(pairPort, { pairPort = it }, label = { Text("Pairing port") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
       OutlinedTextField(pairCode, { pairCode = it }, label = { Text("6-digit pairing code") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
       Button(onClick = { scope.launch { busy = true; try { withContext(Dispatchers.IO) { Kadb.pair(host.trim(), pairPort.toInt(), pairCode.trim()) }; append("Pairing complete. Use the Wireless debugging connection port above to connect.") ; status = "Paired • ready to connect" } catch(e: Exception) { append("Pairing failed: ${e.message}") }; busy = false } }, enabled = !busy && host.isNotBlank() && pairPort.isNotBlank() && pairCode.length == 6, modifier = Modifier.fillMaxWidth()) { Text("PAIR DEVICE") }
      } }
     }
     "Terminal" -> {
      item { Section("ADB COMMAND TERMINAL", "Manual USB shell command console") }
      item { CardBox {
       OutlinedTextField(value = terminalCommand, onValueChange = { terminalCommand = it }, label = { Text("ADB shell command") }, placeholder = { Text("getprop ro.product.model") }, modifier = Modifier.fillMaxWidth())
       Button(onClick = { val cmd = terminalCommand.trim(); if (cmd.isNotBlank()) scope.launch { busy = true; try { val dev = withContext(Dispatchers.IO) { KadbUsb.devices(usbManager).firstOrNull() }; if (dev == null) throw IllegalStateException("No ADB USB device found. Enable USB debugging and use a data cable."); if (!usbManager.hasPermission(dev)) { val pi = PendingIntent.getBroadcast(context, 43, Intent("com.flasherx.studio.USB_PERMISSION"), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE); usbManager.requestPermission(dev, pi); append("USB permission requested. Approve it and retry.") } else { val out = withContext(Dispatchers.IO) { KadbUsb.create(context, dev).use { it.shell(cmd.removePrefix("adb shell ").trim()).output.trim() } }; append("adb shell " + cmd); append(out.ifBlank { "(No output)" }); status = "USB ADB command completed" } } catch (e: Exception) { append("Command failed: " + e.message); status = "ADB command failed" }; busy = false } }, enabled = !busy && terminalCommand.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text(if (busy) "RUNNING..." else "EXECUTE COMMAND") }
       Text("COMMAND MENU", color = Cyan, fontWeight = FontWeight.Bold)
       listOf("Model" to "getprop ro.product.model", "Android version" to "getprop ro.build.version.release", "Serial" to "getprop ro.serialno", "Storage" to "ls -la /sdcard", "Reboot" to "reboot", "Recovery" to "reboot recovery", "Bootloader" to "reboot bootloader").forEach { (label, cmd) -> OutlinedButton(onClick = { terminalCommand = cmd }, modifier = Modifier.fillMaxWidth()) { Text(label + " • " + cmd) } }
       Text("Fastboot uses a separate bootloader USB protocol and is not yet implemented. This console currently runs USB ADB shell commands only.", color = Color(0xFFFFC46B), fontSize = 11.sp)
      } }
      item { LogPanel(log) }
     }
     "Partitions" -> {
      item { Section("PARTITION EXPLORER", "View device partitions and create root-level image backups") }
      item { CardBox {
       Text("Partition list", fontWeight = FontWeight.Bold)
       Text("Connect the target with USB ADB. Reading partition names is available on stock devices; creating raw image backups normally requires root access (su).", color = Muted, fontSize = 12.sp)
       Button(onClick = { scope.launch { busy = true; try {
        val dev = withContext(Dispatchers.IO) { KadbUsb.devices(usbManager).firstOrNull() } ?: throw IllegalStateException("No USB ADB device detected.")
        if (!usbManager.hasPermission(dev)) { val pi = PendingIntent.getBroadcast(context, 44, Intent("com.flasherx.studio.USB_PERMISSION"), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE); usbManager.requestPermission(dev, pi); throw IllegalStateException("Approve USB permission, then scan again.") }
        val raw = withContext(Dispatchers.IO) { KadbUsb.create(context, dev).use { it.shell("for p in /dev/block/by-name/*; do [ -e \"\$p\" ] && echo \"$(basename \"\$p\")|$(readlink -f \"\$p\")\"; done").output } }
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
         val dev = withContext(Dispatchers.IO) { KadbUsb.devices(usbManager).firstOrNull() } ?: throw IllegalStateException("USB ADB device disconnected.")
         val safeName = part.first.replace(Regex("[^A-Za-z0-9_.-]"), "_")
         val path = "/sdcard/FlasherXBackups/" + safeName + ".img"
         val command = "su -c \"mkdir -p /sdcard/FlasherXBackups && dd if='" + part.second + "' of='" + path + "' bs=4M\""
         val result = withContext(Dispatchers.IO) { KadbUsb.create(context, dev).use { it.shell(command).output.trim() } }
         append("Backup requested for " + part.first + " → " + path)
         append(result.ifBlank { "No dd output. Verify root permission and check the backup file on the target device." })
         status = "Backup command finished; verify file size"
        } catch (e: Exception) { append("Partition backup failed: " + e.message); status = "Backup failed" }; busy = false } }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "BACKING UP..." else "SAVE PARTITION IMAGE TO DEVICE") }
        Text("Backup destination on the connected Android device: /sdcard/FlasherXBackups/" + selectedPartition!!.first + ".img. Root approval is required. Verify the resulting file exists and has a non-zero size before relying on it.", color = Color(0xFFFFC46B), fontSize = 11.sp)
       }
      } }
     }
     "Flash" -> {
      item { Section("FLASHING STUDIO", "Fastboot workflows • device-matched images only") }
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
      item { Section("ADB SIDELOAD", "Recovery package transfer") }
      item { CardBox {
       Text("RECOVERY UPDATE PACKAGE", fontWeight = FontWeight.Bold); Text(fileName, color = Muted, fontSize = 12.sp)
       OutlinedButton(onClick = { picker.launch(arrayOf("application/zip","application/octet-stream","*/*")) }, modifier = Modifier.fillMaxWidth()) { Text("SELECT ZIP PACKAGE") }
       Text("Boot the target into a compatible recovery and select its ADB Sideload option. Connect by USB.", color = Muted, fontSize = 12.sp)
       Button(onClick = { confirmAction = "Start ADB sideload" }, enabled = fileUri != null, modifier = Modifier.fillMaxWidth()) { Text("REVIEW SIDELOAD") }
      } }
      item { Text("Safety status: the recovery sideload transport is not yet enabled. The app will not claim a package was sent until this protocol is implemented and tested.", color = Color(0xFFFFC46B), fontSize = 11.sp) }
     }
     else -> {
      item { Section("DEVICE TOOLS", "ADB utility commands") }
      item { CardBox {
       Text("Wireless ADB commands", fontWeight = FontWeight.Bold)
       listOf("Read model" to "getprop ro.product.model","Android version" to "getprop ro.build.version.release","Read serial" to "getprop ro.serialno","Reboot system" to "reboot","Reboot recovery" to "reboot recovery","Reboot bootloader" to "reboot bootloader").forEach { (label, command) ->
        OutlinedButton(onClick = { scope.launch { try { val output = withContext(Dispatchers.IO) { Kadb.create(host.trim(), port.toIntOrNull() ?: 5555).use { it.shell(command).output.trim() } }; append("$label → ${output.ifBlank { "Command sent" }}") } catch(e: Exception) { append("$label failed: ${e.message}") } } }, modifier = Modifier.fillMaxWidth()) { Text(label) }
       }
       Text("These tools use the entered wireless ADB endpoint and require an authorized connection.", color = Muted, fontSize = 11.sp)
      } }
     }
    }
   }
  }
  if (confirmAction != null) AlertDialog(onDismissRequest = { confirmAction = null }, title = { Text("Confirm operation") }, text = { Text("$confirmAction can modify device software. Verify model, firmware compatibility and backup first. Execution remains disabled until transport validation is complete.") }, confirmButton = { TextButton(onClick = { append("$confirmAction reviewed; execution not enabled in this build."); confirmAction = null }) { Text("UNDERSTOOD") } }, dismissButton = { TextButton(onClick = { confirmAction = null }) { Text("CANCEL") } })
 }
}
@Composable private fun Section(title: String, subtitle: String) { Column(verticalArrangement = Arrangement.spacedBy(3.dp)) { Text(title, color = Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp); Text(subtitle, color = Muted, fontSize = 12.sp) } }
@Composable private fun CardBox(content: @Composable ColumnScope.() -> Unit) { Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(18.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content) }
@Composable private fun Metric(title: String, value: String, modifier: Modifier = Modifier) { Column(modifier.background(Panel, RoundedCornerShape(16.dp)).padding(14.dp)) { Text(title, color = Cyan, fontWeight = FontWeight.Bold, fontSize = 11.sp); Text(value, color = Muted, fontSize = 12.sp) } }
@Composable private fun Action(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) { Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(16.dp), verticalAlignment = Alignment.CenterVertically) { Icon(icon, null, tint = Cyan, modifier = Modifier.size(28.dp)); Spacer(Modifier.width(14.dp)); Column { Text(title, fontWeight = FontWeight.Bold); Text(subtitle, color = Muted, fontSize = 11.sp) }; Spacer(Modifier.weight(1f)); Icon(Icons.Default.ChevronRight, null, tint = Muted) } }
@Composable private fun LogPanel(value: String) { Text(value, Modifier.fillMaxWidth().background(Color(0xFF050911), RoundedCornerShape(12.dp)).padding(14.dp), color = Color(0xFF8EE7C5), fontSize = 11.sp, lineHeight = 17.sp) }
