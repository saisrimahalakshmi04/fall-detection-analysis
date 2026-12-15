package com.example.simats.data.health

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.health.connect.HealthConnectException
import android.health.connect.HealthConnectManager
import android.health.connect.ReadRecordsRequestUsingFilters
import android.health.connect.ReadRecordsResponse
import android.health.connect.TimeInstantRangeFilter
import android.health.connect.datatypes.BloodPressureRecord
import android.health.connect.datatypes.BodyTemperatureRecord
import android.health.connect.datatypes.HeartRateRecord
import android.health.connect.datatypes.Metadata
import android.health.connect.datatypes.OxygenSaturationRecord
import android.health.connect.datatypes.Record
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.OutcomeReceiver
import android.os.ParcelUuid
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.text.SimpleDateFormat
import java.time.Instant
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlin.math.pow

enum class HealthConnectAvailability {
    AVAILABLE_GRANTED,
    AVAILABLE_NEEDS_PERMISSION,
    UNSUPPORTED_OR_UNAVAILABLE,
}

data class DiscoveredBleHealthDevice(
    val name: String,
    val address: String,
    val serviceSummary: String,
)

data class CapturedSensorReading(
    val heartRate: Int? = null,
    val spO2: Int? = null,
    val bpSystolic: Int? = null,
    val bpDiastolic: Int? = null,
    val temperatureCelsius: Double? = null,
    val deviceName: String,
    val sourceType: String = "DEVICE",
    val recordedAt: String,
    val clientReadingId: String,
    val notes: String = "",
)

data class HealthSensorStatus(
    val bluetoothSupported: Boolean = false,
    val bluetoothEnabled: Boolean = false,
    val hasBluetoothPermissions: Boolean = false,
    val isScanning: Boolean = false,
    val discoveredDevices: List<DiscoveredBleHealthDevice> = emptyList(),
    val connectedDeviceName: String = "",
    val connectedDeviceAddress: String = "",
    val connectionMessage: String = "No physical sensor connected. Enter readings manually or connect a compatible BLE monitor.",
    val healthConnectAvailability: HealthConnectAvailability = HealthConnectAvailability.UNSUPPORTED_OR_UNAVAILABLE,
    val healthConnectMessage: String = "Checking Health Connect availability...",
    val isSyncingHealthConnect: Boolean = false,
)

class HealthSensorManager(context: Context) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor()

    private val bluetoothManager: BluetoothManager? =
        appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? get() = bluetoothManager?.adapter

    private var leScanner: BluetoothLeScanner? = null
    private var activeGatt: BluetoothGatt? = null
    private var scanCallback: ScanCallback? = null

    private var onBleReadingCaptured: ((CapturedSensorReading) -> Unit)? = null

    private val _status = MutableStateFlow(HealthSensorStatus())
    val status: StateFlow<HealthSensorStatus> = _status.asStateFlow()

    companion object {
        val UUID_HEART_RATE_SERVICE: UUID = UUID.fromString("0000180d-0000-1000-8000-00805f9b34fb")
        val UUID_HEART_RATE_MEASUREMENT: UUID = UUID.fromString("00002a37-0000-1000-8000-00805f9b34fb")

        val UUID_PULSE_OXIMETER_SERVICE: UUID = UUID.fromString("00001822-0000-1000-8000-00805f9b34fb")
        val UUID_PLX_SPOT_CHECK: UUID = UUID.fromString("00002a5e-0000-1000-8000-00805f9b34fb")
        val UUID_PLX_CONTINUOUS: UUID = UUID.fromString("00002a5f-0000-1000-8000-00805f9b34fb")

        val UUID_BLOOD_PRESSURE_SERVICE: UUID = UUID.fromString("00001810-0000-1000-8000-00805f9b34fb")
        val UUID_BLOOD_PRESSURE_MEASUREMENT: UUID = UUID.fromString("00002a35-0000-1000-8000-00805f9b34fb")

        val UUID_THERMOMETER_SERVICE: UUID = UUID.fromString("00001809-0000-1000-8000-00805f9b34fb")
        val UUID_TEMPERATURE_MEASUREMENT: UUID = UUID.fromString("00002a1c-0000-1000-8000-00805f9b34fb")

        val UUID_CCCD: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

        fun requiredBluetoothPermissions(): Array<String> {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                arrayOf(
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_CONNECT,
                )
            } else {
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
            }
        }

        fun requiredHealthConnectPermissions(): Array<String> {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                arrayOf(
                    "android.permission.health.READ_HEART_RATE",
                    "android.permission.health.READ_OXYGEN_SATURATION",
                    "android.permission.health.READ_BLOOD_PRESSURE",
                    "android.permission.health.READ_BODY_TEMPERATURE",
                )
            } else {
                emptyArray()
            }
        }
    }

    fun setOnBleReadingListener(listener: ((CapturedSensorReading) -> Unit)?) {
        onBleReadingCaptured = listener
    }

    fun refreshCapabilities() {
        val adapter = bluetoothAdapter
        val btSupported = adapter != null &&
            appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)
        val btEnabled = adapter?.isEnabled == true
        val hasBtPerms = hasAllPermissions(requiredBluetoothPermissions())

        val (hcAvail, hcMsg) = inspectHealthConnectAvailability()

        val connMsg = when {
            _status.value.connectedDeviceName.isNotBlank() ->
                "Connected to ${_status.value.connectedDeviceName}"
            !btSupported ->
                "Bluetooth LE not supported on this device. Manual health logging is enabled."
            !btEnabled ->
                "Bluetooth is turned off. Turn on Bluetooth to pair a wearable/oximeter, or record manually."
            !hasBtPerms ->
                "Grant Bluetooth permission to scan for compatible health sensors."
            else ->
                "Ready to scan for BLE Heart Rate, SpO₂, Blood Pressure, or Thermometer devices."
        }

        _status.update {
            it.copy(
                bluetoothSupported = btSupported,
                bluetoothEnabled = btEnabled,
                hasBluetoothPermissions = hasBtPerms,
                connectionMessage = connMsg,
                healthConnectAvailability = hcAvail,
                healthConnectMessage = hcMsg,
            )
        }
    }

    private fun hasAllPermissions(perms: Array<String>): Boolean {
        if (perms.isEmpty()) return false
        return perms.all { perm ->
            ContextCompat.checkSelfPermission(appContext, perm) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun inspectHealthConnectAvailability(): Pair<HealthConnectAvailability, String> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val hcMgr = appContext.getSystemService(HealthConnectManager::class.java)
            if (hcMgr == null) {
                return HealthConnectAvailability.UNSUPPORTED_OR_UNAVAILABLE to
                    "Health Connect service is not available on this device."
            }
            val grantedAny = requiredHealthConnectPermissions().any { perm ->
                ContextCompat.checkSelfPermission(appContext, perm) == PackageManager.PERMISSION_GRANTED
            }
            return if (grantedAny) {
                HealthConnectAvailability.AVAILABLE_GRANTED to
                    "Health Connect connected. Tap Sync to import recorded wearable measurements."
            } else {
                HealthConnectAvailability.AVAILABLE_NEEDS_PERMISSION to
                    "Health Connect supported (Android 14+). Grant health permissions to sync wearable data."
            }
        }
        val legacyInstalled = try {
            appContext.packageManager.getPackageInfo("com.google.android.apps.healthdata", 0)
            true
        } catch (_: Exception) {
            false
        }
        return if (legacyInstalled) {
            HealthConnectAvailability.AVAILABLE_NEEDS_PERMISSION to
                "Health Connect app detected. Direct background sync requires Android 14+; open Health Connect or log manually."
        } else {
            HealthConnectAvailability.UNSUPPORTED_OR_UNAVAILABLE to
                "Health Connect requires Android 14+ or the Health Connect app. Use BLE sensors or manual entry."
        }
    }

    fun buildHealthConnectManageIntent(): Intent? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                Intent(HealthConnectManager.ACTION_MANAGE_HEALTH_PERMISSIONS).apply {
                    putExtra(Intent.EXTRA_PACKAGE_NAME, appContext.packageName)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            } else {
                Intent("android.health.connect.action.HEALTH_HOME_SETTINGS").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    @SuppressLint("MissingPermission")
    fun startBleScan() {
        refreshCapabilities()
        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled || !hasAllPermissions(requiredBluetoothPermissions())) {
            return
        }
        stopBleScan()

        val foundMap = LinkedHashMap<String, DiscoveredBleHealthDevice>()
        // Include bonded BLE health devices if identifiable
        try {
            adapter.bondedDevices?.forEach { device ->
                if (device.type == BluetoothDevice.DEVICE_TYPE_LE || device.type == BluetoothDevice.DEVICE_TYPE_DUAL) {
                    val safeName = device.name?.takeIf { it.isNotBlank() } ?: "Paired Sensor (${device.address})"
                    foundMap[device.address] = DiscoveredBleHealthDevice(
                        name = safeName,
                        address = device.address,
                        serviceSummary = "Paired BLE Device",
                    )
                }
            }
        } catch (_: SecurityException) {}

        _status.update {
            it.copy(
                isScanning = true,
                discoveredDevices = foundMap.values.toList(),
                connectionMessage = "Scanning for compatible BLE health monitors (10s)...",
            )
        }

        val scanner = adapter.bluetoothLeScanner ?: run {
            _status.update {
                it.copy(
                    isScanning = false,
                    connectionMessage = "BLE scanner unavailable on this device.",
                )
            }
            return
        }
        leScanner = scanner

        val filters = listOf(
            ScanFilter.Builder().setServiceUuid(ParcelUuid(UUID_HEART_RATE_SERVICE)).build(),
            ScanFilter.Builder().setServiceUuid(ParcelUuid(UUID_PULSE_OXIMETER_SERVICE)).build(),
            ScanFilter.Builder().setServiceUuid(ParcelUuid(UUID_BLOOD_PRESSURE_SERVICE)).build(),
            ScanFilter.Builder().setServiceUuid(ParcelUuid(UUID_THERMOMETER_SERVICE)).build(),
        )
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        val cb = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val dev = result.device ?: return
                val addr = dev.address ?: return
                val devName = try {
                    dev.name?.takeIf { it.isNotBlank() } ?: result.scanRecord?.deviceName ?: "BLE Health Sensor"
                } catch (_: SecurityException) {
                    "BLE Health Sensor"
                }
                val uuids = result.scanRecord?.serviceUuids.orEmpty().map { it.uuid }
                val summary = buildServiceSummary(uuids)
                foundMap[addr] = DiscoveredBleHealthDevice(
                    name = devName,
                    address = addr,
                    serviceSummary = summary,
                )
                _status.update { state ->
                    state.copy(discoveredDevices = foundMap.values.toList())
                }
            }

            override fun onScanFailed(errorCode: Int) {
                _status.update {
                    it.copy(
                        isScanning = false,
                        connectionMessage = "BLE scan failed (code $errorCode). You can still record measurements manually.",
                    )
                }
            }
        }
        scanCallback = cb

        try {
            scanner.startScan(filters, settings, cb)
            mainHandler.postDelayed({ stopBleScan() }, 10_000L)
        } catch (e: Exception) {
            _status.update {
                it.copy(
                    isScanning = false,
                    connectionMessage = "Unable to start BLE scan: ${e.message ?: "Permission/Bluetooth error"}",
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun stopBleScan() {
        val cb = scanCallback ?: return
        scanCallback = null
        try {
            leScanner?.stopScan(cb)
        } catch (_: Exception) {}
        _status.update { state ->
            val msg = if (state.connectedDeviceName.isNotBlank()) {
                "Connected to ${state.connectedDeviceName}"
            } else if (state.discoveredDevices.isEmpty()) {
                "No compatible BLE health sensors found nearby. Connect a device or record manually."
            } else {
                "Found ${state.discoveredDevices.size} BLE health device(s). Tap to connect."
            }
            state.copy(isScanning = false, connectionMessage = msg)
        }
    }

    @SuppressLint("MissingPermission")
    fun connectToDevice(deviceInfo: DiscoveredBleHealthDevice) {
        stopBleScan()
        disconnectBle()
        val adapter = bluetoothAdapter ?: return
        if (!hasAllPermissions(requiredBluetoothPermissions())) return

        val device = try {
            adapter.getRemoteDevice(deviceInfo.address)
        } catch (_: Exception) {
            _status.update { it.copy(connectionMessage = "Invalid Bluetooth device address.") }
            return
        }

        _status.update {
            it.copy(connectionMessage = "Connecting to ${deviceInfo.name}...")
        }

        val subscribeQueue = ArrayDeque<BluetoothGattCharacteristic>()

        activeGatt = device.connectGatt(
            appContext,
            false,
            object : BluetoothGattCallback() {
                override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                    if (newState == BluetoothProfile.STATE_CONNECTED) {
                        _status.update {
                            it.copy(
                                connectedDeviceName = deviceInfo.name,
                                connectedDeviceAddress = deviceInfo.address,
                                connectionMessage = "Connected to ${deviceInfo.name} · Discovering health services...",
                            )
                        }
                        try {
                            gatt.discoverServices()
                        } catch (_: SecurityException) {}
                    } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                        _status.update {
                            it.copy(
                                connectedDeviceName = "",
                                connectedDeviceAddress = "",
                                connectionMessage = "${deviceInfo.name} disconnected.",
                            )
                        }
                        try {
                            gatt.close()
                        } catch (_: Exception) {}
                    }
                }

                override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                    if (status != BluetoothGatt.GATT_SUCCESS) return
                    subscribeQueue.clear()
                    listOf(
                        UUID_HEART_RATE_SERVICE to UUID_HEART_RATE_MEASUREMENT,
                        UUID_PULSE_OXIMETER_SERVICE to UUID_PLX_CONTINUOUS,
                        UUID_PULSE_OXIMETER_SERVICE to UUID_PLX_SPOT_CHECK,
                        UUID_BLOOD_PRESSURE_SERVICE to UUID_BLOOD_PRESSURE_MEASUREMENT,
                        UUID_THERMOMETER_SERVICE to UUID_TEMPERATURE_MEASUREMENT,
                    ).forEach { (svcUuid, charUuid) ->
                        gatt.getService(svcUuid)?.getCharacteristic(charUuid)?.let {
                            subscribeQueue.addLast(it)
                        }
                    }

                    if (subscribeQueue.isEmpty()) {
                        _status.update {
                            it.copy(connectionMessage = "Connected to ${deviceInfo.name}, no standard health profiles exposed.")
                        }
                    } else {
                        _status.update {
                            it.copy(connectionMessage = "Listening for live readings from ${deviceInfo.name}...")
                        }
                        enableNextCharacteristic(gatt, subscribeQueue)
                    }
                }

                override fun onDescriptorWrite(
                    gatt: BluetoothGatt,
                    descriptor: BluetoothGattDescriptor,
                    status: Int,
                ) {
                    enableNextCharacteristic(gatt, subscribeQueue)
                }

                @Deprecated("Deprecated in API 33")
                override fun onCharacteristicChanged(
                    gatt: BluetoothGatt,
                    characteristic: BluetoothGattCharacteristic,
                ) {
                    handleCharacteristicPayload(deviceInfo.name, characteristic.uuid, characteristic.value)
                }

                override fun onCharacteristicChanged(
                    gatt: BluetoothGatt,
                    characteristic: BluetoothGattCharacteristic,
                    value: ByteArray,
                ) {
                    handleCharacteristicPayload(deviceInfo.name, characteristic.uuid, value)
                }
            },
        )
    }

    @SuppressLint("MissingPermission")
    private fun enableNextCharacteristic(
        gatt: BluetoothGatt,
        queue: ArrayDeque<BluetoothGattCharacteristic>,
    ) {
        val next = queue.removeFirstOrNull() ?: return
        try {
            gatt.setCharacteristicNotification(next, true)
            val cccd = next.getDescriptor(UUID_CCCD)
            if (cccd != null) {
                val props = next.properties
                val enableVal = if ((props and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0) {
                    BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
                } else {
                    BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    gatt.writeDescriptor(cccd, enableVal)
                } else {
                    @Suppress("DEPRECATION")
                    cccd.value = enableVal
                    @Suppress("DEPRECATION")
                    gatt.writeDescriptor(cccd)
                }
            } else {
                enableNextCharacteristic(gatt, queue)
            }
        } catch (_: Exception) {
            enableNextCharacteristic(gatt, queue)
        }
    }

    private fun handleCharacteristicPayload(deviceName: String, uuid: UUID, data: ByteArray?) {
        if (data == null || data.isEmpty()) return
        val nowTs = currentDbTimestamp()
        val parsed: CapturedSensorReading? = when (uuid) {
            UUID_HEART_RATE_MEASUREMENT -> parseHeartRateGatt(data, deviceName, nowTs)
            UUID_PLX_CONTINUOUS, UUID_PLX_SPOT_CHECK -> parsePulseOximeterGatt(data, deviceName, nowTs)
            UUID_BLOOD_PRESSURE_MEASUREMENT -> parseBloodPressureGatt(data, deviceName, nowTs)
            UUID_TEMPERATURE_MEASUREMENT -> parseThermometerGatt(data, deviceName, nowTs)
            else -> null
        }
        if (parsed != null) {
            onBleReadingCaptured?.invoke(parsed)
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnectBle() {
        try {
            activeGatt?.disconnect()
            activeGatt?.close()
        } catch (_: Exception) {}
        activeGatt = null
        _status.update {
            it.copy(
                connectedDeviceName = "",
                connectedDeviceAddress = "",
                connectionMessage = "Sensor disconnected. You can reconnect or enter measurements manually.",
            )
        }
    }

    suspend fun syncFromHealthConnect(): Result<List<CapturedSensorReading>> = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            return@withContext Result.failure(
                IllegalStateException("Health Connect direct sync requires Android 14 or newer."),
            )
        }
        val hcMgr = appContext.getSystemService(HealthConnectManager::class.java)
            ?: return@withContext Result.failure(IllegalStateException("Health Connect service unavailable."))

        val hasAnyPerm = requiredHealthConnectPermissions().any { perm ->
            ContextCompat.checkSelfPermission(appContext, perm) == PackageManager.PERMISSION_GRANTED
        }
        if (!hasAnyPerm) {
            return@withContext Result.failure(
                IllegalStateException("Grant Health Connect permissions before syncing."),
            )
        }

        _status.update { it.copy(isSyncingHealthConnect = true) }
        return@withContext try {
            val end = Instant.now()
            val start = end.minusSeconds(7L * 24L * 3600L)
            val range = TimeInstantRangeFilter.Builder().setStartTime(start).setEndTime(end).build()
            val captured = ArrayList<CapturedSensorReading>()

            if (ContextCompat.checkSelfPermission(appContext, "android.permission.health.READ_HEART_RATE") == PackageManager.PERMISSION_GRANTED) {
                val hrs = readHcRecords(hcMgr, HeartRateRecord::class.java, range)
                hrs.forEach { rec ->
                    val sample = rec.samples.lastOrNull() ?: return@forEach
                    val bpm = sample.beatsPerMinute.toInt()
                    if (bpm in 25..240) {
                        val (srcType, devName) = resolveHcOrigin(rec.metadata)
                        captured.add(
                            CapturedSensorReading(
                                heartRate = bpm,
                                deviceName = devName,
                                sourceType = srcType,
                                recordedAt = formatInstantDb(sample.time),
                                clientReadingId = "hc_hr_${rec.metadata.id}",
                                notes = "Imported from Health Connect",
                            )
                        )
                    }
                }
            }

            if (ContextCompat.checkSelfPermission(appContext, "android.permission.health.READ_OXYGEN_SATURATION") == PackageManager.PERMISSION_GRANTED) {
                val oxs = readHcRecords(hcMgr, OxygenSaturationRecord::class.java, range)
                oxs.forEach { rec ->
                    val pct = rec.percentage.value.toInt()
                    if (pct in 50..100) {
                        val (srcType, devName) = resolveHcOrigin(rec.metadata)
                        captured.add(
                            CapturedSensorReading(
                                spO2 = pct,
                                deviceName = devName,
                                sourceType = srcType,
                                recordedAt = formatInstantDb(rec.time),
                                clientReadingId = "hc_spo2_${rec.metadata.id}",
                                notes = "Imported from Health Connect",
                            )
                        )
                    }
                }
            }

            if (ContextCompat.checkSelfPermission(appContext, "android.permission.health.READ_BLOOD_PRESSURE") == PackageManager.PERMISSION_GRANTED) {
                val bps = readHcRecords(hcMgr, BloodPressureRecord::class.java, range)
                bps.forEach { rec ->
                    val sys = rec.systolic.inMillimetersOfMercury.toInt()
                    val dia = rec.diastolic.inMillimetersOfMercury.toInt()
                    if (sys in 50..260 && dia in 30..160 && sys > dia) {
                        val (srcType, devName) = resolveHcOrigin(rec.metadata)
                        captured.add(
                            CapturedSensorReading(
                                bpSystolic = sys,
                                bpDiastolic = dia,
                                deviceName = devName,
                                sourceType = srcType,
                                recordedAt = formatInstantDb(rec.time),
                                clientReadingId = "hc_bp_${rec.metadata.id}",
                                notes = "Imported from Health Connect",
                            )
                        )
                    }
                }
            }

            if (ContextCompat.checkSelfPermission(appContext, "android.permission.health.READ_BODY_TEMPERATURE") == PackageManager.PERMISSION_GRANTED) {
                val temps = readHcRecords(hcMgr, BodyTemperatureRecord::class.java, range)
                temps.forEach { rec ->
                    val c = rec.temperature.inCelsius
                    if (c in 30.0..44.0) {
                        val (srcType, devName) = resolveHcOrigin(rec.metadata)
                        captured.add(
                            CapturedSensorReading(
                                temperatureCelsius = kotlin.math.round(c * 10.0) / 10.0,
                                deviceName = devName,
                                sourceType = srcType,
                                recordedAt = formatInstantDb(rec.time),
                                clientReadingId = "hc_temp_${rec.metadata.id}",
                                notes = "Imported from Health Connect",
                            )
                        )
                    }
                }
            }

            _status.update { it.copy(isSyncingHealthConnect = false) }
            Result.success(captured)
        } catch (e: Exception) {
            _status.update { it.copy(isSyncingHealthConnect = false) }
            Result.failure(e)
        }
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private suspend fun <T : Record> readHcRecords(
        hcMgr: HealthConnectManager,
        clazz: Class<T>,
        range: TimeInstantRangeFilter,
    ): List<T> = suspendCancellableCoroutine { cont ->
        val req = ReadRecordsRequestUsingFilters.Builder(clazz)
            .setTimeRangeFilter(range)
            .setAscending(false)
            .setPageSize(25)
            .build()
        hcMgr.readRecords(
            req,
            executor,
            object : OutcomeReceiver<ReadRecordsResponse<T>, HealthConnectException> {
                override fun onResult(result: ReadRecordsResponse<T>) {
                    if (cont.isActive) cont.resume(result.records)
                }

                override fun onError(error: HealthConnectException) {
                    if (cont.isActive) cont.resume(emptyList())
                }
            },
        )
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun resolveHcOrigin(metadata: Metadata): Pair<String, String> {
        val isManual = metadata.recordingMethod == Metadata.RECORDING_METHOD_MANUAL_ENTRY
        val sourceType = if (isManual) "MANUAL" else "DEVICE"
        val dev = metadata.device
        val devLabel = listOfNotNull(
            dev?.manufacturer?.takeIf { it.isNotBlank() },
            dev?.model?.takeIf { it.isNotBlank() },
        ).joinToString(" ").ifBlank {
            if (isManual) "Health Connect (Manual)" else "Health Connect Sensor"
        }
        return sourceType to devLabel
    }

    private fun buildServiceSummary(uuids: List<UUID>): String {
        val labels = buildList {
            if (UUID_HEART_RATE_SERVICE in uuids) add("Heart Rate")
            if (UUID_PULSE_OXIMETER_SERVICE in uuids) add("SpO₂")
            if (UUID_BLOOD_PRESSURE_SERVICE in uuids) add("Blood Pressure")
            if (UUID_THERMOMETER_SERVICE in uuids) add("Thermometer")
        }
        return if (labels.isNotEmpty()) labels.joinToString(" · ") else "BLE Health Sensor"
    }

    private fun parseHeartRateGatt(data: ByteArray, deviceName: String, ts: String): CapturedSensorReading? {
        val flags = data[0].toInt() and 0xFF
        val is16Bit = (flags and 0x01) != 0
        val bpm = if (is16Bit && data.size >= 3) {
            ((data[2].toInt() and 0xFF) shl 8) or (data[1].toInt() and 0xFF)
        } else if (data.size >= 2) {
            data[1].toInt() and 0xFF
        } else {
            return null
        }
        if (bpm !in 25..240) return null
        return CapturedSensorReading(
            heartRate = bpm,
            deviceName = deviceName,
            sourceType = "DEVICE",
            recordedAt = ts,
            clientReadingId = "ble_hr_${UUID.randomUUID()}",
            notes = "BLE Heart Rate Service",
        )
    }

    private fun parsePulseOximeterGatt(data: ByteArray, deviceName: String, ts: String): CapturedSensorReading? {
        if (data.size < 5) return null
        val spo2Raw = decodeSFloat(data[1], data[2])?.toInt() ?: return null
        val prRaw = decodeSFloat(data[3], data[4])?.toInt()
        if (spo2Raw !in 50..100) return null
        val validHr = prRaw?.takeIf { it in 25..240 }
        return CapturedSensorReading(
            heartRate = validHr,
            spO2 = spo2Raw,
            deviceName = deviceName,
            sourceType = "DEVICE",
            recordedAt = ts,
            clientReadingId = "ble_plx_${UUID.randomUUID()}",
            notes = "BLE Pulse Oximeter Service",
        )
    }

    private fun parseBloodPressureGatt(data: ByteArray, deviceName: String, ts: String): CapturedSensorReading? {
        if (data.size < 7) return null
        val flags = data[0].toInt() and 0xFF
        val isKpa = (flags and 0x01) != 0
        val factor = if (isKpa) 7.50062 else 1.0
        val sys = decodeSFloat(data[1], data[2])?.let { (it * factor).toInt() } ?: return null
        val dia = decodeSFloat(data[3], data[4])?.let { (it * factor).toInt() } ?: return null
        if (sys !in 50..260 || dia !in 30..160 || sys <= dia) return null
        var offset = 7
        if ((flags and 0x02) != 0) offset += 7 // Timestamp present
        val pr = if ((flags and 0x04) != 0 && data.size >= offset + 2) {
            decodeSFloat(data[offset], data[offset + 1])?.toInt()?.takeIf { it in 25..240 }
        } else {
            null
        }
        return CapturedSensorReading(
            heartRate = pr,
            bpSystolic = sys,
            bpDiastolic = dia,
            deviceName = deviceName,
            sourceType = "DEVICE",
            recordedAt = ts,
            clientReadingId = "ble_bp_${UUID.randomUUID()}",
            notes = "BLE Blood Pressure Service",
        )
    }

    private fun parseThermometerGatt(data: ByteArray, deviceName: String, ts: String): CapturedSensorReading? {
        if (data.size < 5) return null
        val flags = data[0].toInt() and 0xFF
        val isFahrenheit = (flags and 0x01) != 0
        val rawFloat = decodeFloat32(data[1], data[2], data[3], data[4]) ?: return null
        val celsius = if (isFahrenheit) (rawFloat - 32.0) * 5.0 / 9.0 else rawFloat
        val rounded = kotlin.math.round(celsius * 10.0) / 10.0
        if (rounded !in 30.0..44.0) return null
        return CapturedSensorReading(
            temperatureCelsius = rounded,
            deviceName = deviceName,
            sourceType = "DEVICE",
            recordedAt = ts,
            clientReadingId = "ble_temp_${UUID.randomUUID()}",
            notes = "BLE Health Thermometer Service",
        )
    }

    private fun decodeSFloat(b0: Byte, b1: Byte): Double? {
        val raw = ((b1.toInt() and 0xFF) shl 8) or (b0.toInt() and 0xFF)
        if (raw == 0x07FF || raw == 0x0800 || raw == 0x07FE || raw == 0x0802) return null
        var mantissa = raw and 0x0FFF
        if (mantissa >= 0x0800) mantissa -= 0x1000
        var exponent = (raw shr 12) and 0x0F
        if (exponent >= 0x08) exponent -= 0x10
        return mantissa * 10.0.pow(exponent.toDouble())
    }

    private fun decodeFloat32(b0: Byte, b1: Byte, b2: Byte, b3: Byte): Double? {
        val raw = ByteBuffer.wrap(byteArrayOf(b0, b1, b2, b3)).order(ByteOrder.LITTLE_ENDIAN).int
        var mantissa = raw and 0x00FFFFFF
        if (mantissa == 0x007FFFFF || mantissa == 0x00800000) return null
        if (mantissa >= 0x00800000) mantissa -= 0x01000000
        val exponent = raw shr 24
        return mantissa * 10.0.pow(exponent.toDouble())
    }

    private fun currentDbTimestamp(): String {
        return SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ENGLISH).format(Date())
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun formatInstantDb(instant: Instant): String {
        return SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ENGLISH).format(Date.from(instant))
    }
}
