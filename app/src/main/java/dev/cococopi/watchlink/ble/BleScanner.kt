package dev.cococopi.watchlink.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager

/**
 * Thin wrapper around [android.bluetooth.le.BluetoothLeScanner] that keeps one
 * active scan at a time and never throws [SecurityException] at callers.
 *
 * Callers are responsible for holding BLUETOOTH_SCAN (Android 12+) or
 * ACCESS_FINE_LOCATION (older releases).
 */
class BleScanner(private val context: Context) {

    private val manager: BluetoothManager? =
        context.getSystemService(BluetoothManager::class.java)

    private var activeCallback: ScanCallback? = null
    private var activeScanner: android.bluetooth.le.BluetoothLeScanner? = null

    val adapter: BluetoothAdapter?
        get() = manager?.adapter

    fun isSupported(): Boolean =
        manager?.adapter != null &&
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)

    fun isEnabled(): Boolean = adapter?.isEnabled == true

    @SuppressLint("MissingPermission")
    fun start(
        onResult: (ScanResult) -> Unit,
        onFailure: (Int) -> Unit,
    ): Boolean {
        if (activeCallback != null) stop()

        val scanner = adapter?.bluetoothLeScanner ?: return false
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                onResult(result)
            }

            override fun onScanFailed(errorCode: Int) {
                onFailure(errorCode)
            }
        }

        activeScanner = scanner
        activeCallback = callback

        return try {
            val settings = ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                .setReportDelay(0)
                .build()
            scanner.startScan(null, settings, callback)
            true
        } catch (_: SecurityException) {
            activeCallback = null
            activeScanner = null
            false
        } catch (_: IllegalStateException) {
            activeCallback = null
            activeScanner = null
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun stop() {
        val callback = activeCallback ?: return
        val scanner = activeScanner
        activeCallback = null
        activeScanner = null
        try {
            scanner?.stopScan(callback)
        } catch (_: SecurityException) {
            // Permission was revoked mid-scan; nothing left to stop.
        }
    }

    @SuppressLint("MissingPermission")
    fun remoteDevice(address: String): BluetoothDevice? =
        try {
            adapter?.getRemoteDevice(address)
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: SecurityException) {
            null
        }

    companion object {
        fun scanErrorText(code: Int): String = when (code) {
            ScanCallback.SCAN_FAILED_ALREADY_STARTED ->
                "A scan is already running on this adapter."
            ScanCallback.SCAN_FAILED_APPLICATION_REGISTRATION_FAILED ->
                "The system rejected the scan registration. Toggle Bluetooth and try again."
            ScanCallback.SCAN_FAILED_INTERNAL_ERROR ->
                "The Bluetooth stack reported an internal error."
            ScanCallback.SCAN_FAILED_FEATURE_UNSUPPORTED ->
                "This phone does not support BLE scanning."
            ScanCallback.SCAN_FAILED_OUT_OF_HARDWARE_RESOURCES ->
                "The Bluetooth radio is out of resources. Close other scanning apps."
            ScanCallback.SCAN_FAILED_SCANNING_TOO_FREQUENTLY ->
                "Scanning too frequently. Wait a moment and try again."
            else -> "BLE scan failed with error code $code."
        }
    }
}
