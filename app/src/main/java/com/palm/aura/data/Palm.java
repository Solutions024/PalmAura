package com.palm.aura.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.api.stream.bean.CaptureFrame;
import com.api.stream.bean.ImageInstance;

import lombok.AccessLevel;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.io.Serial;
import java.io.Serializable;
import java.util.Arrays;

/**
 * Represents a palm biometric with associated features and image data.
 */
@ToString
@EqualsAndHashCode
@NoArgsConstructor(access = AccessLevel.PRIVATE) // For Builder compatibility
public class Palm implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    public static final int LEFT_PALM = 0;
    public static final int RIGHT_PALM = 1;

    private @Nullable  int palmType;
    private @Nullable  byte[] rgbFeature;
    private @Nullable  byte[] irFeature;
    private @Nullable ImageInstance rgbImageInstance;
    private @Nullable ImageInstance irImageInstance;
    private @Nullable Long featureId;
    private @Nullable CaptureFrame frameData;

    // Private constructor used by builder
    private Palm(@Nullable int palmType,
                 @Nullable  byte[] rgbFeature,
                 @Nullable  byte[] irFeature,
                 @Nullable ImageInstance rgbImageInstance,
                 @Nullable ImageInstance irImageInstance,
                 @Nullable Long featureId,
                 @Nullable CaptureFrame frameData) {

        assert irFeature != null;
        assert rgbFeature != null;

        this.palmType = palmType;
        this.rgbFeature = Arrays.copyOf(rgbFeature, rgbFeature.length);
        this.irFeature = Arrays.copyOf(irFeature, irFeature.length);
        this.rgbImageInstance = rgbImageInstance;
        this.irImageInstance = irImageInstance;
        this.featureId = featureId;
        this.frameData = frameData;
    }

    @Builder(builderMethodName = "builder")
    public static Palm createPalm(
            int palmType,
            @NonNull byte[] rgbFeature,
            @NonNull byte[] irFeature,
            @Nullable ImageInstance rgbImageInstance,
            @Nullable ImageInstance irImageInstance,
            @Nullable Long featureId,
            @Nullable CaptureFrame frameData
    ) {
        return new Palm(
                palmType,
                rgbFeature,
                irFeature,
                rgbImageInstance,
                irImageInstance,
                featureId,
                frameData
        );
    }

    // Explicit getters
    public int getPalmType() {
        return palmType;
    }

    public byte[] getRgbFeature() {
        return rgbFeature != null ? Arrays.copyOf(rgbFeature, rgbFeature.length) : null;
    }

    public byte[] getIrFeature() {
        return irFeature != null ? Arrays.copyOf(irFeature, irFeature.length) : null;
    }

    @Nullable
    public ImageInstance getRgbImageInstance() {
        return rgbImageInstance;
    }

    @Nullable
    public ImageInstance getIrImageInstance() {
        return irImageInstance;
    }

    @Nullable
    public Long getFeatureId() {
        return featureId;
    }

    @Nullable
    public CaptureFrame getFrameData() {
        return frameData;
    }

    // Setters for mutable fields (if needed)
    public void setFeatureId(@Nullable Long featureId) {
        this.featureId = featureId;
    }

    public void setRgbImageInstance(@Nullable ImageInstance rgbImageInstance) {
        this.rgbImageInstance = rgbImageInstance;
    }

    public void setIrImageInstance(@Nullable ImageInstance irImageInstance) {
        this.irImageInstance = irImageInstance;
    }

    public void setFrameData(@Nullable CaptureFrame frameData) {
        this.frameData = frameData;
    }
}
