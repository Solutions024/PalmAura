package com.palm.aura.user;

import com.api.stream.bean.CaptureFrame;
import com.api.stream.bean.ImageInstance;
import java.util.Arrays;
import java.util.Objects;

/**
 * Represents a palm biometric with associated features and image data.
 */
public final class Palm {
    // Constants for palm types
    public static final int LEFT_HAND = 0;
    public static final int RIGHT_HAND = 1;

    // Instance variables - all final where possible
    private final int palmType; // 0 for Left Hand, 1 for Right Hand
    private final byte[] rgbFeature;
    private final byte[] irFeature;
    private final ImageInstance rgbImageInstance;
    private final ImageInstance irImageInstance;
    private final long featureId;
    private final CaptureFrame frameData;

    /**
     * Builder for Palm objects to handle multiple optional parameters
     */
    public static class Builder {
        // Required parameters
        private final int palmType;
        private final byte[] rgbFeature;
        private final byte[] irFeature;

        // Optional parameters - initialized to default values
        private ImageInstance rgbImageInstance = null;
        private ImageInstance irImageInstance = null;
        private long featureId = 0;
        private CaptureFrame frameData = null;

        /**
         * Constructor with required parameters
         */
        public Builder(int palmType, byte[] rgbFeature, byte[] irFeature) {
            this.palmType = palmType;
            // Defensive copies to prevent external modification
            this.rgbFeature = Arrays.copyOf(rgbFeature, rgbFeature.length);
            this.irFeature = Arrays.copyOf(irFeature, irFeature.length);
        }

        public Builder rgbImageInstance(ImageInstance rgbImageInstance) {
            this.rgbImageInstance = rgbImageInstance;
            return this;
        }

        public Builder irImageInstance(ImageInstance irImageInstance) {
            this.irImageInstance = irImageInstance;
            return this;
        }

        public Builder featureId(long featureId) {
            this.featureId = featureId;
            return this;
        }

        public Builder frameData(CaptureFrame frameData) {
            this.frameData = frameData;
            return this;
        }

        public Palm build() {
            return new Palm(this);
        }
    }

    /**
     * Private constructor used by the Builder
     */
    private Palm(Builder builder) {
        this.palmType = builder.palmType;
        this.rgbFeature = builder.rgbFeature;
        this.irFeature = builder.irFeature;
        this.rgbImageInstance = builder.rgbImageInstance;
        this.irImageInstance = builder.irImageInstance;
        this.featureId = builder.featureId;
        this.frameData = builder.frameData;
    }

    /**
     * Get the palm type
     * @return the palm type (LEFT_HAND or RIGHT_HAND)
     */
    public int getPalmType() {
        return palmType;
    }

    /**
     * Get a string representation of the palm type
     * @return "Left Hand" or "Right Hand"
     */
    public String getPalmTypeString() {
        return palmType == LEFT_HAND ? "Left Hand" : "Right Hand";
    }

    /**
     * Get the RGB feature bytes
     * @return a defensive copy of the RGB feature bytes
     */
    public byte[] getRgbFeature() {
        return rgbFeature != null ? Arrays.copyOf(rgbFeature, rgbFeature.length) : null;
    }

    /**
     * Get the IR feature bytes
     * @return a defensive copy of the IR feature bytes
     */
    public byte[] getIrFeature() {
        return irFeature != null ? Arrays.copyOf(irFeature, irFeature.length) : null;
    }

    /**
     * Get the feature ID
     * @return the feature ID
     */
    public long getFeatureId() {
        return featureId;
    }

    /**
     * Get the frame data
     * @return the frame data
     */
    public CaptureFrame getFrameData() {
        return frameData;
    }

    /**
     * Get the RGB image instance
     * @return the RGB image instance
     */
    public ImageInstance getRgbImageInstance() {
        return rgbImageInstance;
    }

    /**
     * Get the IR image instance
     * @return the IR image instance
     */
    public ImageInstance getIrImageInstance() {
        return irImageInstance;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;

        Palm palm = (Palm) o;

        return palmType == palm.palmType &&
                featureId == palm.featureId &&
                Arrays.equals(rgbFeature, palm.rgbFeature) &&
                Arrays.equals(irFeature, palm.irFeature) &&
                Objects.equals(rgbImageInstance, palm.rgbImageInstance) &&
                Objects.equals(irImageInstance, palm.irImageInstance) &&
                Objects.equals(frameData, palm.frameData);
    }

    @Override
    public int hashCode() {
        int result = Objects.hash(palmType, featureId, rgbImageInstance, irImageInstance, frameData);
        result = 31 * result + Arrays.hashCode(rgbFeature);
        result = 31 * result + Arrays.hashCode(irFeature);
        return result;
    }

    @Override
    public String toString() {
        return "Palm{" +
                "type=" + getPalmTypeString() +
                ", featureId=" + featureId +
                ", hasRgbFeature=" + (rgbFeature != null) +
                ", hasIrFeature=" + (irFeature != null) +
                ", hasFrameData=" + (frameData != null) +
                '}';
    }
}