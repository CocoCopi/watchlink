package dev.cococopi.watchlink.ble

import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import android.provider.Settings

/** Snapshot of everything that must be true before a BLE scan can work. */
data class BleEnvironment(
    val supported: Boolean,
    val bluetoothEnabled: Boolean,
    val scanGranted: Boolean,
    val connectGranted: Boolean,
    val locationServicesOn: Boolean,
    val sdkInt: Int,
)

object BleEnvironmentReader {

    fun read(context: Context): BleEnvironment {
        val manager = context.getSystemService(BluetoothManager::class.java)
        val supported = manager?.adapter != null &&
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)
        val enabled = manager?.adapter?.isEnabled == true

        return BleEnvironment(
            supported = supported,
            bluetoothEnabled = enabled,
            scanGranted = BlePermissions.hasScan(context),
            connectGranted = BlePermissions.hasConnect(context),
            locationServicesOn = locationServicesOn(context),
            sdkInt = Build.VERSION.SDK_INT,
        )
    }

    /**
     * Android 11 and lower require the system location toggle to be on for BLE
     * scans to return results. Android 12+ does not, provided the app declares
     * BLUETOOTH_SCAN with neverForLocation.
     */
    @Suppress("DEPRECATION")
    private fun locationServicesOn(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) return true
        val manager = context.getSystemService(LocationManager::class.java) ?: return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            return manager.isLocationEnabled
        }
        return try {
            Settings.Secure.getInt(
                context.contentResolver,
                Settings.Secure.LOCATION_MODE,
            ) != Settings.Secure.LOCATION_MODE_OFF
        } catch (_: Settings.SettingNotFoundException) {
            false
        }
    }

    fun bluetoothPermissionHint(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            "Android 12 and newer require the Nearby devices permission."
        } else {
            "Android 11 and older require location permission and the system location toggle for BLE scans."
        }
}
