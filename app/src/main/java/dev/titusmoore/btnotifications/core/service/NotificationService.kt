package dev.titusmoore.btnotifications.core.service.notification

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import dev.titusmoore.btnotifications.core.data.getPairedDevice
import dev.titusmoore.btnotifications.core.service.ble.BleService
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private const val TAG = "NOTIFY_SERVICE"

class NotificationService : NotificationListenerService() {
    private var bleService: BleService? = null
    private var connected: Boolean = false
    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val blServiceConnection: ServiceConnection =
            object : ServiceConnection {
                override fun onServiceConnected(componentName: ComponentName, service: IBinder) {
                    bleService = (service as BleService.LocalBinder).getService()

                    bleService?.let { bluetooth ->
                        if (!bluetooth.initialize()) {
                            Log.e("ERROR", "Unable to initialize device")
                        }

                        serviceScope.launch {
                            getPairedDevice(this@NotificationService).collect { address ->
                                address?.let { bluetooth.connect(address, false) }
                            }
                        }
                    }
                }

                override fun onServiceDisconnected(componentName: ComponentName) {
                    bleService = null
                }
            }

    override fun onCreate() {
        super.onCreate()

        val gattServiceIntent = Intent(this, BleService::class.java)
        bindService(gattServiceIntent, blServiceConnection, Context.BIND_AUTO_CREATE)
    }

    override fun onDestroy() {
        super.onDestroy()
        unbindService(blServiceConnection)
    }

    override fun onListenerConnected() {
        connected = true
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (connected && bleService != null && bleService!!.gattConnected()) {
            bleService!!.sendData(
                    "Hello, World".toByteArray(),
                    UUID.fromString("00001815-0000-1000-8000-00805f9b34fb"),
                    UUID.fromString("00002a56-0000-1000-8000-00805f9b34fb")
            )

            Log.d(TAG, sbn.getPackageName())
        }
    }
}
