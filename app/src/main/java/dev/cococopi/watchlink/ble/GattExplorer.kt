package dev.cococopi.watchlink.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.RequiresApi
import dev.cococopi.watchlink.model.GattCharacteristicInfo
import dev.cococopi.watchlink.model.GattInfoEntry
import dev.cococopi.watchlink.model.GattServiceInfo
import dev.cococopi.watchlink.model.GattStatus
import dev.cococopi.watchlink.util.Hex

/**
 * Connects to a peripheral, enumerates every GATT service and characteristic,
 * and reads standard Device Information values when the peripheral exposes them.
 *
 * Apple Watch firmware generally keeps its useful services behind Apple's
 * proprietary authentication, so a successful standard GATT connection does not
 * imply that watchOS pairing or activation is possible.
 */
class GattExplorer(private val context: Context) {

    interface Listener {
        fun onStatus(status: GattStatus, detail: String?)
        fun onServices(services: List<GattServiceInfo>)
        fun onInfo(entry: GattInfoEntry)
        fun onDisconnected(gattStatus: Int)
        fun onLog(message: String)
    }

    private val main = Handler(Looper.getMainLooper())

    private var gatt: BluetoothGatt? = null
    private var listener: Listener? = null

    private val readQueue = ArrayDeque<BluetoothGattCharacteristic>()
    private var pendingReadUuid: String? = null

    private val connectionTimeout = Runnable {
        if (gatt != null) {
            listener?.onLog("GATT connection timed out")
            listener?.onStatus(
                GattStatus.FAILED,
                "Connection timed out after 15 seconds.",
            )
            closeSilently()
        }
    }

    private val discoveryTimeout = Runnable {
        if (gatt != null) {
            listener?.onLog("GATT service discovery timed out")
            listener?.onStatus(
                GattStatus.FAILED,
                "Service discovery timed out. The peripheral may have closed the link.",
            )
            closeSilently()
        }
    }

    @SuppressLint("MissingPermission")
    fun connect(device: BluetoothDevice, newListener: Listener) {
        disconnect()
        listener = newListener
        newListener.onStatus(GattStatus.CONNECTING, null)

        gatt = try {
            device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)
        } catch (_: SecurityException) {
            null
        }

        if (gatt == null) {
            newListener.onStatus(
                GattStatus.FAILED,
                "Android could not open a GATT connection. Check the Nearby devices permission.",
            )
            return
        }

        main.postDelayed(connectionTimeout, CONNECTION_TIMEOUT_MS)
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        main.removeCallbacks(connectionTimeout)
        main.removeCallbacks(discoveryTimeout)
        listener?.onStatus(GattStatus.DISCONNECTED, null)
        listener = null
        closeSilently()
    }

    @SuppressLint("MissingPermission")
    private fun closeSilently() {
        main.removeCallbacks(connectionTimeout)
        main.removeCallbacks(discoveryTimeout)
        val current = gatt
        gatt = null
        readQueue.clear()
        pendingReadUuid = null
        try {
            current?.disconnect()
        } catch (_: SecurityException) {
            // Permission revoked; close() below still releases the object.
        }
        try {
            current?.close()
        } catch (_: SecurityException) {
            // Nothing further we can do.
        }
    }

    private val callback = object : BluetoothGattCallback() {

        override fun onConnectionStateChange(
            g: BluetoothGatt,
            status: Int,
            newState: Int,
        ) {
            if (g !== gatt) {
                try {
                    g.close()
                } catch (_: SecurityException) {
                    // Stale connection; ignore.
                }
                return
            }

            main.post {
                if (g !== gatt) return@post

                when (newState) {
                    BluetoothProfile.STATE_CONNECTED -> {
                        main.removeCallbacks(connectionTimeout)
                        listener?.onStatus(GattStatus.CONNECTED, null)
                        listener?.onLog("GATT connected")

                        val started = try {
                            g.discoverServices()
                        } catch (_: SecurityException) {
                            false
                        }

                        if (started) {
                            listener?.onStatus(GattStatus.DISCOVERING, null)
                            main.postDelayed(discoveryTimeout, DISCOVERY_TIMEOUT_MS)
                        } else {
                            listener?.onStatus(
                                GattStatus.FAILED,
                                "Service discovery could not start.",
                            )
                            closeSilently()
                        }
                    }

                    BluetoothProfile.STATE_DISCONNECTED -> {
                        main.removeCallbacks(connectionTimeout)
                        main.removeCallbacks(discoveryTimeout)
                        listener?.onLog("GATT disconnected (status $status)")
                        listener?.onDisconnected(status)
                        closeSilently()
                    }
                }
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            if (g !== gatt) return

            main.post {
                if (g !== gatt) return@post
                main.removeCallbacks(discoveryTimeout)

                if (status != BluetoothGatt.GATT_SUCCESS) {
                    listener?.onStatus(
                        GattStatus.FAILED,
                        "Service discovery failed (GATT status $status).",
                    )
                    listener?.onLog("Service discovery failed with status $status")
                    closeSilently()
                    return@post
                }

                val services = g.services.orEmpty().map { service ->
                    GattServiceInfo(
                        uuid = service.uuid.toString(),
                        label = GattNames.serviceName(service.uuid),
                        characteristics = service.characteristics.orEmpty().map { characteristic ->
                            GattCharacteristicInfo(
                                uuid = characteristic.uuid.toString(),
                                label = GattNames.characteristicName(characteristic.uuid),
                                properties = GattNames.describeProperties(characteristic.properties),
                                readable = characteristic.properties and
                                    BluetoothGattCharacteristic.PROPERTY_READ != 0,
                            )
                        },
                    )
                }

                listener?.onServices(services)
                listener?.onStatus(
                    GattStatus.READY,
                    "${services.size} services, " +
                        "${services.sumOf { it.characteristics.size }} characteristics",
                )

                queueDeviceInformationReads(g)
            }
        }

        @Suppress("DEPRECATION")
        override fun onCharacteristicRead(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            if (g !== gatt) return
            val value = if (status == BluetoothGatt.GATT_SUCCESS) characteristic.value else null
            handleRead(characteristic, value, status)
        }

        @RequiresApi(Build.VERSION_CODES.TIRAMISU)
        override fun onCharacteristicRead(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int,
        ) {
            if (g !== gatt) return
            handleRead(
                characteristic,
                if (status == BluetoothGatt.GATT_SUCCESS) value else null,
                status,
            )
        }
    }

    @SuppressLint("MissingPermission")
    private fun queueDeviceInformationReads(g: BluetoothGatt) {
        val byUuid = mutableMapOf<String, BluetoothGattCharacteristic>()
        g.services.orEmpty().forEach { service ->
            service.characteristics.orEmpty().forEach { characteristic ->
                byUuid[characteristic.uuid.toString().lowercase()] = characteristic
            }
        }

        readQueue.clear()
        GattNames.readableDeviceInformation.forEach { uuid ->
            val characteristic = byUuid[uuid] ?: return@forEach
            if (characteristic.properties and BluetoothGattCharacteristic.PROPERTY_READ != 0) {
                readQueue.add(characteristic)
            }
        }

        readNext()
    }

    @SuppressLint("MissingPermission")
    private fun readNext() {
        if (gatt == null) return
        val characteristic = readQueue.removeFirstOrNull() ?: return
        val uuid = characteristic.uuid.toString().lowercase()
        pendingReadUuid = uuid

        val started = try {
            gatt?.readCharacteristic(characteristic) == true
        } catch (_: SecurityException) {
            false
        }

        if (!started) {
            pendingReadUuid = null
            listener?.onLog(
                "Read unavailable: ${GattNames.characteristicName(characteristic.uuid) ?: uuid}",
            )
            main.postDelayed({ readNext() }, READ_SPACING_MS)
        }
    }

    private fun handleRead(
        characteristic: BluetoothGattCharacteristic,
        value: ByteArray?,
        status: Int,
    ) {
        val uuid = characteristic.uuid.toString().lowercase()
        if (pendingReadUuid != uuid) return
        pendingReadUuid = null

        val label = GattNames.characteristicName(characteristic.uuid) ?: uuid
        if (status == BluetoothGatt.GATT_SUCCESS && value != null) {
            listener?.onInfo(GattInfoEntry(label, Hex.decodeTextOrHex(value)))
            listener?.onLog("Read $label")
        } else {
            listener?.onLog("Read failed for $label (status $status)")
        }

        main.postDelayed({ readNext() }, READ_SPACING_MS)
    }

    companion object {
        private const val CONNECTION_TIMEOUT_MS = 15_000L
        private const val DISCOVERY_TIMEOUT_MS = 12_000L
        private const val READ_SPACING_MS = 150L

        fun gattStatusText(status: Int): String = when (status) {
            BluetoothGatt.GATT_SUCCESS -> "Connection closed normally."
            8 -> "Connection timed out at the Bluetooth stack."
            19 -> "The remote device terminated the connection."
            22 -> "The local device terminated the connection."
            133 -> "GATT error 133: generic Android Bluetooth stack failure."
            137 -> "GATT error 137: connection establishment failed."
            else -> "Disconnected with GATT status $status."
        }
    }
}
