package dev.titusmoore.btnotifications.core.service.ble

import android.app.Service
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattService
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Intent
import android.os.Binder
import android.os.IBinder
import android.util.Log
import dev.titusmoore.btnotifications.core.data.savePairedDevice
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private const val TAG = "BLE_SERVICE"

class BleService : Service() {
    private val binder = LocalBinder()
    private var bluetoothManager: BluetoothManager? = null

    private var bluetoothAdapter: BluetoothAdapter? = null
    private var bluetoothGatt: BluetoothGatt? = null
    private var connectionState = STATE_DISCONNECTED
    private var pairedDevice: String? = null

    private val bluetoothGattCallback =
            object : BluetoothGattCallback() {
                override fun onConnectionStateChange(
                        gatt: BluetoothGatt?,
                        status: Int,
                        newState: Int
                ) {
                    if (newState == BluetoothProfile.STATE_CONNECTED) {
                        connectionState = STATE_CONNECTED
                        broadcastUpdate(ACTION_GATT_CONNECTED)
                        gatt?.discoverServices()
                    } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                        connectionState = STATE_DISCONNECTED
                        broadcastUpdate(ACTION_GATT_DISCONNECTED)
                    }
                }

                override fun onServicesDiscovered(gatt: BluetoothGatt?, status: Int) {
                    if (status == BluetoothGatt.GATT_SUCCESS) {
                        bluetoothGatt = gatt
                        broadcastUpdate(ACTION_GATT_SERVICES_DISCOVERED)
                    } else {
                        Log.e(TAG, "onServicesDiscovered received: $status")
                    }
                }
            }

    private fun broadcastUpdate(action: String) {
        val intent = Intent(action)
        sendBroadcast(intent)
    }

    override fun onBind(intent: Intent): IBinder? {
        return binder
    }

    override fun onUnbind(intent: Intent?): Boolean {
        close()
        return super.onUnbind(intent)
    }

    private fun close() {
        bluetoothGatt?.let { gatt ->
            gatt.close()
            bluetoothGatt = null
        }
    }

    fun sendData(data: ByteArray, serviceUUID: UUID, characteristicUUID: UUID) {
        val characteristic =
                bluetoothGatt?.getService(serviceUUID)?.getCharacteristic(characteristicUUID)

        characteristic?.let {
            bluetoothGatt?.writeCharacteristic(
                    it,
                    data,
                    BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            )
        }
    }

    fun initialize(): Boolean {
        bluetoothManager = getSystemService(BluetoothManager::class.java)
        bluetoothAdapter = bluetoothManager?.getAdapter()

        if (bluetoothAdapter == null) {
            Log.e(TAG, "Unable to retreive a Bluetooth Adapter")
            return false
        }

        return true
    }

    fun fetchGattInformation(): List<BluetoothGattService>? {
        return bluetoothGatt?.services
    }

    fun gattConnected(): Boolean {
        return bluetoothGatt != null
    }

    fun connect(address: String, save: Boolean?): Boolean {
        Log.d(TAG, "Running inside of connect")
        bluetoothAdapter?.let { adapter ->
            try {
                val device = adapter.getRemoteDevice(address)
                bluetoothGatt = device.connectGatt(this, false, bluetoothGattCallback)

                if (save != null && save) {
                    CoroutineScope(Dispatchers.IO).launch {
                        savePairedDevice(this@BleService, address)
                    }
                }
                Log.d(TAG, bluetoothGatt.toString())
            } catch (exception: IllegalArgumentException) {
                return false
            }

            return true
        }
                ?: run {
                    return false
                }
    }

    inner class LocalBinder : Binder() {
        fun getService(): BleService {
            return this@BleService
        }
    }

    companion object {
        const val ACTION_GATT_CONNECTED = "dev.titusmoore.bluetooth.le.ACTION_GATT_CONNECTED"
        const val ACTION_GATT_DISCONNECTED = "dev.titusmoore.bluetooth.le.ACTION_GATT_DISCONNECTED"
        const val ACTION_GATT_SERVICES_DISCOVERED =
                "dev.titusmoore.bluetooth.le.ACTION_GATT_SERVICES_DISCOVERED"

        private const val STATE_DISCONNECTED = 0
        private const val STATE_CONNECTED = 2
    }
}
