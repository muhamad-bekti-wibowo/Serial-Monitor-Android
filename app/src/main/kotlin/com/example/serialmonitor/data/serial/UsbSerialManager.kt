package com.example.serialmonitor.data.serial

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.serialmonitor.data.model.Parity
import com.example.serialmonitor.data.model.SerialConfig
import com.example.serialmonitor.data.model.SerialDeviceInfo
import com.example.serialmonitor.data.model.StopBits
import com.hoho.android.usbserial.driver.UsbSerialDriver
import com.hoho.android.usbserial.driver.UsbSerialPort
import com.hoho.android.usbserial.driver.UsbSerialProber
import com.hoho.android.usbserial.util.SerialInputOutputManager
import java.io.IOException

interface UsbSerialListener {
    fun onDevicesChanged()
    fun onPermissionResult(device: UsbDevice, granted: Boolean)
    fun onDataReceived(data: ByteArray)
    fun onSerialError(error: Throwable)
    fun onDeviceDetached(device: UsbDevice)
}

class UsbSerialManager(
    private val context: Context,
) {
    private val appContext = context.applicationContext
    private val usbManager: UsbManager? =
        appContext.getSystemService(Context.USB_SERVICE) as? UsbManager

    private var listener: UsbSerialListener? = null
    private var activePort: UsbSerialPort? = null
    private var activeDeviceId: Int? = null
    private var ioManager: SerialInputOutputManager? = null
    private var receiverRegistered = false

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            val device = intent.extractUsbDevice()
            when (action) {
                ACTION_USB_PERMISSION -> {
                    val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                    if (device != null) {
                        listener?.onPermissionResult(device, granted)
                    } else {
                        listener?.onDevicesChanged()
                    }
                }
                UsbManager.ACTION_USB_DEVICE_ATTACHED -> {
                    listener?.onDevicesChanged()
                }
                UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                    if (device != null && device.deviceId == activeDeviceId) {
                        disconnect()
                        listener?.onDeviceDetached(device)
                    }
                    listener?.onDevicesChanged()
                }
            }
        }
    }

    fun register(listener: UsbSerialListener) {
        this.listener = listener
        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(ACTION_USB_PERMISSION)
                addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
                addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
            }
            ContextCompat.registerReceiver(
                appContext,
                usbReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            receiverRegistered = true
        }
    }

    fun unregister() {
        if (receiverRegistered) {
            try {
                appContext.unregisterReceiver(usbReceiver)
            } catch (_: IllegalArgumentException) {
            }
            receiverRegistered = false
        }
        listener = null
    }

    fun listDevices(): List<SerialDeviceInfo> {
        val manager = usbManager ?: return emptyList()
        val drivers = UsbSerialProber.getDefaultProber().findAllDrivers(manager)
        return drivers.map { driver ->
            val dev = driver.device
            SerialDeviceInfo(
                deviceId = dev.deviceId,
                deviceName = dev.deviceName,
                productName = dev.productName.orEmpty().ifBlank { dev.deviceName },
                manufacturerName = dev.manufacturerName.orEmpty(),
                vendorId = dev.vendorId,
                productId = dev.productId,
                driverName = driver.javaClass.simpleName.removeSuffix("SerialDriver"),
                portCount = driver.ports.size,
                hasPermission = manager.hasPermission(dev),
            )
        }
    }

    fun findDriverByDeviceId(deviceId: Int): UsbSerialDriver? {
        val manager = usbManager ?: return null
        return UsbSerialProber.getDefaultProber()
            .findAllDrivers(manager)
            .firstOrNull { it.device.deviceId == deviceId }
    }

    fun hasPermission(device: UsbDevice): Boolean {
        return usbManager?.hasPermission(device) == true
    }

    fun requestPermission(device: UsbDevice) {
        val manager = usbManager ?: return
        val intent = Intent(ACTION_USB_PERMISSION).apply {
            setPackage(appContext.packageName)
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val pendingIntent = PendingIntent.getBroadcast(appContext, device.deviceId, intent, flags)
        manager.requestPermission(device, pendingIntent)
    }

    @Throws(IOException::class)
    fun connect(driver: UsbSerialDriver, portIndex: Int, config: SerialConfig) {
        disconnect()
        val manager = usbManager ?: throw IOException("USB Host service tidak tersedia pada perangkat ini")
        val port = driver.ports.getOrNull(portIndex)
            ?: throw IOException("Port serial #$portIndex tidak tersedia")
        val connection = manager.openDevice(driver.device)
            ?: throw IOException("Gagal membuka perangkat USB (periksa izin OTG)")

        try {
            port.open(connection)
            applyPortParameters(port, config)
            activePort = port
            activeDeviceId = driver.device.deviceId

            val managerIo = SerialInputOutputManager(port, object : SerialInputOutputManager.Listener {
                override fun onNewData(data: ByteArray) {
                    listener?.onDataReceived(data)
                }

                override fun onRunError(e: Exception) {
                    listener?.onSerialError(e)
                }
            })
            ioManager = managerIo
            managerIo.start()
        } catch (t: Throwable) {
            disconnect()
            if (t is IOException) throw t
            throw IOException("Gagal inisialisasi port serial: ${t.message}", t)
        }
    }

    @Throws(IOException::class)
    fun updateParameters(config: SerialConfig) {
        val port = activePort ?: return
        applyPortParameters(port, config)
    }

    private fun applyPortParameters(port: UsbSerialPort, config: SerialConfig) {
        port.setParameters(
            config.baudRate,
            config.dataBits,
            mapStopBits(config.stopBits),
            mapParity(config.parity),
        )
        try {
            port.dtr = config.dtr
        } catch (_: UnsupportedOperationException) {
        } catch (_: IOException) {
        }
        try {
            port.rts = config.rts
        } catch (_: UnsupportedOperationException) {
        } catch (_: IOException) {
        }
    }

    @Throws(IOException::class)
    fun write(data: ByteArray) {
        val port = activePort ?: throw IOException("Port serial belum terhubung")
        port.write(data, WRITE_TIMEOUT_MS)
    }

    fun disconnect() {
        ioManager?.listener = null
        ioManager?.stop()
        ioManager = null
        try {
            activePort?.close()
        } catch (_: IOException) {
        }
        activePort = null
        activeDeviceId = null
    }

    private fun mapStopBits(stopBits: StopBits): Int = when (stopBits) {
        StopBits.ONE -> UsbSerialPort.STOPBITS_1
        StopBits.ONE_AND_HALF -> UsbSerialPort.STOPBITS_1_5
        StopBits.TWO -> UsbSerialPort.STOPBITS_2
    }

    private fun mapParity(parity: Parity): Int = when (parity) {
        Parity.NONE -> UsbSerialPort.PARITY_NONE
        Parity.ODD -> UsbSerialPort.PARITY_ODD
        Parity.EVEN -> UsbSerialPort.PARITY_EVEN
        Parity.MARK -> UsbSerialPort.PARITY_MARK
        Parity.SPACE -> UsbSerialPort.PARITY_SPACE
    }

    private fun Intent.extractUsbDevice(): UsbDevice? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            getParcelableExtra(UsbManager.EXTRA_DEVICE)
        }
    }

    companion object {
        const val ACTION_USB_PERMISSION = "com.example.serialmonitor.USB_PERMISSION"
        private const val WRITE_TIMEOUT_MS = 2000
    }
}
