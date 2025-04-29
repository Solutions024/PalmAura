package com.palm.aura.device;

import android.content.Context;
import android.os.Handler;
import android.util.Log;

import com.api.stream.Device;
import com.api.stream.Frames;
import com.api.stream.ICapturePalmCallback;
import com.api.stream.IDevice;
import com.api.stream.IOpenCallback;
import com.api.stream.IStream;
import com.api.stream.StreamType;
import com.api.stream.bean.CaptureFrame;
import com.api.stream.enumclass.EnumRecognitionType;
import com.api.stream.enumclass.Hint;
import com.api.stream.manager.DtUsbDevice;
import com.api.stream.manager.DtUsbManager;
import com.api.stream.manager.UsbMapTable;
import com.api.stream.veinshine.IVeinshine;
import com.palm.aura.data.Palm;
import com.palm.aura.utils.PalmServer;

import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Controls the palm scanning device lifecycle, including initialization,
 * streaming, recognition, and cleanup.
 */
public class DeviceController {
    private static final String TAG = "DeviceController";
    private static final int CAPTURE_TIMEOUT_MS = 500000;
    private static final int STREAM_PAUSE_SLEEP_MS = 2500;
    private static final int FORCE_RESET_DELAY_MS = 500;

    // Thread management
    private final Handler mainHandler;
    private Thread streamThread;
    private final ExecutorService deviceThread = Executors.newSingleThreadExecutor();
    private PalmCaptureListener palmCaptureListener;

    // Data classes
    private final PalmServer palmServer;
    private Palm leftPalm, rightPalm;
    private volatile float rgbRecognitionThreshold, irRecognitionThreshold;

    // Device status tracking
    private volatile IDevice device;
    private final AtomicBoolean isDeviceOpen = new AtomicBoolean(false);
    private final AtomicBoolean isRunning = new AtomicBoolean(false);
    private final AtomicBoolean isPaused = new AtomicBoolean(false);
    private final AtomicBoolean isPalmClientCreated = new AtomicBoolean(false);

    public enum AlgorithmStatus { DISABLED, ENABLED, INITIALIZING }
    private volatile AlgorithmStatus algorithmStatus = AlgorithmStatus.DISABLED;
    private StreamType activeStreamType = StreamType.IR;

    private final String modelPath;
    private final Context context;

    /**
     * Creates a new DeviceController.
     *
     * @param mainHandler Handler for posting callbacks to the main thread
     * @param palmServer Palm server configuration
     * @param modelPath Path to the palm recognition model
     * @param context Application context
     */
    public DeviceController(Handler mainHandler, PalmServer palmServer, String modelPath, Context context) {
        this.mainHandler = mainHandler;
        this.palmServer = palmServer;
        this.modelPath = modelPath;
        this.context = context;
        Log.d(TAG, "Initialized DeviceController with model path: " + modelPath);
    }

    /**
     * Enables the palm recognition algorithm on the connected device.
     *
     * @throws IllegalStateException if the device is not connected
     */
    public void enablePalmRecognition() {
        if (this.device == null) {
            throw new IllegalStateException("Device is not connected");
        }

        if (this.algorithmStatus != AlgorithmStatus.DISABLED) {
            Log.d(TAG, "Palm recognition algorithm already enabled or initializing");
            return;
        }

        IVeinshine veinShine = (IVeinshine) device;
        Log.d(TAG, "Device SN: " + veinShine.getDeviceInfo().toString());

        algorithmStatus = AlgorithmStatus.INITIALIZING;
        int result = veinShine.enableDimPalm(this.modelPath);
        algorithmStatus = (result == 0) ? AlgorithmStatus.ENABLED : AlgorithmStatus.DISABLED;

        if (result == 0) {
            Log.d(TAG, "Palm recognition algorithm enabled successfully. Version: " + veinShine.getAlgorithmVersion());
            initializePalmClient(veinShine);
        } else {
            Log.e(TAG, "Palm recognition algorithm initialization failed with code: " + result);
        }
    }

    /**
     * Initializes the palm client with server configuration.
     *
     * @param veinShine The VeinShine interface
     */
    private void initializePalmClient(IVeinshine veinShine) {
        boolean clientCreated = veinShine.createPalmClient(
                palmServer.getServerCompanyId(),
                palmServer.getServerSn(),
                palmServer.getServerIp(),
                palmServer.getServerPort(),
                palmServer.getServerHostname()
        );

        isPalmClientCreated.set(clientCreated);

        Log.d(TAG, String.format(
                "Palm client initialization: success=%b, CompanyId=%s, SN=%s, IP=%s, Port=%s, Hostname=%s",
                clientCreated,
                palmServer.getServerCompanyId(),
                palmServer.getServerSn(),
                palmServer.getServerIp(),
                palmServer.getServerPort(),
                palmServer.getServerHostname()
        ));
    }

    /**
     * Opens a device with the provided callback.
     *
     * @param device The device to open
     * @param deviceIndex Device index
     * @param runningDevices Map of currently running devices
     * @param deviceType Type of device
     */
    private void openDevice(IDevice device, int deviceIndex, Map<Long, IDevice> runningDevices, UsbMapTable.DeviceType deviceType) {
        device.open(new IOpenCallback() {
            @Override
            public void onOpenSuccess() {
                isDeviceOpen.set(true);
                if (deviceIndex == 1) {
                    Log.d(TAG, "Device opened successfully with index: " + deviceIndex);
                    DeviceController.this.device = device;
                    try {
                        enablePalmRecognition();
                    } catch (Exception e) {
                        Log.e(TAG, "Failed to enable palm recognition: " + e.getMessage(), e);
                    }
                }
            }

            @Override
            public void onOpenFail(int errorCode) {
                Log.e(TAG, "Failed to open device with error code: " + errorCode);
            }

            @Override
            public void onDownloadProgress(int progress) {
                Log.d(TAG, "Download progress: " + progress + "%");
            }

            @Override
            public void onDownloadSuccess() {
                Log.d(TAG, "Download completed successfully");
            }

            @Override
            public void onDownloadPrepare() {
                Log.d(TAG, "Download preparation started");
            }
        });
    }

    /**
     * Callback interface for device open operations.
     */
    public interface DeviceOpenCallback {
        void onDeviceOpenSuccess();
        void onDeviceOpenFailed();
    }

    /**
     * Listener interface for palm capture.
     */
    public interface PalmCaptureListener {
        void onPalmCaptured(CaptureFrame captureFrame);
        void onPalmHint(Hint hint);
    }

    /**
     * Initiates device opening process.
     *
     * @param callback Callback to notify about operation result
     */
    public void openDevice(DeviceOpenCallback callback) {
        if (isDeviceOpen.get() && device != null) {
            Log.d(TAG, "Device already open, returning success");
            mainHandler.post(callback::onDeviceOpenSuccess);
            return;
        }

        // Ensure any previous instance is properly closed before opening
        closeDeviceIfNeeded();

        // Reset state before creating new device
        resetDeviceState();

        Log.d(TAG, "Creating new device");
        Device.create(context, new OpenDeviceListener(callback), new DevicePermissionListener());
    }

    /**
     * Closes the device if currently open.
     */
    private void closeDeviceIfNeeded() {
        if (device != null) {
            try {
                Log.d(TAG, "Closing previously opened device");
                Device.close(device);
            } catch (Exception e) {
                Log.e(TAG, "Error closing device: " + e.getMessage(), e);
            }
        }
    }

    /**
     * Closes the device and releases all associated resources.
     */
    public void closeDevice() {
        if (device == null) {
            Log.d(TAG, "Device already null, nothing to close");
            return;
        }

        stopStreamIfRunning();

        try {
            Log.d(TAG, "Closing device");
            Device.close(device);
            Log.d(TAG, "Device closed successfully");
        } catch (Exception e) {
            Log.e(TAG, "Error while closing device: " + e.getMessage(), e);
        } finally {
            resetDeviceState();
        }
    }

    /**
     * Controls the red/blue breathing LED mode.
     */
    public void turnRedBlueBreath() {
        if (device != null) {
            try {
                ((IVeinshine) device).setLedMode(17);
                Log.d(TAG, "Set LED mode to red/blue breathing");
            } catch (Exception e) {
                Log.e(TAG, "Failed to set LED mode to red/blue breathing: " + e.getMessage(), e);
            }
        }
    }

    /**
     * Turns on the blue LED.
     */
    public void turnOnBlueLED() {
        if (device != null) {
            try {
                ((IVeinshine) device).setLedMode(20);
                Log.d(TAG, "Blue LED turned on");
            } catch (Exception e) {
                Log.e(TAG, "Failed to turn on blue LED: " + e.getMessage(), e);
            }
        }
    }

    /**
     * Turns off all LEDs.
     */
    public void turnOffLED() {
        if (device != null) {
            try {
                ((IVeinshine) device).setLedMode(0);
                Log.d(TAG, "All LEDs turned off");
            } catch (Exception e) {
                Log.e(TAG, "Failed to turn off LEDs: " + e.getMessage(), e);
            }
        }
    }

    /**
     * Listener for device creation events.
     */
    public class OpenDeviceListener implements Device.DeviceListener {
        private static final String TAG = "OpenDeviceListener";
        private final DeviceOpenCallback callback;

        public OpenDeviceListener(DeviceOpenCallback callback) {
            this.callback = callback;
        }

        @Override
        public void onDeviceCreatedSuccess(IDevice device, int deviceIndex, Map<Long, IDevice> runningDevice, UsbMapTable.DeviceType deviceType) {
            Log.d(TAG, "Device created successfully. Index=" + deviceIndex + ", Type=" + deviceType);
            Log.d(TAG, "Running devices count: " + (runningDevice != null ? runningDevice.size() : 0));

            deviceThread.execute(() -> {
                try {
                    Log.d(TAG, "Opening device in background thread");
                    openDevice(device, deviceIndex, runningDevice, deviceType);
                    Log.d(TAG, "Device opened, posting success callback");
                    mainHandler.post(callback::onDeviceOpenSuccess);
                } catch (Exception e) {
                    Log.e(TAG, "Failed to open device: " + e.getMessage(), e);
                    mainHandler.post(callback::onDeviceOpenFailed);
                }
            });
        }

        @Override
        public void onDeviceCreateFailed(IDevice device) {
            Log.e(TAG, "Device creation failed");
            resetDeviceState();
            mainHandler.post(callback::onDeviceOpenFailed);
        }

        @Override
        public void onDeviceDestroy(IDevice device) {
            Log.d(TAG, "Device destroyed, cleaning up state");
            resetDeviceState();
        }
    }

    /**
     * Listener for USB device permission and attachment events.
     */
    public class DevicePermissionListener implements DtUsbManager.DeviceStateListener {
        private static final String TAG = "DevicePermissionListener";

        @Override
        public void onDevicePermissionGranted(DtUsbDevice dtUsbDevice) {
            Log.d(TAG, "Permission granted for device: " + dtUsbDevice.toString());
        }

        @Override
        public void onDevicePermissionDenied(DtUsbDevice dtUsbDevice) {
            Log.w(TAG, "Permission denied for device: " + dtUsbDevice.toString());
            mainHandler.post(() -> {
                // You could trigger a UI notification here if needed
            });
        }

        @Override
        public void onAttached(DtUsbDevice dtUsbDevice) {
            Log.d(TAG, "Device attached: " + dtUsbDevice.toString());
        }

        @Override
        public void onDetached(DtUsbDevice dtUsbDevice) {
            Log.w(TAG, "Device detached: " + dtUsbDevice.toString());
            // Ensure complete cleanup on physical device removal
            mainHandler.post(DeviceController.this::forceReset);
        }
    }

    /**
     * Starts the device stream for palm scanning.
     */
    private void startStream() {
        turnRedBlueBreath();
        stopStreamIfRunning();

        if (device == null) {
            Log.e(TAG, "Cannot start stream - device is null");
            return;
        }

        streamThread = createStreamThread(device);
        streamThread.setName("PalmStreamThread");

        turnOnBlueLED();

        Log.d(TAG, "Stream started with thread ID: " + streamThread.getId());
    }

    /**
     * Stops the stream if it's currently running.
     */
    private void stopStreamIfRunning() {
        if (streamThread != null && streamThread.isAlive()) {
            Log.d(TAG, "Stopping existing stream thread: " + streamThread.getName() + " (ID: " + streamThread.getId() + ")");
            isRunning.set(false);

            try {
                // Give thread time to exit gracefully
                streamThread.join(2000);
                if (streamThread.isAlive()) {
                    Log.w(TAG, "Stream thread did not exit gracefully, interrupting");
                    streamThread.interrupt();
                }
            } catch (InterruptedException e) {
                Log.e(TAG, "Interrupted while waiting for stream thread to finish", e);
                Thread.currentThread().interrupt();
            }
        }
    }

    /**
     * Creates a thread for handling the device stream.
     *
     * @param device The device to stream from
     * @return A new thread for handling the stream
     */
    private Thread createStreamThread(IDevice device) {
        final Object streamLock = new Object();
        final AtomicBoolean streamReady = new AtomicBoolean(false);

        Thread thread = new Thread(() -> {
            Log.d(TAG, "Stream thread started");

            if (activeStreamType == StreamType.INVALID_STREAM_TYPE) {
                Log.e(TAG, "Invalid stream type specified");
                return;
            }

            IStream stream = null;
            Frames frames = null;

            try {
                Log.d(TAG, "Creating stream with type: " + activeStreamType);
                stream = device.createStream(activeStreamType);
                if (stream == null) {
                    Log.e(TAG, "Failed to create stream");
                    return;
                }

                Log.d(TAG, "Allocating frames for the stream");
                frames = stream.allocateFrames();

                Log.d(TAG, "Starting the stream");
                int startResult = stream.start();
                if (startResult != 0) {
                    Log.e(TAG, "Failed to start stream with error code: " + startResult);
                    return;
                }

                Log.d(TAG, "Stream started successfully");

                // Signal that the stream is ready
                synchronized (streamLock) {
                    streamReady.set(true);
                    streamLock.notifyAll();
                }

                isRunning.set(true);

                while (isRunning.get()) {
                    if (isPaused.get()) {
                        Thread.sleep(STREAM_PAUSE_SLEEP_MS);
                    }
                }
            } catch (InterruptedException e) {
                Log.w(TAG, "Stream thread interrupted", e);
                Thread.currentThread().interrupt();
            } catch (Exception e) {
                Log.e(TAG, "Error in stream thread: " + e.getMessage(), e);
            } finally {
                Log.d(TAG, "Cleaning up stream resources");
                clearPalmData();
                if (stream != null) {
                    try {
                        stream.stop();
                        device.destroyStream(stream);
                        Log.d(TAG, "Stream stopped and destroyed successfully");
                    } catch (Exception e) {
                        Log.e(TAG, "Error while cleaning up stream: " + e.getMessage(), e);
                    }
                }
            }
        });

        // Start the thread
        thread.start();

        // Wait for stream to be ready with timeout
        synchronized (streamLock) {
            if (!streamReady.get()) {
                try {
                    streamLock.wait(2000); // Wait up to 2 seconds
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }
        Log.d(TAG, "Stream thread exiting");
        return thread;
    }

    /**
     * Clears palm data.
     */
    private void clearPalmData() {
        rightPalm = leftPalm = null;
    }

    /**
     * Stops the stream and performs cleanup.
     */
    public void stopStream() {
        turnRedBlueBreath();
        isRunning.set(false);

        stopStreamIfRunning();
        clearPalmData();
        turnOffLED();

        Log.d(TAG, "Stream stopped and LED turned off");
    }

    /**
     * Starts the palm scanning process.
     */
    public void startScan() {
        if (device == null) {
            Log.e(TAG, "Cannot start scan - device is null");
            return;
        }

        try {
            Log.d(TAG, "Starting palm scan");
            startStream();

            // Add a small delay to ensure stream is fully initialized
            try {
                Thread.sleep(500);
            } catch (InterruptedException e) {
                Log.e(TAG, "Interrupted while waiting for stream initialization");
                Thread.currentThread().interrupt();
            }

            int result = ((IVeinshine) device).capturePalm(palmCallback, CAPTURE_TIMEOUT_MS);
            Log.d(TAG, "Palm capture initiated with result: " + result);

            if (result != 0) {
                Log.e(TAG, "Failed to start palm capture with error code: " + result);
                stopStream();
            }
        } catch (Exception e) {
            Log.e(TAG, "Error starting palm scan: " + e.getMessage(), e);
            stopStream();
        }
    }

    /**
     * Stops the scanning process and releases resources.
     */
    public void stopScan() {
        if (device == null) {
            Log.d(TAG, "Device already null, no need to stop scan");
            return;
        }

        Log.d(TAG, "Stopping palm scan");
        stopStream();
        closeDevice();
    }

    /**
     * Callback for palm capture events.
     */
    public final ICapturePalmCallback palmCallback = new ICapturePalmCallback() {
        @Override
        public void onCaptureFrame(CaptureFrame captureFrame) {
            if (captureFrame == null || captureFrame.rgbFeature == null || captureFrame.irFeature == null) {
                Log.d(TAG, "Received invalid or incomplete capture frame");
                return;
            }

            if (palmCaptureListener == null) {
                Log.d(TAG, "Palm capture listener not set");
                return;
            }

            try {
                rgbRecognitionThreshold = ((IVeinshine) device).getRecognitionThreshold(EnumRecognitionType.RGB);
                irRecognitionThreshold = ((IVeinshine) device).getRecognitionThreshold(EnumRecognitionType.IR);
                palmCaptureListener.onPalmCaptured(captureFrame);
            } catch (Exception e) {
                Log.e(TAG, "Error processing capture frame: " + e.getMessage(), e);
            }
        }

        @Override
        public void onCapturePalmHint(Hint hint) {
            if (palmCaptureListener != null && hint != Hint.NO_PALM_DETECTED) {
                palmCaptureListener.onPalmHint(hint);
                Log.d(TAG, "Palm capture hint: " + hint);
            }
        }
    };

    /**
     * Sets the palm capture listener.
     */
    public void setPalmCaptureListener(PalmCaptureListener listener) {
        this.palmCaptureListener = listener;
    }

    /**
     * Resets the device state.
     */
    public void resetDeviceState() {
        if (device != null && device instanceof IVeinshine) {
            try {
                ((IVeinshine) device).setLedMode(0); // Turn off LEDs
            } catch (Exception e) {
                Log.e(TAG, "Error turning off LEDs during reset: " + e.getMessage(), e);
            }
        }

        device = null;
        isDeviceOpen.set(false);
        algorithmStatus = AlgorithmStatus.DISABLED;
        isRunning.set(false);
        isPalmClientCreated.set(false);

        Log.d(TAG, "Device state reset");
    }

    /**
     * Performs a forceful reset of all device state and resources.
     */
    public void forceReset() {
        Log.d(TAG, "Performing force reset of device");

        // Stop running operations
        isRunning.set(false);

        // Stop and clean up stream thread
        if (streamThread != null && streamThread.isAlive()) {
            try {
                streamThread.interrupt();
                streamThread.join(1000);
            } catch (Exception e) {
                Log.e(TAG, "Error interrupting stream thread: " + e.getMessage(), e);
            }
        }

        // Close device and clean up
        if (device != null) {
            try {
                if (device instanceof IVeinshine) {
                    ((IVeinshine) device).setLedMode(0);
                }
                Device.close(device);
            } catch (Exception e) {
                Log.e(TAG, "Error closing device during force reset: " + e.getMessage(), e);
            }
        }

        // Reset all state variables
        device = null;
        isDeviceOpen.set(false);
        algorithmStatus = AlgorithmStatus.DISABLED;
        isRunning.set(false);
        isPalmClientCreated.set(false);
        streamThread = null;
        clearPalmData();

        // Add a delay before allowing reopening
        try {
            Thread.sleep(FORCE_RESET_DELAY_MS);
        } catch (InterruptedException e) {
            Log.e(TAG, "Sleep interrupted during force reset");
            Thread.currentThread().interrupt();
        }

        Log.d(TAG, "Force reset completed");
    }

    /**
     * Sets the active stream type.
     *
     * @param streamType The stream type to set
     */
    public void setActiveStreamType(StreamType streamType) {
        this.activeStreamType = streamType;
        Log.d(TAG, "Active stream type set to: " + streamType);
    }

    /**
     * Gets the current algorithm status.
     *
     * @return Current algorithm status
     */
    public AlgorithmStatus getAlgorithmStatus() {
        return this.algorithmStatus;
    }

    /**
     * Sets the algorithm status.
     *
     * @param status The algorithm status to set
     */
    public void setAlgorithmStatus(AlgorithmStatus status) {
        this.algorithmStatus = status;
        Log.d(TAG, "Algorithm status set to: " + status);
    }

    /**
     * Checks if the palm client is created.
     *
     * @return true if the palm client is created, false otherwise
     */
    public boolean isPalmClientCreated() {
        return isPalmClientCreated.get();
    }

    /**
     * Checks if the device is defined.
     *
     * @return true if the device is defined, false otherwise
     */
    public boolean isDeviceDefined() {
        return device != null;
    }

    /**
     * Pauses the stream processing.
     */
    public void pauseStream() {
        isPaused.set(true);
        Log.d(TAG, "Stream processing paused");
    }

    /**
     * Resumes the stream processing.
     */
    public void resumeStream() {
        isPaused.set(false);
        Log.d(TAG, "Stream processing resumed");
    }

    /**
     * Releases all resources associated with this controller.
     * Should be called when the controller is no longer needed.
     */
    public void release() {
        Log.d(TAG, "Releasing DeviceController resources");

        stopScan();
        deviceThread.shutdown();

        Log.d(TAG, "DeviceController resources released");
    }
}