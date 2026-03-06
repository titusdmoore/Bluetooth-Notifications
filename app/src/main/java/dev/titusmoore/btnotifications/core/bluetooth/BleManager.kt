package dev.titusmoore.btnotifications.core.bluetooth.BleManager

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.mutableStateListOf

class BleManager(private val context: Context) {
    private val bluetoothManager: BluetoothManager =
            context.getSystemService(BluetoothManager::class.java)
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager.getAdapter()
    private var scanning = false

    val leBtDevices = mutableStateListOf<BluetoothDevice>()

    private val leScanCallback: ScanCallback =
            object : ScanCallback() {
                override fun onScanResult(callbackType: Int, result: ScanResult) {
                    super.onScanResult(callbackType, result)

                    if (leBtDevices.indexOf(result.device) == -1) {
                        leBtDevices.add(result.device)
                    }
                }
            }

    fun scanLeDevices() {
        if (!scanning) {
            Handler(Looper.getMainLooper())
                    .postDelayed(
                            {
                                scanning = false
                                bluetoothAdapter?.bluetoothLeScanner?.stopScan(leScanCallback)
                            },
                            10000
                    )

            scanning = true
            bluetoothAdapter?.bluetoothLeScanner?.startScan(leScanCallback)
        } else {

            scanning = false
            bluetoothAdapter?.bluetoothLeScanner?.stopScan(leScanCallback)
        }
    }

    fun verifyBluetoothEnabled() {
        if (bluetoothAdapter == null) {
            // Device doesn't support Bluetooth
        }
    }
}
