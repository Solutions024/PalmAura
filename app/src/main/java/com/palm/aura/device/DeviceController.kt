package com.palm.aura.device

import android.content.Context
import android.os.Handler
import android.util.Log
import com.api.stream.Device
import com.api.stream.Frames
import com.api.stream.ICapturePalmCallback
import com.api.stream.IDevice
import com.api.stream.IOpenCallback
import com.api.stream.IStream
import com.api.stream.StreamType
import com.api.stream.bean.CaptureFrame
import com.api.stream.enumclass.EnumRecognitionType
import com.api.stream.enumclass.Hint
import com.api.stream.manager.DtUsbDevice
import com.api.stream.manager.DtUsbManager
import com.api.stream.manager.UsbMapTable
import com.api.stream.veinshine.IVeinshine
import com.palm.aura.data.Palm
import com.palm.aura.utils.PalmServer
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Controls the palm scanning device lifecycle, including initialization,
 * streaming, recognition, and cleanup.
 */
class DeviceController(
    private val mainHandler: Handler,
    private val palmServer: PalmServer,
    private val modelPath: String,
    private val context: Context
) {
    // Thread management
    private var streamThread: Thread? = null
    private val deviceThread: ExecutorService = Executors.newSingleThreadExecutor()
    private var palmCaptureListener: PalmCaptureListener? = null

    // Data classes
    private var leftPalm: Palm? = null
    private var rightPalm: Palm? = null
    @Volatile private var rgbRecognitionThreshold: Float = 0f
    @Volatile private var irRecognitionThreshold: Float = 0f

    // Device status tracking
    @Volatile private var device: IDevice? = null
    private val isDeviceOpen = AtomicBoolean(false)
    private val isRunning = AtomicBoolean(false)
    private val isPaused = AtomicBoolean(false)
    private val isPalmClientCreated = AtomicBoolean(false)

    enum class AlgorithmStatus { DISABLED, ENABLED, INITIALIZING }
    @Volatile private var algorithmStatus = AlgorithmStatus.DISABLED
    private var activeStreamType = StreamType.IR

    init {
        Log.d(TAG, "Initialized DeviceController with model path: $modelPath")
    }

    /**
     * Enables the palm recognition algorithm on the connected device.
     *
     * @throws IllegalStateException if the device is not connected
     */
    fun enablePalmRecognition() {
        val currentDevice = device ?: throw IllegalStateException("Device is not connected")

        if (algorithmStatus != AlgorithmStatus.DISABLED) {
            Log.d(TAG, "Palm recognition algorithm already enabled or initializing")
            return
        }

        val veinShine = currentDevice as IVeinshine
        Log.d(TAG, "Device SN: ${veinShine.deviceInfo}")

        algorithmStatus = AlgorithmStatus.INITIALIZING
        val result = veinShine.enableDimPalm(modelPath)
        algorithmStatus = if (result == 0) AlgorithmStatus.ENABLED else AlgorithmStatus.DISABLED

        if (result == 0) {
            Log.d(TAG, "Palm recognition algorithm enabled successfully. Version: ${veinShine.algorithmVersion}")
            initializePalmClient(veinShine)
        } else {
            Log.e(TAG, "Palm recognition algorithm initialization failed with code: $result")
        }
    }

    /**
     * Initializes the palm client with server configuration.
     *
     * @param veinShine The VeinShine interface
     */
    private fun initializePalmClient(veinShine: IVeinshine) {
        val clientCreated = veinShine.createPalmClient(
            palmServer.serverCompanyId,
            palmServer.serverSn,
            palmServer.serverIp,
            palmServer.serverPort,
            palmServer.serverHostname
        )

        isPalmClientCreated.set(clientCreated)

        Log.d(TAG, "Palm client initialization: success=$clientCreated, " +
                "CompanyId=${palmServer.serverCompanyId}, " +
                "SN=${palmServer.serverSn}, " +
                "IP=${palmServer.serverIp}, " +
                "Port=${palmServer.serverPort}, " +
                "Hostname=${palmServer.serverHostname}")
    }

    /**
     * Opens a device with the provided callback.
     *
     * @param device The device to open
     * @param deviceIndex Device index
     * @param runningDevices Map of currently running devices
     * @param deviceType Type of device
     */
    private fun openDevice(
        device: IDevice,
        deviceIndex: Int,
        runningDevices: Map<Long, IDevice>?,
        deviceType: UsbMapTable.DeviceType
    ) {
        device.open(object : IOpenCallback {
            override fun onOpenSuccess() {
                isDeviceOpen.set(true)
                if (deviceIndex == 1) {
                    Log.d(TAG, "Device opened successfully with index: $deviceIndex")
                    this@DeviceController.device = device
                    try {
                        enablePalmRecognition()
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed to enable palm recognition: ${e.message}", e)
                    }
                }
            }

            override fun onOpenFail(errorCode: Int) {
                Log.e(TAG, "Failed to open device with error code: $errorCode")
            }

            override fun onDownloadProgress(progress: Int) {
                Log.d(TAG, "Download progress: $progress%")
            }

            override fun onDownloadSuccess() {
                Log.d(TAG, "Download completed successfully")
            }

            override fun onDownloadPrepare() {
                Log.d(TAG, "Download preparation started")
            }
        })
    }

    /**
     * Callback interface for device open operations.
     */
    interface DeviceOpenCallback {
        fun onDeviceOpenSuccess()
        fun onDeviceOpenFailed()
    }

    /**
     * Listener interface for palm capture.
     */
    interface PalmCaptureListener {
        fun onPalmCaptured(captureFrame: CaptureFrame)
        fun onPalmHint(hint: Hint)
    }

    /**
     * Initiates device opening process.
     *
     * @param callback Callback to notify about operation result
     */
    fun openDevice(callback: DeviceOpenCallback) {
        if (isDeviceOpen.get() && device != null) {
            Log.d(TAG, "Device already open, returning success")
            mainHandler.post { callback.onDeviceOpenSuccess() }
            return
        }

        // Ensure any previous instance is properly closed before opening
        closeDeviceIfNeeded()

        // Reset state before creating new device
        resetDeviceState()

        Log.d(TAG, "Creating new device")
        Device.create(context, OpenDeviceListener(callback), DevicePermissionListener())
    }

    /**
     * Closes the device if currently open.
     */
    private fun closeDeviceIfNeeded() {
        device?.let {
            try {
                Log.d(TAG, "Closing previously opened device")
                Device.close(it)
            } catch (e: Exception) {
                Log.e(TAG, "Error closing device: ${e.message}", e)
            }
        }
    }

    /**
     * Closes the device and releases all associated resources.
     */
    fun closeDevice() {
        if (device == null) {
            Log.d(TAG, "Device already null, nothing to close")
            return
        }

        stopStreamIfRunning()

        try {
            Log.d(TAG, "Closing device")
            Device.close(device!!)
            Log.d(TAG, "Device closed successfully")
        } catch (e: Exception) {
            Log.e(TAG, "Error while closing device: ${e.message}", e)
        } finally {
            resetDeviceState()
        }
    }

    /**
     * Controls the red/blue breathing LED mode.
     */
    fun turnRedBlueBreath() {
        try {
            (device as? IVeinshine)?.setLedMode(17)
            Log.d(TAG, "Set LED mode to red/blue breathing")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to set LED mode to red/blue breathing: ${e.message}", e)
        }
    }

    /**
     * Turns on the blue LED.
     */
    fun turnOnBlueLED() {
        try {
            (device as? IVeinshine)?.setLedMode(20)
            Log.d(TAG, "Blue LED turned on")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to turn on blue LED: ${e.message}", e)
        }
    }

    /**
     * Turns off all LEDs.
     */
    fun turnOffLED() {
        try {
            (device as? IVeinshine)?.setLedMode(0)
            Log.d(TAG, "All LEDs turned off")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to turn off LEDs: ${e.message}", e)
        }
    }

    /**
     * Listener for device creation events.
     */
    inner class OpenDeviceListener(private val callback: DeviceOpenCallback) : Device.DeviceListener {
        private val TAG = "OpenDeviceListener";
        override fun onDeviceCreatedSuccess(
            device: IDevice,
            deviceIndex: Int,
            runningDevice: Map<Long, IDevice>?,
            deviceType: UsbMapTable.DeviceType
        ) {
            Log.d(TAG, "Device created successfully. Index=$deviceIndex, Type=$deviceType")
            Log.d(TAG, "Running devices count: ${runningDevice?.size ?: 0}")

            deviceThread.execute {
                try {
                    Log.d(TAG, "Opening device in background thread")
                    openDevice(device, deviceIndex, runningDevice, deviceType)
                    Log.d(TAG, "Device opened, posting success callback")
                    mainHandler.post { callback.onDeviceOpenSuccess() }
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to open device: ${e.message}", e)
                    mainHandler.post { callback.onDeviceOpenFailed() }
                }
            }
        }

        override fun onDeviceCreateFailed(device: IDevice) {
            Log.e(TAG, "Device creation failed")
            resetDeviceState()
            mainHandler.post { callback.onDeviceOpenFailed() }
        }

        override fun onDeviceDestroy(device: IDevice) {
            Log.d(TAG, "Device destroyed, cleaning up state")
            resetDeviceState()
        }
    }

    /**
     * Listener for USB device permission and attachment events.
     */
    inner class DevicePermissionListener : DtUsbManager.DeviceStateListener {
        private val TAG_PERMISSION = "DevicePermissionListener";

        override fun onDevicePermissionGranted(dtUsbDevice: DtUsbDevice) {
            Log.d(TAG_PERMISSION, "Permission granted for device: $dtUsbDevice")
        }

        override fun onDevicePermissionDenied(dtUsbDevice: DtUsbDevice) {
            Log.w(TAG_PERMISSION, "Permission denied for device: $dtUsbDevice")
            mainHandler.post {
                // You could trigger a UI notification here if needed
            }
        }

        override fun onAttached(dtUsbDevice: DtUsbDevice) {
            Log.d(TAG_PERMISSION, "Device attached: $dtUsbDevice")
        }

        override fun onDetached(dtUsbDevice: DtUsbDevice) {
            Log.w(TAG_PERMISSION, "Device detached: $dtUsbDevice")
            mainHandler.post { this@DeviceController.forceReset() }
        }
    }

    /**
     * Starts the device stream for palm scanning.
     */
    private fun startStream() {
        turnRedBlueBreath()
        stopStreamIfRunning()

        val currentDevice = device
        if (currentDevice == null) {
            Log.e(TAG, "Cannot start stream - device is null")
            return
        }

        streamThread = createStreamThread(currentDevice)
        streamThread?.name = "PalmStreamThread"

        turnOnBlueLED()

        Log.d(TAG, "Stream started with thread ID: ${streamThread?.id}")
    }

    /**
     * Stops the stream if it's currently running.
     */
    private fun stopStreamIfRunning() {
        val currentThread = streamThread
        if (currentThread != null && currentThread.isAlive) {
            Log.d(TAG, "Stopping existing stream thread: ${currentThread.name} (ID: ${currentThread.id})")
            isRunning.set(false)

            try {
                // Give thread time to exit gracefully
                currentThread.join(2000)
                if (currentThread.isAlive) {
                    Log.w(TAG, "Stream thread did not exit gracefully, interrupting")
                    currentThread.interrupt()
                }
            } catch (e: InterruptedException) {
                Log.e(TAG, "Interrupted while waiting for stream thread to finish", e)
                Thread.currentThread().interrupt()
            }
        }
    }

    /**
     * Creates a thread for handling the device stream.
     *
     * @param device The device to stream from
     * @return A new thread for handling the stream
     */
    private fun createStreamThread(device: IDevice): Thread {
        val streamLock = Object()
        val streamReady = AtomicBoolean(false)

        val thread = Thread {
            Log.d(TAG, "Stream thread started")

            if (activeStreamType == StreamType.INVALID_STREAM_TYPE) {
                Log.e(TAG, "Invalid stream type specified")
                return@Thread
            }

            var stream: IStream? = null
            var frames: Frames? = null

            try {
                Log.d(TAG, "Creating stream with type: $activeStreamType")
                stream = device.createStream(activeStreamType)
                if (stream == null) {
                    Log.e(TAG, "Failed to create stream")
                    return@Thread
                }

                Log.d(TAG, "Allocating frames for the stream")
                frames = stream.allocateFrames()

                Log.d(TAG, "Starting the stream")
                val startResult = stream.start()
                if (startResult != 0) {
                    Log.e(TAG, "Failed to start stream with error code: $startResult")
                    return@Thread
                }

                Log.d(TAG, "Stream started successfully")

                // Signal that the stream is ready
                synchronized(streamLock) {
                    streamReady.set(true)
                    streamLock.notifyAll()
                }

                isRunning.set(true)

                while (isRunning.get()) {
                    if (isPaused.get()) {
                        Thread.sleep(STREAM_PAUSE_SLEEP_MS)
                    }
                }
            } catch (e: InterruptedException) {
                Log.w(TAG, "Stream thread interrupted", e)
                Thread.currentThread().interrupt()
            } catch (e: Exception) {
                Log.e(TAG, "Error in stream thread: ${e.message}", e)
            } finally {
                Log.d(TAG, "Cleaning up stream resources")
                clearPalmData()
                stream?.let {
                    try {
                        it.stop()
                        device.destroyStream(it)
                        Log.d(TAG, "Stream stopped and destroyed successfully")
                    } catch (e: Exception) {
                        Log.e(TAG, "Error while cleaning up stream: ${e.message}", e)
                    }
                }
            }
        }

        // Start the thread
        thread.start()

        // Wait for stream to be ready with timeout
        synchronized(streamLock) {
            if (!streamReady.get()) {
                try {
                    streamLock.wait(2000) // Wait up to 2 seconds
                } catch (e: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
            }
        }
        Log.d(TAG, "Stream thread exiting")
        return thread
    }

    /**
     * Clears palm data.
     */
    private fun clearPalmData() {
        rightPalm = null
        leftPalm = null
    }

    /**
     * Stops the stream and performs cleanup.
     */
    fun stopStream() {
        turnRedBlueBreath()
        isRunning.set(false)

        stopStreamIfRunning()
        clearPalmData()
        turnOffLED()

        Log.d(TAG, "Stream stopped and LED turned off")
    }

    /**
     * Starts the palm scanning process.
     */
    fun startScan() {
        val currentDevice = device
        if (currentDevice == null) {
            Log.e(TAG, "Cannot start scan - device is null")
            return
        }

        try {
            Log.d(TAG, "Starting palm scan")
            startStream()

            // Add a small delay to ensure stream is fully initialized
            try {
                Thread.sleep(500)
            } catch (e: InterruptedException) {
                Log.e(TAG, "Interrupted while waiting for stream initialization")
                Thread.currentThread().interrupt()
            }

            val result = (currentDevice as IVeinshine).capturePalm(palmCallback, CAPTURE_TIMEOUT_MS)
            Log.d(TAG, "Palm capture initiated with result: $result")

            if (result != 0) {
                Log.e(TAG, "Failed to start palm capture with error code: $result")
                stopStream()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error starting palm scan: ${e.message}", e)
            stopStream()
        }
    }

    /**
     * Stops the scanning process and releases resources.
     */
    fun stopScan() {
        if (device == null) {
            Log.d(TAG, "Device already null, no need to stop scan")
            return
        }

        Log.d(TAG, "Stopping palm scan")
        stopStream()
        closeDevice()
    }

    /**
     * Callback for palm capture events.
     */
    val palmCallback = object : ICapturePalmCallback {
        override fun onCaptureFrame(captureFrame: CaptureFrame?) {
            if (captureFrame?.rgbFeature == null || captureFrame.irFeature == null) {
                Log.d(TAG, "Received invalid or incomplete capture frame")
                return
            }

            val listener = palmCaptureListener
            if (listener == null) {
                Log.d(TAG, "Palm capture listener not set")
                return
            }

            try {
                val currentDevice = device as? IVeinshine
                rgbRecognitionThreshold = currentDevice?.getRecognitionThreshold(EnumRecognitionType.RGB) ?: 0f
                irRecognitionThreshold = currentDevice?.getRecognitionThreshold(EnumRecognitionType.IR) ?: 0f
                listener.onPalmCaptured(captureFrame)
            } catch (e: Exception) {
                Log.e(TAG, "Error processing capture frame: ${e.message}", e)
            }
        }

        override fun onCapturePalmHint(hint: Hint) {
            if (palmCaptureListener != null && hint != Hint.NO_PALM_DETECTED) {
                palmCaptureListener?.onPalmHint(hint)
                Log.d(TAG, "Palm capture hint: $hint")
            }
        }
    }

    /**
     * Sets the palm capture listener.
     */
    fun setPalmCaptureListener(listener: PalmCaptureListener) {
        this.palmCaptureListener = listener
    }

    /**
     * Resets the device state.
     */
    fun resetDeviceState() {
        (device as? IVeinshine)?.let {
            try {
                it.setLedMode(0) // Turn off LEDs
            } catch (e: Exception) {
                Log.e(TAG, "Error turning off LEDs during reset: ${e.message}", e)
            }
        }

        device = null
        isDeviceOpen.set(false)
        algorithmStatus = AlgorithmStatus.DISABLED
        isRunning.set(false)
        isPalmClientCreated.set(false)

        Log.d(TAG, "Device state reset")
    }

    /**
     * Performs a forceful reset of all device state and resources.
     */
    fun forceReset() {
        Log.d(TAG, "Performing force reset of device")

        // Stop running operations
        isRunning.set(false)

        // Stop and clean up stream thread
        val currentThread = streamThread
        if (currentThread != null && currentThread.isAlive) {
            try {
                currentThread.interrupt()
                currentThread.join(1000)
            } catch (e: Exception) {
                Log.e(TAG, "Error interrupting stream thread: ${e.message}", e)
            }
        }

        // Close device and clean up
        val currentDevice = device
        if (currentDevice != null) {
            try {
                (currentDevice as? IVeinshine)?.setLedMode(0)
                Device.close(currentDevice)
            } catch (e: Exception) {
                Log.e(TAG, "Error closing device during force reset: ${e.message}", e)
            }
        }

        // Reset all state variables
        device = null
        isDeviceOpen.set(false)
        algorithmStatus = AlgorithmStatus.DISABLED
        isRunning.set(false)
        isPalmClientCreated.set(false)
        streamThread = null
        clearPalmData()

        // Add a delay before allowing reopening
        try {
            Thread.sleep(FORCE_RESET_DELAY_MS)
        } catch (e: InterruptedException) {
            Log.e(TAG, "Sleep interrupted during force reset")
            Thread.currentThread().interrupt()
        }

        Log.d(TAG, "Force reset completed")
    }

    /**
     * Sets the active stream type.
     *
     * @param streamType The stream type to set
     */
    fun setActiveStreamType(streamType: StreamType) {
        this.activeStreamType = streamType
        Log.d(TAG, "Active stream type set to: $streamType")
    }

    /**
     * Gets the current algorithm status.
     *
     * @return Current algorithm status
     */
    fun getAlgorithmStatus(): AlgorithmStatus {
        return this.algorithmStatus
    }

    /**
     * Sets the algorithm status.
     *
     * @param status The algorithm status to set
     */
    fun setAlgorithmStatus(status: AlgorithmStatus) {
        this.algorithmStatus = status
        Log.d(TAG, "Algorithm status set to: $status")
    }

    /**
     * Checks if the palm client is created.
     *
     * @return true if the palm client is created, false otherwise
     */
    fun isPalmClientCreated(): Boolean {
        return isPalmClientCreated.get()
    }

    /**
     * Checks if the device is defined.
     *
     * @return true if the device is defined, false otherwise
     */
    fun isDeviceDefined(): Boolean {
        return device != null
    }

    /**
     * Pauses the stream processing.
     */
    fun pauseStream() {
        isPaused.set(true)
        Log.d(TAG, "Stream processing paused")
    }

    /**
     * Resumes the stream processing.
     */
    fun resumeStream() {
        isPaused.set(false)
        Log.d(TAG, "Stream processing resumed")
    }

    /**
     * Releases all resources associated with this controller.
     * Should be called when the controller is no longer needed.
     */
    fun release() {
        Log.d(TAG, "Releasing DeviceController resources")

        stopScan()
        deviceThread.shutdown()

        Log.d(TAG, "DeviceController resources released")
    }

    companion object {
        private const val TAG = "DeviceController"
        private const val CAPTURE_TIMEOUT_MS = 500000
        private const val STREAM_PAUSE_SLEEP_MS = 2500L
        private const val FORCE_RESET_DELAY_MS = 500L
    }
}