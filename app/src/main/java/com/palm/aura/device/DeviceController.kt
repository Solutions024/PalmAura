package com.palm.aura.device

import android.content.Context
import android.os.Handler
import android.util.Log
import com.api.stream.*
import com.api.stream.bean.CaptureFrame
import com.api.stream.bean.ClientPalmOutput
import com.api.stream.bean.ImageInstance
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
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * Controls the palm scanning device lifecycle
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
    private val palmCaptureListener = AtomicReference<PalmCaptureListener?>(null)

    // Device state
    private val device = AtomicReference<IDevice?>(null)
    private val isDeviceOpen = AtomicBoolean(false)
    private val isRunning = AtomicBoolean(false)
    private val isPaused = AtomicBoolean(false)
    private val isPalmClientCreated = AtomicBoolean(false)
    private val activeStreamType = AtomicReference(StreamType.IR)

    // Algorithm state
    enum class AlgorithmStatus { DISABLED, ENABLED, INITIALIZING }
    private val algorithmStatus = AtomicReference(AlgorithmStatus.DISABLED)

    // Thresholds
    private val rgbRecognitionThreshold = AtomicReference(0f)
    private val irRecognitionThreshold = AtomicReference(0f)

    // Palm data
    private val leftPalm = AtomicReference<Palm?>(null)
    private val rightPalm = AtomicReference<Palm?>(null)

    init {
        Log.d(TAG, "Initialized DeviceController with model path: $modelPath")
    }

    // region Public API

    /**
     * Enables the palm recognition algorithm on the connected device.
     *
     * @throws IllegalStateException if device is not connected or already enabled
     */
    @Throws(IllegalStateException::class)
    fun enablePalmRecognition() {
        val currentDevice = device.get() ?: throw IllegalStateException("Device not connected")

        if (algorithmStatus.get() != AlgorithmStatus.DISABLED) {
            Log.w(TAG, "Algorithm already ${algorithmStatus.get()}")
            return
        }

        algorithmStatus.set(AlgorithmStatus.INITIALIZING)

        try {
            val veinShine = currentDevice as? IVeinshine
                ?: throw IllegalStateException("Device doesn't support IVeinshine interface")

            Log.d(TAG, "Enabling algorithm on device: ${veinShine.deviceInfo}")

            val result = veinShine.enableDimPalm(modelPath).also {
                algorithmStatus.set(if (it == 0) AlgorithmStatus.ENABLED else AlgorithmStatus.DISABLED)
            }

            if (result != 0) {
                throw IllegalStateException("Algorithm initialization failed with code: $result")
            }

            Log.i(TAG, "Algorithm enabled successfully. Version: ${veinShine.algorithmVersion}")
            initializePalmClient(veinShine)
        } catch (e: Exception) {
            algorithmStatus.set(AlgorithmStatus.DISABLED)
            Log.e(TAG, "Algorithm initialization failed", e)
            throw e
        }
    }

    fun isDeviceOpen(): Boolean {
        return isDeviceOpen.get()
    }

    fun getDeviceId(): String? {
        return (device.get() as? IVeinshine)?.deviceInfo?.serial_num
    }

    /**
     * Opens the device for scanning operations.
     *
     * @param callback Callback to notify about operation result
     */
    fun openDevice(callback: DeviceOpenCallback) {
        if (isDeviceOpen.get() && device.get() != null) {
            Log.d(TAG, "Device already open")
            mainHandler.post { callback.onDeviceOpenSuccess() }
            return
        }

        closeDeviceIfNeeded()
        resetDeviceState()

        Log.d(TAG, "Creating new device")
        Device.create(context, OpenDeviceListener(callback), DevicePermissionListener())
    }

    /**
     * Starts the palm scanning process.
     */
    fun startScan() {
        val currentDevice = device.get() ?: run {
            Log.e(TAG, "Cannot start scan - device is null")
            return
        }

        try {
            Log.i(TAG, "Starting palm scan")
            startStream()

            // Small delay to ensure stream initialization
            Thread.sleep(STREAM_INIT_DELAY_MS)

            val result = (currentDevice as IVeinshine).capturePalm(palmCallback, CAPTURE_TIMEOUT_MS)
            Log.d(TAG, "Palm capture initiated with result: $result")

            if (result != 0) {
                Log.e(TAG, "Palm capture failed with error: $result")
                stopStream()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error starting palm scan", e)
            stopStream()
        }
    }

    /**
     * Stops the scanning process and releases resources.
     */
    fun stopScan() {
        if (device.get() == null) {
            Log.d(TAG, "Device already null, no need to stop scan")
            return
        }

        Log.i(TAG, "Stopping palm scan")
        stopStream()
        closeDevice()
    }

    fun findMatchingFeatureId(frame: CaptureFrame): ClientPalmOutput? {
        Log.d(TAG, "Invoking findMatchingFeatureId() with frame: RGB[${frame.rgbCols}x${frame.rgbRows}], IR[${frame.irCols}x${frame.irRows}]")
        Log.d(TAG, "RGB Feature: ${frame.rgbFeature}")
        Log.d(TAG, "IR Feature: ${frame.irFeature}")
        Log.d(TAG, "Device class: ${device::class.java.name}")

        val deviceRef = device
        val veinShine = (deviceRef as? AtomicReference<*>)?.get() as? IVeinshine

        if (veinShine == null) {
            Log.e(TAG, "Device is not an IVeinshine or not initialized properly")
            return null
        }

        val rgbInstance = ImageInstance(frame.rgbCols, frame.rgbRows, frame.rgbData, ImageInstance.ImageFormat.IMG_3C8BIT)
        val irInstance = ImageInstance(frame.irCols, frame.irRows, frame.irData, ImageInstance.ImageFormat.IMG_1C8BIT)

        val result = veinShine.queryFeatureIdFromServer(rgbInstance, frame.rgbFeature, irInstance, frame.irFeature)

        if (result != null) {
            Log.i(TAG, "Matching feature ID found: ${result.featureId}")
        } else {
            Log.w(TAG, "No matching feature ID found")
        }

        return result
    }

    fun registerPalm(palm: Palm): ClientPalmOutput? {
        Log.d(TAG, "registerPalm() called with palm: $palm")

        val frameData = palm.frameData
        if (frameData == null) {
            Log.w(TAG, "registerPalm() - frameData is null")
            return null
        }

        Log.d(TAG, "Creating RGB image instance")
        val rgbInstance = createImageInstance(
            frameData.rgbCols,
            frameData.rgbRows,
            frameData.rgbData,
            ImageInstance.ImageFormat.IMG_3C8BIT
        )

        Log.d(TAG, "Creating IR image instance")
        val irInstance = createImageInstance(
            frameData.irCols,
            frameData.irRows,
            frameData.irData,
            ImageInstance.ImageFormat.IMG_1C8BIT
        )

        val deviceRef = device
        val veinShine = (deviceRef as? AtomicReference<*>)?.get() as? IVeinshine

        if (veinShine == null) {
            Log.e(TAG, "Device is not an IVeinshine or not initialized properly")
            return null
        }

        Log.d(TAG, "Calling veinShine.registerToServer()")
        val result = veinShine.registerToServer(
            rgbInstance,
            palm.getRgbFeature(),
            irInstance,
            palm.getIrFeature()
        )

        Log.d(TAG, "registerPalm() - registration result: $result")
        return result
    }


    /**
     * Performs a forceful reset of all device state and resources.
     */
    fun forceReset() {
        Log.w(TAG, "Performing force reset of device")

        isRunning.set(false)
        cleanupStreamThread()
        cleanupDevice()
        resetDeviceState()

        // Add delay before allowing reopening
        try {
            Thread.sleep(FORCE_RESET_DELAY_MS)
        } catch (e: InterruptedException) {
            Log.e(TAG, "Force reset interrupted", e)
            Thread.currentThread().interrupt()
        }

        Log.i(TAG, "Force reset completed")
    }

    /**
     * Releases all resources associated with this controller.
     */
    fun release() {
        Log.i(TAG, "Releasing DeviceController resources")
        stopScan()
        shutdownExecutor()
        Log.i(TAG, "DeviceController resources released")
    }

    // endregion

    // region Private Helpers

    private fun initializePalmClient(veinShine: IVeinshine) {
        val clientCreated = veinShine.createPalmClient(
            palmServer.serverCompanyId,
            palmServer.serverSn,
            palmServer.serverIp,
            palmServer.serverPort,
            palmServer.serverHostname
        )

        isPalmClientCreated.set(clientCreated)
        Log.d(TAG, "Palm client initialized: $clientCreated")
    }

    private fun openDevice(
        device: IDevice,
        deviceIndex: Int,
        runningDevices: Map<Long, IDevice>?,
        deviceType: UsbMapTable.DeviceType
    ) {
        device.open(object : IOpenCallback {
            override fun onOpenSuccess() {
                isDeviceOpen.set(true)
                if (deviceIndex == PRIMARY_DEVICE_INDEX) {
                    Log.i(TAG, "Device opened successfully")
                    this@DeviceController.device.set(device)
                    try {
                        enablePalmRecognition()
                    } catch (e: Exception) {
                        Log.e(TAG, "Palm recognition failed", e)
                    }
                }
            }

            override fun onOpenFail(errorCode: Int) {
                Log.e(TAG, "Device open failed with code: $errorCode")
            }

            override fun onDownloadProgress(progress: Int) {
                Log.d(TAG, "Download progress: $progress%")
            }

            override fun onDownloadSuccess() {
                Log.i(TAG, "Download completed")
            }

            override fun onDownloadPrepare() {
                Log.d(TAG, "Download preparation started")
            }
        })
    }

    private fun closeDeviceIfNeeded() {
        device.get()?.let {
            try {
                Log.d(TAG, "Closing previous device")
                Device.close(it)
            } catch (e: Exception) {
                Log.e(TAG, "Error closing device", e)
            }
        }
    }

    private fun closeDevice() {
        device.get() ?: run {
            Log.d(TAG, "Device already null")
            return
        }

        stopStreamIfRunning()

        try {
            Log.d(TAG, "Closing device")
            Device.close(device.get()!!)
            Log.i(TAG, "Device closed")
        } catch (e: Exception) {
            Log.e(TAG, "Error closing device", e)
        } finally {
            resetDeviceState()
        }
    }

    private fun startStream() {
        setLedMode(LedMode.RED_BLUE_BREATH)
        stopStreamIfRunning()

        device.get()?.let { currentDevice ->
            streamThread = createStreamThread(currentDevice).apply {
                name = "PalmStreamThread"
                start()
            }
            setLedMode(LedMode.BLUE_ON)
            Log.d(TAG, "Stream started")
        } ?: Log.e(TAG, "Cannot start stream - device is null")
    }

    private fun stopStreamIfRunning() {
        streamThread?.takeIf { it.isAlive }?.let { thread ->
            Log.d(TAG, "Stopping stream thread")
            isRunning.set(false)

            try {
                thread.join(STREAM_STOP_TIMEOUT_MS)
                if (thread.isAlive) {
                    Log.w(TAG, "Thread not stopped, interrupting")
                    thread.interrupt()
                }
            } catch (e: InterruptedException) {
                Log.e(TAG, "Stream stop interrupted", e)
                Thread.currentThread().interrupt()
            }
        }
    }

    private fun createStreamThread(device: IDevice): Thread {
        return Thread {
            Log.d(TAG, "Stream thread started")

            if (activeStreamType.get() == StreamType.INVALID_STREAM_TYPE) {
                Log.e(TAG, "Invalid stream type")
                return@Thread
            }

            var stream: IStream? = null
            var frames: Frames? = null

            try {
                stream = device.createStream(activeStreamType.get()) ?: run {
                    Log.e(TAG, "Stream creation failed")
                    return@Thread
                }

                frames = stream.allocateFrames()
                Log.d(TAG, "Frames allocated")

                val startResult = stream.start()
                if (startResult != 0) {
                    Log.e(TAG, "Stream start failed with code: $startResult")
                    return@Thread
                }

                Log.i(TAG, "Stream started successfully")
                isRunning.set(true)

                while (isRunning.get()) {
                    if (isPaused.get()) {
                        Thread.sleep(STREAM_PAUSE_SLEEP_MS)
                    }
                    // Main stream processing would go here
                }
            } catch (e: InterruptedException) {
                Log.w(TAG, "Stream interrupted", e)
                Thread.currentThread().interrupt()
            } catch (e: Exception) {
                Log.e(TAG, "Stream error", e)
            } finally {
                Log.d(TAG, "Cleaning up stream")
                clearPalmData()
                stream?.let {
                    try {
                        it.stop()
                        device.destroyStream(it)
                    } catch (e: Exception) {
                        Log.e(TAG, "Stream cleanup error", e)
                    }
                }
            }
            Log.d(TAG, "Stream thread exiting")
        }
    }

    private fun stopStream() {
        setLedMode(LedMode.RED_BLUE_BREATH)
        isRunning.set(false)
        stopStreamIfRunning()
        clearPalmData()
        setLedMode(LedMode.OFF)
        Log.i(TAG, "Stream stopped")
    }

    private fun cleanupStreamThread() {
        streamThread?.let { thread ->
            if (thread.isAlive) {
                thread.interrupt()
                try {
                    thread.join(1000)
                } catch (e: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
            }
        }
        streamThread = null
    }

    private fun cleanupDevice() {
        device.get()?.let {
            try {
                setLedMode(LedMode.OFF)
                Device.close(it)
            } catch (e: Exception) {
                Log.e(TAG, "Device cleanup error", e)
            }
        }
        device.set(null)
    }

    private fun resetDeviceState() {
        setLedMode(LedMode.OFF)
        device.set(null)
        isDeviceOpen.set(false)
        algorithmStatus.set(AlgorithmStatus.DISABLED)
        isRunning.set(false)
        isPalmClientCreated.set(false)
        clearPalmData()
        Log.i(TAG, "Device state reset")
    }

    private fun clearPalmData() {
        leftPalm.set(null)
        rightPalm.set(null)
    }

    private fun shutdownExecutor() {
        try {
            deviceThread.shutdown()
            if (!deviceThread.awaitTermination(THREAD_SHUTDOWN_TIMEOUT_MS, TimeUnit.MILLISECONDS)) {
                deviceThread.shutdownNow()
            }
        } catch (e: InterruptedException) {
            deviceThread.shutdownNow()
            Thread.currentThread().interrupt()
        }
    }

    private fun setLedMode(mode: LedMode) {
        try {
            (device.get() as? IVeinshine)?.setLedMode(mode.value)
            Log.d(TAG, "LED mode set to ${mode.name}")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to set LED mode", e)
        }
    }

    // endregion

    // region Inner Classes

    private inner class OpenDeviceListener(private val callback: DeviceOpenCallback) : Device.DeviceListener {
        override fun onDeviceCreatedSuccess(
            device: IDevice,
            deviceIndex: Int,
            runningDevice: Map<Long, IDevice>?,
            deviceType: UsbMapTable.DeviceType
        ) {
            callback.onDeviceOpenStarting()
            Log.i(TAG, "Device created. Index=$deviceIndex, Type=$deviceType")
            deviceThread.execute {
                try {
                    openDevice(device, deviceIndex, runningDevice, deviceType)
                    mainHandler.post { callback.onDeviceOpenSuccess() }
                } catch (e: Exception) {
                    Log.e(TAG, "Device open failed", e)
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
            Log.d(TAG, "Device destroyed")
            resetDeviceState()
        }
    }

    private inner class DevicePermissionListener : DtUsbManager.DeviceStateListener {
        override fun onDevicePermissionGranted(dtUsbDevice: DtUsbDevice) {
            Log.d(TAG, "Permission granted for $dtUsbDevice")
        }

        override fun onDevicePermissionDenied(dtUsbDevice: DtUsbDevice) {
            Log.w(TAG, "Permission denied for $dtUsbDevice")
        }

        override fun onAttached(dtUsbDevice: DtUsbDevice) {
            Log.d(TAG, "Device attached: $dtUsbDevice")
        }

        override fun onDetached(dtUsbDevice: DtUsbDevice?) {
            if (dtUsbDevice == null) {
                Log.e(TAG, "Device detached (null)")
                mainHandler.post {
                    device.set(null)
                    isDeviceOpen.set(false)
                }
                return
            }

            Log.w(TAG, "Device detached: $dtUsbDevice")
            mainHandler.post { forceReset() }
        }
    }

    private fun createImageInstance(
        cols: Int,
        rows: Int,
        data: ByteArray,
        format: ImageInstance.ImageFormat
    ) = ImageInstance(cols, rows, data, format)

    private val palmCallback = object : ICapturePalmCallback {
        override fun onCaptureFrame(captureFrame: CaptureFrame?) {
            if (captureFrame?.rgbFeature == null || captureFrame.irFeature == null) {
                Log.d(TAG, "Invalid capture frame")
                return
            }

            palmCaptureListener.get()?.let { listener ->
                try {
                    val veinShine = device.get() as? IVeinshine
                    rgbRecognitionThreshold.set(veinShine?.getRecognitionThreshold(EnumRecognitionType.RGB) ?: 0f)
                    irRecognitionThreshold.set(veinShine?.getRecognitionThreshold(EnumRecognitionType.IR) ?: 0f)
                    listener.onPalmCaptured(captureFrame)
                } catch (e: Exception) {
                    Log.e(TAG, "Capture frame processing error", e)
                }
            } ?: Log.d(TAG, "No capture listener set")
        }

        override fun onCapturePalmHint(hint: Hint) {
            if (hint != Hint.NO_PALM_DETECTED) {
                palmCaptureListener.get()?.onPalmHint(hint)
                Log.d(TAG, "Capture hint: $hint")
            }
        }
    }

    private enum class LedMode(val value: Int) {
        OFF(0),
        BLUE_ON(20),
        RED_BLUE_BREATH(17)
    }

    // endregion

    // region Interfaces

    interface DeviceOpenCallback {
        fun onDeviceOpenSuccess()
        fun onDeviceOpenFailed()
        fun onDeviceOpenStarting()
    }

    interface PalmCaptureListener {
        fun onPalmCaptured(captureFrame: CaptureFrame)
        fun onPalmHint(hint: Hint)
    }

    // endregion

    // region Getters/Setters

    fun setPalmCaptureListener(listener: PalmCaptureListener?) {
        this.palmCaptureListener.set(listener)
    }

    fun setActiveStreamType(streamType: StreamType) {
        this.activeStreamType.set(streamType)
        Log.d(TAG, "Stream type set to: $streamType")
    }

    fun getAlgorithmStatus(): AlgorithmStatus = algorithmStatus.get()
    fun isPalmClientCreated(): Boolean = isPalmClientCreated.get()
    fun isDeviceDefined(): Boolean = device.get() != null

    fun pauseStream() {
        isPaused.set(true)
        Log.d(TAG, "Stream paused")
    }

    fun resumeStream() {
        isPaused.set(false)
        Log.d(TAG, "Stream resumed")
    }

    // endregion

    companion object {
        private const val TAG = "DeviceController"
        private const val CAPTURE_TIMEOUT_MS = 500000
        private const val STREAM_PAUSE_SLEEP_MS = 2500L
        private const val FORCE_RESET_DELAY_MS = 500L
        private const val STREAM_INIT_DELAY_MS = 500L
        private const val STREAM_STOP_TIMEOUT_MS = 2000L
        private const val THREAD_SHUTDOWN_TIMEOUT_MS = 1000L
        private const val PRIMARY_DEVICE_INDEX = 1
    }
}