package com.flasherx.studio

import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import java.nio.charset.StandardCharsets

/**
 * Minimal USB Fastboot host transport for read-only bootloader queries.
 * Flash/download operations are intentionally not exposed by this transport yet.
 */
object FastbootUsb {
    private const val FASTBOOT_CLASS = 0xff
    private const val FASTBOOT_SUBCLASS = 0x42
    private const val FASTBOOT_PROTOCOL = 0x03

    data class InterfaceInfo(val usbInterface: UsbInterface, val input: UsbEndpoint, val output: UsbEndpoint)

    fun attachedDevices(manager: UsbManager): List<UsbDevice> =
        manager.deviceList.values.filter { findInterface(it) != null }

    fun requestPermission(manager: UsbManager, device: UsbDevice, pendingIntent: android.app.PendingIntent) {
        manager.requestPermission(device, pendingIntent)
    }

    fun query(manager: UsbManager, device: UsbDevice, command: String): String {
        require(command.isNotBlank() && command.length <= 60 && command.all { it.code in 0x20..0x7e }) {
            "Fastboot query must be printable ASCII and at most 60 characters."
        }
        val info = findInterface(device) ?: error("USB device does not expose a Fastboot interface.")
        val connection: UsbDeviceConnection = manager.openDevice(device)
            ?: error("Could not open Fastboot USB device. Grant USB permission and retry.")
        try {
            check(connection.claimInterface(info.usbInterface, true)) { "Could not claim Fastboot USB interface." }
            val bytes = command.toByteArray(StandardCharsets.US_ASCII)
            val sent = connection.bulkTransfer(info.output, bytes, bytes.size, 3000)
            check(sent == bytes.size) { "Fastboot command transfer failed (USB write: $sent)." }

            val buffer = ByteArray(64)
            repeat(12) {
                val count = connection.bulkTransfer(info.input, buffer, buffer.size, 5000)
                check(count >= 4) { "Fastboot response timed out or was incomplete." }
                val response = String(buffer, 0, count, StandardCharsets.US_ASCII)
                val code = response.substring(0, 4)
                val payload = response.substring(4).trimEnd('\u0000')
                when (code) {
                    "INFO", "TEXT" -> return@repeat
                    "OKAY" -> return "OKAY $payload".trim()
                    "FAIL" -> error("Fastboot rejected command: $payload")
                    "DATA" -> error("Fastboot requested a data transfer; this read-only command path will not send image data.")
                    else -> error("Unrecognized Fastboot response: $response")
                }
            }
            error("Fastboot returned too many informational responses without completing the command.")
        } finally {
            runCatching { connection.releaseInterface(info.usbInterface) }
            connection.close()
        }
    }

    private fun findInterface(device: UsbDevice): InterfaceInfo? {
        for (i in 0 until device.interfaceCount) {
            val intf = device.getInterface(i)
            val matches = (intf.interfaceClass == FASTBOOT_CLASS &&
                intf.interfaceSubclass == FASTBOOT_SUBCLASS &&
                intf.interfaceProtocol == FASTBOOT_PROTOCOL) ||
                (device.deviceClass == FASTBOOT_CLASS &&
                 device.deviceSubclass == FASTBOOT_SUBCLASS &&
                 device.deviceProtocol == FASTBOOT_PROTOCOL)
            if (!matches) continue
            var input: UsbEndpoint? = null
            var output: UsbEndpoint? = null
            for (e in 0 until intf.endpointCount) {
                val endpoint = intf.getEndpoint(e)
                if (endpoint.type != UsbConstants.USB_ENDPOINT_XFER_BULK) continue
                if (endpoint.direction == UsbConstants.USB_DIR_IN) input = endpoint else output = endpoint
            }
            if (input != null && output != null) return InterfaceInfo(intf, input, output)
        }
        return null
    }
}
