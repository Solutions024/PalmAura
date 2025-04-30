package com.palm.aura.utils

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.SweepGradient
import android.util.AttributeSet
import android.view.animation.LinearInterpolator
import androidx.core.content.ContextCompat
import com.google.android.material.card.MaterialCardView
import com.palm.aura.R

class ShimmerBorderCardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : MaterialCardView(context, attrs, defStyleAttr) {

    private val borderWidth = 8f // dp if needed, can convert with resources.displayMetrics.density

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = borderWidth
    }

    private val shimmerColors = intArrayOf(
        Color.TRANSPARENT,
        ContextCompat.getColor(context, R.color.primary),
        Color.TRANSPARENT
    )

    private var sweepGradient: SweepGradient? = null
    private val rotateMatrix = Matrix()

    private var rotationAngle = 0f
    private var animator: ValueAnimator? = null
    private var isShimmerActive: Boolean = false

    init {
        setWillNotDraw(false)
    }

    private fun createGradientIfNeeded(width: Int, height: Int) {
        if (sweepGradient == null) {
            val centerX = width / 2f
            val centerY = height / 2f
            sweepGradient = SweepGradient(centerX, centerY, shimmerColors, null).also {
                paint.shader = it
            }
        }
    }

    @SuppressLint("DrawAllocation")
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        if (!isShimmerActive) return

        val w = width
        val h = height

        createGradientIfNeeded(w, h)

        rotateMatrix.setRotate(rotationAngle, w / 2f, h / 2f)
        sweepGradient?.setLocalMatrix(rotateMatrix)

        val rect = RectF(
            borderWidth / 2,
            borderWidth / 2,
            w - borderWidth / 2,
            h - borderWidth / 2
        )

        canvas.drawRoundRect(rect, radius, radius, paint)
    }

    fun startShimmer() {
        if (isShimmerActive) return

        isShimmerActive = true
        animator = ValueAnimator.ofFloat(0f, 360f).apply {
            duration = 2000L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                rotationAngle = it.animatedValue as Float
                invalidate()
            }
            start()
        }

        invalidate()
    }

    fun stopShimmer() {
        animator?.cancel()
        animator = null
        isShimmerActive = false
        rotationAngle = 0f
        sweepGradient = null
        invalidate()
    }

    override fun onDetachedFromWindow() {
        stopShimmer()
        super.onDetachedFromWindow()
    }
}
