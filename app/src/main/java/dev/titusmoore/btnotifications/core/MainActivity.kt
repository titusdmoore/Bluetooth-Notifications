package dev.titusmoore.btnotifications.core

import android.Manifest
import android.bluetooth.BluetoothGattService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
import android.provider.Settings
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.titusmoore.btnotifications.core.bluetooth.BleManager.BleManager
import dev.titusmoore.btnotifications.core.service.ble.BleService
import dev.titusmoore.btnotifications.ui.theme.BTNotificationsTheme
import java.util.UUID

class MainActivity : ComponentActivity() {
    private var bluetoothService by mutableStateOf<BleService?>(null)
    private var connected: Boolean = false

    private val serviceConnection: ServiceConnection =
            object : ServiceConnection {
                override fun onServiceConnected(componentName: ComponentName, service: IBinder) {
                    bluetoothService = (service as BleService.LocalBinder).getService()
                    Log.d("SERVICE", "Service connected PREMATURE: $bluetoothService")
                    bluetoothService?.let { bluetooth ->
                        if (!bluetooth.initialize()) {
                            Log.e("ERROR", "Unable to initialize device")
                        }
                    }
                    Log.d("SERVICE", "Service connected: $bluetoothService")
                }

                override fun onServiceDisconnected(componentName: ComponentName) {
                    bluetoothService = null
                }
            }

    private val gattUpdateReceiver: BroadcastReceiver =
            object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    when (intent.action) {
                        BleService.ACTION_GATT_CONNECTED -> {
                            connected = true
                            Log.d("RANDOM_TEST", "Device Connected")
                        }
                        BleService.ACTION_GATT_DISCONNECTED -> {
                            connected = false
                            Log.d("RANDOM_TEST", "Device No Longer Connected")
                        }
                        BleService.ACTION_GATT_SERVICES_DISCOVERED -> {
                            Log.d("RANDOM_TEST", "Services Have been discovered")
                        }
                    }
                }
            }

    fun isNotificationListenerEnabled(context: Context): Boolean {
        val flat =
                Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        return flat?.contains(context.packageName) == true
    }

    override fun onResume() {
        super.onResume()
        registerReceiver(
                gattUpdateReceiver,
                makeGattUpdateIntentFilter(),
                Context.RECEIVER_NOT_EXPORTED
        )

        if (bluetoothService != null) {
            val result = bluetoothService!!.connect("", false)
        }
    }

    override fun onPause() {
        super.onPause()
        unregisterReceiver(gattUpdateReceiver)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val gattServiceIntent = Intent(this, BleService::class.java)
        bindService(gattServiceIntent, serviceConnection, Context.BIND_AUTO_CREATE)

        if (!isNotificationListenerEnabled(this)) {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            startActivity(intent)
        }

        enableEdgeToEdge()
        setContent {
            BTNotificationsTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    BluetoothControls(
                            bleService = bluetoothService,
                            modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        unbindService(serviceConnection)
    }

    private fun makeGattUpdateIntentFilter(): IntentFilter? {
        return IntentFilter().apply {
            addAction(BleService.ACTION_GATT_CONNECTED)
            addAction(BleService.ACTION_GATT_DISCONNECTED)
        }
    }
}

fun onClick(btManager: BleManager) {
    Log.d("Connection", "Scanning for devices")
}

@Composable
fun BluetoothControls(bleService: BleService?, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    var btManager = BleManager(ctx)
    var connectedGattServices = mutableListOf<BluetoothGattService>()
    val (selectedOption, onOptionSelected) = remember { mutableStateOf(0) }

    val permissionLauncher =
            rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestMultiplePermissions()
            ) { permissions ->
                val granted = permissions.values.all { it }
                if (granted) {
                    btManager.scanLeDevices()
                } else {
                    Log.d("Permissions", "Bluetooth permissions denied")
                }
            }

    Column(modifier = modifier) {
        Row {
            FilledTonalButton(
                    onClick = {
                        permissionLauncher.launch(
                                arrayOf(
                                        android.Manifest.permission.BLUETOOTH_SCAN,
                                        android.Manifest.permission.BLUETOOTH_CONNECT,
                                        android.Manifest.permission.ACCESS_FINE_LOCATION,
                                )
                        )
                    }
            ) { Text("Scan For Devices") }
            FilledTonalButton(
                    onClick = {
                        if (bleService != null) {
                            val services = bleService.fetchGattInformation()
                            Log.d("TESTING", services?.size.toString())
                            services?.forEach { service ->
                                Log.d("TESTING", service.uuid.toString())
                                service.characteristics.forEach { characteristic ->
                                    Log.d("TESTING", characteristic.uuid.toString())
                                }
                            }
                            bleService.sendData(
                                    "Hello, World".toByteArray(),
                                    UUID.fromString("00001815-0000-1000-8000-00805f9b34fb"),
                                    UUID.fromString("00002a56-0000-1000-8000-00805f9b34fb")
                            )
                        }
                    }
            ) { Text("Send Test") }
        }
        LazyColumn {
            items(btManager.leBtDevices) { device ->
                Surface(
                        onClick = {
                            if (bleService != null && device.address != null) {
                                bleService.connect(device.address, true)
                            }
                        }
                ) {
                    IconCard(
                            device.name ?: "Unknown Device",
                            "not-implement",
                            device.address ?: "Unknown Address"
                    )
                }
            }
        }
        if (connectedGattServices.size > 0) {
            Column(modifier.selectableGroup()) {
                connectedGattServices.forEachIndexed { index, service ->
                    Row(
                            Modifier.fillMaxWidth()
                                    .height(56.dp)
                                    .selectable(
                                            selected = (index == selectedOption),
                                            onClick = { onOptionSelected(index) },
                                            role = Role.RadioButton
                                    )
                                    .padding(horizontal = 16.dp),
                    ) {
                        RadioButton(selected = (index == selectedOption), onClick = null)
                        Text(text = service.uuid.toString())
                    }
                }
            }
        }
    }
}

@Composable
fun IconCard(title: String, icon: String, content: String) {
    OutlinedCard() {
        Row() {
            Column() {
                Text(text = title)
                Text(text = content)
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun IconCardPreview() {
    BTNotificationsTheme {
        IconCard(
                "My Testing Card",
                "not-implemented",
                "My text is rather cool, please connect to me."
        )
    }
}

@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
    Column { Text(text = "Hello $name!", modifier = modifier) }
}

@Preview(showBackground = true)
@Composable
fun GreetingPreview() {
    BTNotificationsTheme { Greeting("Android") }
}
