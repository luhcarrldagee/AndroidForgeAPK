package com.flasherx.studio

import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import java.nio.charset.StandardCharsets

/** USB Fastboot host transport with descriptor fallback and read-only queries. */
object FastbootUsb {
    private const val FASTBOOT_CLASS = 0xff
    private const val FASTBOOT_SUBCLASS = 0x42
    private const val FASTBOOT_PROTOCOL = 0x03
    private const val COMMAND_SIZE = 64

    data class InterfaceInfo(val usbInterface: UsbInterface, val input: UsbEndpoint, val output: UsbEndpoint, val descriptorMatch: Boolean)
    data class Handshake(val product: String, val version: String)

    fun attachedDevices(manager: UsbManager): List<UsbDevice> =
        manager.deviceList.values.filter { findInterfaces(it).isNotEmpty() }

    fun describe(device: UsbDevice): String =
        "USB ${device.vendorId.toString(16)}:${device.productId.toString(16)} class=${device.deviceClass} subclass=${device.deviceSubclass} protocol=${device.deviceProtocol} interfaces=${device.interfaceCount}"

    fun requestPermission(manager: UsbManager, device: UsbDevice, pendingIntent: android.app.PendingIntent) {
        manager.requestPermission(device, pendingIntent)
    }

    /** Product is the required protocol probe; version is optional across bootloader vendors. */
    fun handshake(manager: UsbManager, device: UsbDevice): Handshake {
        val product = query(manager, device, "getvar:product")
        val version = runCatching { query(manager, device, "getvar:version") }
            .getOrElse { "Unavailable: " + (it.message ?: "not supported") }
        return Handshake(product.removePrefix("OKAY ").ifBlank { "Fastboot device" }, version.removePrefix("OKAY "))
    }

    fun query(manager: UsbManager, device: UsbDevice, command: String): String {
        require(command.isNotBlank() && command.length < COMMAND_SIZE && command.all { it.code in 0x20..0x7e }) {
            "Fastboot command must be printable ASCII and shorter than 64 bytes."
        }
        val candidates = findInterfaces(device)
        if (candidates.isEmpty()) error("No bulk USB interface suitable for Fastboot. " + describe(device))
        var lastError: Exception? = null
        for (info in candidates.sortedByDescending { it.descriptorMatch }) {
            try {
                return queryOnInterface(manager, device, info, command)
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw IllegalStateException(
            "USB device was found (${describe(device)}), but no interface returned a valid Fastboot response. " +
                (lastError?.message ?: "Check cable, OTG host, and bootloader USB support."),
            lastError
        )
    }

    private fun queryOnInterface(manager: UsbManager, device: UsbDevice, info: InterfaceInfo, command: String): String {
        val connection: UsbDeviceConnection = manager.openDevice(device)
            ?: error("Android could not open the USB device. Approve USB permission and retry.")
        try {
            check(connection.claimInterface(info.usbInterface, true)) {
                "Could not claim USB interface ${info.usbInterface.id}."
            }
            // Send only the actual ASCII command bytes; 64 bytes is the maximum command size.
            val commandBytes = command.toByteArray(StandardCharsets.US_ASCII)
            val sent = connection.bulkTransfer(info.output, commandBytes, commandBytes.size, 5000)
            check(sent == commandBytes.size) {
                "Fastboot USB write failed on interface ${info.usbInterface.id} (sent $sent/${commandBytes.size} bytes)."
            }

            val buffer = ByteArray(4096)
            repeat(16) {
                val count = connection.bulkTransfer(info.input, buffer, buffer.size, 5000)
                check(count >= 4) {
                    "Fastboot response timed out on interface ${info.usbInterface.id}. Check that device is in Fastboot mode."
                }
                val response = String(buffer, 0, count, StandardCharsets.US_ASCII)
                val code = response.substring(0, 4)
                val payload = response.substring(4).trimEnd('\u0000', '\r', '\n')
                when (code) {
                    "INFO", "TEXT" -> Unit
                    "OKAY" -> return "OKAY $payload".trim()
                    "FAIL" -> error("Fastboot rejected query: $payload")
                    "DATA" -> error("Bootloader requested image data; this read-only query will not transfer an image.")
                    else -> error("Invalid Fastboot response '$response' on interface ${info.usbInterface.id}.")
                }
            }
            error("Fastboot sent too many informational responses without a final OKAY.")
        } finally {
            runCatching { connection.releaseInterface(info.usbInterface) }
            connection.close()
        }
    }

    private fun findInterfaces(device: UsbDevice): List<InterfaceInfo> {
        val found = mutableListOf<InterfaceInfo>()
        for (i in 0 until device.interfaceCount) {
            val intf = device.getInterface(i)
            var input: UsbEndpoint? = null
            var output: UsbEndpoint? = null
            for (e in 0 until intf.endpointCount) {
                val endpoint = intf.getEndpoint(e)
                if (endpoint.type != UsbConstants.USB_ENDPOINT_XFER_BULK) continue
                if (endpoint.direction == UsbConstants.USB_DIR_IN) input = endpoint
                else if (endpoint.direction == UsbConstants.USB_DIR_OUT) output = endpoint
            }
            if (input == null || output == null) continue
            val standardMatch = intf.interfaceClass == FASTBOOT_CLASS &&
                intf.interfaceSubclass == FASTBOOT_SUBCLASS && intf.interfaceProtocol == FASTBOOT_PROTOCOL
            // OEM bootloaders sometimes expose vendor bulk endpoints with
            // incomplete subclass/protocol descriptors. Probe candidates to verify Fastboot.
            val vendorBulkFallback = intf.interfaceClass == FASTBOOT_CLASS ||
                intf.interfaceClass == UsbConstants.USB_CLASS_VENDOR_SPEC
            if (standardMatch || vendorBulkFallback) found.add(InterfaceInfo(intf, input, output, standardMatch))
        }
        return found
    }
}
