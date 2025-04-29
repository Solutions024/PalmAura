package com.palm.aura.data

import com.api.stream.bean.CaptureFrame
import com.api.stream.bean.ImageInstance
import java.io.Serializable

/**
 * Represents a palm biometric with associated features and image data.
 * Immutable class with secure handling of biometric data.
 */
class Palm private constructor(
    private val _palmType: Int,
    private val _rgbFeature: ByteArray,
    private val _irFeature: ByteArray,
    private val _rgbImageInstance: ImageInstance? = null,
    private val _irImageInstance: ImageInstance? = null,
    private val _featureId: Long? = null,
    private val _frameData: CaptureFrame? = null
) : Serializable {

    companion object {
        const val LEFT_PALM = 0
        const val RIGHT_PALM = 1
        private const val serialVersionUID = 1L  // Explicit serialVersionUID for serialization safety

        /**
         * Factory method to create Palm instances with validation
         */
        @JvmStatic
        fun create(
            palmType: Int,
            rgbFeature: ByteArray,
            irFeature: ByteArray,
            rgbImageInstance: ImageInstance? = null,
            irImageInstance: ImageInstance? = null,
            featureId: Long? = null,
            frameData: CaptureFrame? = null
        ): Palm {
            require(palmType == LEFT_PALM || palmType == RIGHT_PALM) {
                "Invalid palm type: $palmType"
            }
            require(rgbFeature.isNotEmpty()) { "RGB feature cannot be empty" }
            require(irFeature.isNotEmpty()) { "IR feature cannot be empty" }

            return Palm(
                palmType,
                rgbFeature.copyOf(),  // Defensive copy to prevent external modification
                irFeature.copyOf(),   // Defensive copy to prevent external modification
                rgbImageInstance,
                irImageInstance,
                featureId,
                frameData
            )
        }

        /**
         * Factory method to create Palm from CaptureFrame
         */
        @JvmStatic
        fun fromCaptureFrame(captureFrame: CaptureFrame): Palm {
            return create(
                palmType = captureFrame.palmType,
                rgbFeature = captureFrame.rgbFeature,
                irFeature = captureFrame.irFeature,
                frameData = captureFrame
            )
        }
    }

    // Properties with getters
    val palmType: Int get() = _palmType
    val rgbImageInstance: ImageInstance? get() = _rgbImageInstance
    val irImageInstance: ImageInstance? get() = _irImageInstance
    val featureId: Long? get() = _featureId
    val frameData: CaptureFrame? get() = _frameData

    // Explicit getters that return defensive copies for sensitive data
    fun getRgbFeature(): ByteArray = _rgbFeature.copyOf()
    fun getIrFeature(): ByteArray = _irFeature.copyOf()

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as Palm

        if (_palmType != other._palmType) return false
        if (_featureId != other._featureId) return false
        if (!_rgbFeature.contentEquals(other._rgbFeature)) return false
        if (!_irFeature.contentEquals(other._irFeature)) return false
        if (_rgbImageInstance != other._rgbImageInstance) return false
        if (_irImageInstance != other._irImageInstance) return false
        if (_frameData != other._frameData) return false

        return true
    }

    override fun hashCode(): Int {
        var result = _palmType
        result = 31 * result + (_featureId?.hashCode() ?: 0)
        result = 31 * result + _rgbFeature.contentHashCode()
        result = 31 * result + _irFeature.contentHashCode()
        result = 31 * result + (_rgbImageInstance?.hashCode() ?: 0)
        result = 31 * result + (_irImageInstance?.hashCode() ?: 0)
        result = 31 * result + (_frameData?.hashCode() ?: 0)
        return result
    }

    /**
     * Custom toString to prevent sensitive data exposure in logs
     */
    override fun toString(): String {
        return "Palm(palmType=$_palmType, featureId=$_featureId, " +
                "hasRgbFeature=${_rgbFeature.isNotEmpty()}, " +
                "hasIrFeature=${_irFeature.isNotEmpty()}, " +
                "hasRgbImage=${_rgbImageInstance != null}, " +
                "hasIrImage=${_irImageInstance != null}, " +
                "hasFrameData=${_frameData != null})"
    }
}