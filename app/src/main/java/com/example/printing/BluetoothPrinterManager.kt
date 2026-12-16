package com.example.printing

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.UUID

data class BtPrinterDevice(
    val name: String,
    val address: String,
    val isBonded: Boolean
)

sealed interface PrintResult {
    data object Success : PrintResult
    data object PermissionRequired : PrintResult
    data object NoBluetoothHardware : PrintResult
    data object BluetoothDisabled : PrintResult
    data object PrinterNotSelected : PrintResult
    data class Error(val message: String) : PrintResult
}

class BluetoothPrinterManager(private val context: Context) {

    companion object {
        private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    }

    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(BluetoothManager::class.java)

    private val bluetoothAdapter: BluetoothAdapter?
        get() = bluetoothManager?.adapter

    private val _discoveredDevices = MutableStateFlow<List<BtPrinterDevice>>(emptyList())
    val discoveredDevices: StateFlow<List<BtPrinterDevice>> = _discoveredDevices.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private var activeReceiver: BroadcastReceiver? = null

    fun requiredPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN
            )
        } else {
            emptyOfLegacyIfNotNeeded()
        }
    }

    private fun emptyOfLegacyIfNotNeeded(): Array<String> {
        // Legacy BLUETOOTH & BLUETOOTH_ADMIN are normal install-time permissions on Android <= 11
        return emptyArray()
    }

    fun hasBluetoothPermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.BLUETOOTH_SCAN
                ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun isBluetoothSupported(): Boolean = bluetoothAdapter != null

    fun isBluetoothEnabled(): Boolean = bluetoothAdapter?.isEnabled == true

    @SuppressLint("MissingPermission")
    fun getBondedPrinters(): List<BtPrinterDevice> {
        if (!hasBluetoothPermissions()) return emptyList()
        val adapter = bluetoothAdapter ?: return emptyList()
        return try {
            adapter.bondedDevices
                ?.map { device ->
                    BtPrinterDevice(
                        name = device.name ?: "Bluetooth Device",
                        address = device.address,
                        isBonded = true
                    )
                }
                ?.sortedBy { it.name }
                ?: emptyList()
        } catch (_: SecurityException) {
            emptyList()
        }
    }

    @SuppressLint("MissingPermission")
    fun startDiscovery() {
        if (!hasBluetoothPermissions()) return
        val adapter = bluetoothAdapter ?: return
        if (!adapter.isEnabled) return

        stopDiscovery()
        _discoveredDevices.value = getBondedPrinters()

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    BluetoothDevice.ACTION_FOUND -> {
                        val device: BluetoothDevice? =
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                intent.getParcelableExtra(
                                    BluetoothDevice.EXTRA_DEVICE,
                                    BluetoothDevice::class.java
                                )
                            } else {
                                @Suppress("DEPRECATION")
                                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                            }
                        device?.let { d ->
                            val item = BtPrinterDevice(
                                name = d.name ?: "Unnamed Printer",
                                address = d.address,
                                isBonded = d.bondState == BluetoothDevice.BOND_BONDED
                            )
                            val current = _discoveredDevices.value
                            if (current.none { it.address == item.address }) {
                                _discoveredDevices.value = current + item
                            }
                        }
                    }

                    BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                        _isScanning.value = false
                    }
                }
            }
        }

        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
        }
        try {
            ContextCompat.registerReceiver(
                context,
                receiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED
            )
            activeReceiver = receiver
            _isScanning.value = adapter.startDiscovery()
        } catch (_: Exception) {
            _isScanning.value = false
        }
    }

    @SuppressLint("MissingPermission")
    fun stopDiscovery() {
        try {
            if (hasBluetoothPermissions() && bluetoothAdapter?.isDiscovering == true) {
                bluetoothAdapter?.cancelDiscovery()
            }
        } catch (_: Exception) {
        }
        activeReceiver?.let {
            try {
                context.unregisterReceiver(it)
            } catch (_: Exception) {
            }
        }
        activeReceiver = null
        _isScanning.value = false
    }

    @SuppressLint("MissingPermission")
    suspend fun sendBytes(printerAddress: String, payload: ByteArray): PrintResult =
        withContext(Dispatchers.IO) {
            if (printerAddress.isBlank()) return@withContext PrintResult.PrinterNotSelected
            val adapter = bluetoothAdapter ?: return@withContext PrintResult.NoBluetoothHardware
            if (!hasBluetoothPermissions()) return@withContext PrintResult.PermissionRequired
            if (!adapter.isEnabled) return@withContext PrintResult.BluetoothDisabled

            var socket: BluetoothSocket? = null
            try {
                if (adapter.isDiscovering) {
                    adapter.cancelDiscovery()
                }
                val device = adapter.getRemoteDevice(printerAddress)
                socket = createSocketWithFallback(device)
                socket.connect()

                val output = socket.outputStream
                val chunkSize = 512
                var offset = 0
                while (offset < payload.size) {
                    val len = minOf(chunkSize, payload.size - offset)
                    output.write(payload, offset, len)
                    output.flush()
                    offset += len
                    Thread.sleep(20)
                }
                Thread.sleep(150)
                PrintResult.Success
            } catch (e: SecurityException) {
                PrintResult.PermissionRequired
            } catch (e: IOException) {
                PrintResult.Error(
                    e.message ?: "Could not connect to thermal printer. Check power & pairing."
                )
            } catch (e: Exception) {
                PrintResult.Error(e.message ?: "Unexpected printer error.")
            } finally {
                try {
                    socket?.close()
                } catch (_: IOException) {
                }
            }
        }

    @SuppressLint("MissingPermission")
    private fun createSocketWithFallback(device: BluetoothDevice): BluetoothSocket {
        return try {
            device.createRfcommSocketToServiceRecord(SPP_UUID)
        } catch (_: Exception) {
            val method = device.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
            method.invoke(device, 1) as BluetoothSocket
        }
    }
}
