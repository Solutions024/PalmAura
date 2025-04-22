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
import com.palm.aura.user.Palm;
import com.palm.aura.utils.PalmServer;

import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Stream;


public class DeviceController {
    private final String TAG = "Device Controller";

    // Thread variables
    private final Handler mainHandler;
    private Thread mStreamThread;
    private final ExecutorService deviceThread = Executors.newSingleThreadExecutor();

    // Data Classes
    private final PalmServer palmServer;
    private Palm leftPalm, rightPalm;
    private volatile float rgbRecognitionThreshold, irRecognitionThreshold;

    // Device Status Classes
    private volatile IDevice mDevice;
    private volatile boolean mIsRunning, mIsOpenCamera, mIsPaused, isPalmClientCreated;
    public enum EnableAlgorithmStatus { DISABLED, ENABLED, INITIALIZING }
    private volatile EnableAlgorithmStatus algorithmStatus = EnableAlgorithmStatus.DISABLED;
    private StreamType activeStreamType = StreamType.INVALID_STREAM_TYPE;

    private final String modelPath;
    private final Context context;


    public DeviceController(Handler mainHandler, PalmServer palmServer, String modelPath, Context context) {
        this.mainHandler = mainHandler;
        this.palmServer = palmServer;
        this.modelPath = modelPath;
        this.context = context;
        this.activeStreamType = StreamType.IR;
        Log.d(TAG, "Model path: " + modelPath);
    }

    public void enableDimPalm() {
        if (this.mDevice == null)
            throw new IllegalStateException("Device is not connected");

        if (this.algorithmStatus != EnableAlgorithmStatus.DISABLED)
            return;

        IVeinshine veinShine = (IVeinshine) mDevice;
        Log.d(TAG, "Device SN: " + veinShine.getDeviceInfo().toString());
        algorithmStatus = EnableAlgorithmStatus.INITIALIZING;
        int ret = veinShine.enableDimPalm(this.modelPath);
        algorithmStatus = (ret == 0) ? EnableAlgorithmStatus.ENABLED : EnableAlgorithmStatus.DISABLED;

        Log.d(
                TAG,
                (ret ==0) ? "Algorithm enabled successfully. Algorithm version: " + veinShine.getAlgorithmVersion()
                : "Algorithm enable failed with return code: " + ret
        );

        this.isPalmClientCreated = ((IVeinshine) mDevice).createPalmClient(
                this.palmServer.getServerCompanyId(),
                this.palmServer.getServerSn(),
                this.palmServer.getServerIp(),
                this.palmServer.getServerPort(),
                this.palmServer.getServerHostname()
        );

        Log.d(TAG, String.format(
                "CompanyId=%s, SN=%s, IP=%s, Port=%s, Hostname=%s",
                this.palmServer.getServerCompanyId(),
                this.palmServer.getServerSn(),
                this.palmServer.getServerIp(),
                this.palmServer.getServerPort(),
                this.palmServer.getServerHostname()
        ));

        Log.d(
                TAG,
                "isPalmClientCreated: " + isPalmClientCreated
        );
    }

    public void Open(IDevice device, int deviceIndex, Map<Long, IDevice> mRunningDevice, UsbMapTable.DeviceType deviceType)  {
        device.open(new IOpenCallback() {
            @Override
            public void onOpenSuccess() {
                mIsOpenCamera = true;
                if (deviceIndex == 1) {
                    Log.d(TAG, "mDevice1");
                    mDevice = device;
                }
                enableDimPalm();
            }

            @Override
            public void onOpenFail(int i) {
                Log.d(
                    TAG, "Unable to open the device. An error occurred (Error Code: \" + errorCode + \"). Please try again or contact support if the issue persists.\""
                );
            }

            @Override
            public void onDownloadProgress(int i) {}
            @Override
            public void onDownloadSuccess() {}
            @Override
            public void onDownloadPrepare() {}
        });
    }

    public interface DeviceOpenCallback {
        void onDeviceOpenSuccess();
        void onDeviceOpenFailed();
    }

    public void openDevice(DeviceOpenCallback callback) {
        if (this.mIsOpenCamera) {
            callback.onDeviceOpenSuccess();
            return;
        }
        Device.create(this.context, new OpenDeviceListener(callback), new DevicePermissionListener());
    }

    public void closeDevice() {
//        Device.close(mDevice);
        Log.d(TAG, "Mock Close Device!");
    }

    public void turnRedBlueBreath(){
        if (mDevice != null)
            ((IVeinshine) mDevice).setLedMode(17);
    }
    public void turnOnBlueLED() {
        if (mDevice != null)
            ((IVeinshine) mDevice).setLedMode(20);
    }
    public void turnOffLED() {
        if (mDevice != null)
            ((IVeinshine) mDevice).setLedMode(0);
    }

    public class OpenDeviceListener implements Device.DeviceListener {
        private static final String TAG = "OpenDeviceListener";
        private final DeviceOpenCallback callback;

        public OpenDeviceListener(DeviceOpenCallback callback) {
            this.callback = callback;
        }

        @Override
        public void onDeviceCreatedSuccess(IDevice device, int deviceIndex, Map<Long, IDevice> runningDevice, UsbMapTable.DeviceType deviceType) {
            Log.d(TAG, "onDeviceCreatedSuccess: Device created successfully. Index=" + deviceIndex + ", Type=" + deviceType);
            Log.d(TAG, "Running devices count: " + (runningDevice != null ? runningDevice.size() : 0));

            deviceThread.execute(() -> {
                try {
                    Log.d(TAG, "Attempting to open device in background thread...");
                    Open(device, deviceIndex, runningDevice, deviceType);
                    Log.d(TAG, "Device opened successfully. Posting success callback to main thread.");
                    mainHandler.post(callback::onDeviceOpenSuccess);
                } catch (Exception e) {
                    Log.e(TAG, "Failed to open device: " + e.getMessage(), e);
                    mainHandler.post(callback::onDeviceOpenFailed);
                }
            });
        }

        @Override
        public void onDeviceCreateFailed(IDevice iDevice) {
            Log.e(TAG, "onDeviceCreateFailed: Device creation failed.");
            callback.onDeviceOpenFailed();
        }

        @Override
        public void onDeviceDestroy(IDevice iDevice) {
            Log.d(TAG, "onDeviceDestroy: Device is being destroyed. Cleaning up state.");
            resetDeviceState();
        }
    }

    public class DevicePermissionListener implements DtUsbManager.DeviceStateListener {
        private static final String TAG = "DevicePermissionListener";

        @Override
        public void onDevicePermissionGranted(DtUsbDevice dtUsbDevice) {
            Log.d(TAG, "onDevicePermissionGranted: Permission granted for device");
        }

        @Override
        public void onDevicePermissionDenied(DtUsbDevice dtUsbDevice) {
            Log.w(TAG, "onDevicePermissionDenied: Permission denied for device");
        }

        @Override
        public void onAttached(DtUsbDevice dtUsbDevice) {
            Log.d(TAG, "onAttached: Device attached");
        }

        @Override
        public void onDetached(DtUsbDevice dtUsbDevice) {
            Log.w(TAG, "onDetached: Device detached");
            resetDeviceState();
        }
    }

    private void startStream() {
        turnRedBlueBreath();
        if (this.mStreamThread != null) {
            Log.d(TAG, "Stream Thread pre-existing. Trying to close thread: " + this.mStreamThread.getName() + " | Thread ID: " + this.mStreamThread.getId());
            stopStream();
        }

        if (mDevice == null) {
            Log.d(TAG, "Device is null, cannot start stream.");
            return;
        }

        this.mStreamThread = generateStreamThread(mDevice);
        this.mStreamThread.start();
        turnOnBlueLED();
        Log.d(TAG, "Opened Stream Thread.");
    }

    private Thread generateStreamThread(IDevice device) {
        return new Thread(() -> {
            Log.d(TAG, "generateStreamThread started");

            if (activeStreamType == StreamType.INVALID_STREAM_TYPE) {
                Log.d(TAG, "Active Stream type is INVALID_STREAM_TYPE");
                return;
            }

            Log.d(TAG, "Creating stream with type: " + activeStreamType);
            IStream stream = device.createStream(activeStreamType);
            if (stream == null) {
                Log.e(TAG, "Failed to create stream");
                return;
            }

            Log.d(TAG, "Allocating frames for the stream");
            Frames frames = stream.allocateFrames();

            Log.d(TAG, "Starting the stream");
            if (stream.start() != 0) {
                Log.e(TAG, "Failed to start the stream");
                return;
            }

            Log.d(TAG, "Stream started successfully");
            mIsRunning = true;

            try {
                while (mIsRunning) {
                    if (mIsPaused) {
                        Log.d(TAG, "Streaming paused, sleeping...");
                        Thread.sleep(2500);
                        continue;
                    }

                    // You may want to add logic here to retrieve/process frames
                    // Log.d(TAG, "Processing frame...");

                }
            } catch (InterruptedException e) {
                Log.e(TAG, "Stream interrupted", e);
            } finally {
                Log.d(TAG, "Cleaning up: stopping stream and destroying resources");
                rightPalm = leftPalm = null;
                stream.stop();
                device.destroyStream(stream);
                Log.d(TAG, "Stream stopped and destroyed");
                Log.d(TAG, "generateStreamThread exiting");
            }
        });
    }


    public void stopStream() {
        turnRedBlueBreath();
        this.mIsRunning = false;

        if (mStreamThread == null) {
            Log.e(TAG, "Stream Thread is null.");
            cleanUp();
            return;
        }

        if (!mStreamThread.isAlive()) {
            Log.e(TAG, "Stream Thread is not alive.");
            cleanUp();
            return;
        }

        Log.e(TAG, "Waiting for the Stream Thread to finish...");
        Log.e(TAG, "Stopping Thread - " + mStreamThread.getName() + " | Thread ID: " + mStreamThread.getId());

        try {
            mStreamThread.join();
            Log.e(TAG, "Stream Thread has finished. " + mStreamThread.getName() + " | Thread ID: " + mStreamThread.getId());
        } catch (InterruptedException e) {
            Log.e(TAG, "Thread was interrupted while waiting for it to finish.", e);
        }

        cleanUp();
    }

    private void cleanUp() {
        this.leftPalm = null;
        this.rightPalm = null;
        turnOffLED();
    }

    public void startScan() {
        startStream();
        int ret = ((IVeinshine) mDevice).capturePalm(mPalmCallback, 5000);
        Log.d(TAG, "capturePalm ret:" + ret);
    }

    public void stopScan() {
        if(mDevice == null)
            return;
        stopStream();
        resetDeviceState();
        closeDevice();
    }

    public final ICapturePalmCallback mPalmCallback = new ICapturePalmCallback() {
        @Override
        public void onCaptureFrame(CaptureFrame captureFrame) {
            if (captureFrame == null || captureFrame.rgbFeature == null || captureFrame.irFeature == null) return;
            rgbRecognitionThreshold = ((IVeinshine) mDevice).getRecognitionThreshold(EnumRecognitionType.RGB);
            irRecognitionThreshold = ((IVeinshine) mDevice).getRecognitionThreshold(EnumRecognitionType.IR);
            handleCapture(captureFrame);
        }

        @Override
        public void onCapturePalmHint(Hint hint) {
            Log.d(TAG, String.valueOf(hint));
        }
    };

    public void handleCapture(CaptureFrame frame) {
        Log.d(TAG, "Palm Hand Type: " + frame.palmType);
    }

    public void resetDeviceState() {
        mDevice = null;
        mIsOpenCamera = false;
        algorithmStatus = EnableAlgorithmStatus.DISABLED;
        mIsRunning = false;
    }

    public EnableAlgorithmStatus getAlgorithmStatus() {
        return this.algorithmStatus;
    }

    public void setAlgorithmStatus (EnableAlgorithmStatus algorithmStatus) {
        this.algorithmStatus = algorithmStatus;
    }

    public boolean getIsPalmClientCreated() {
        return isPalmClientCreated;
    }

    public boolean getIsMdeviceDefined() {
        return mDevice != null;
    }
}