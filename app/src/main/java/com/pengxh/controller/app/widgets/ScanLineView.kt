package com.pengxh.controller.app.widgets

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.core.content.ContextCompat
import com.pengxh.controller.app.R

/**
 * 扫码框叠加层：四个圆角定位角 + 上下往返的扫描线。
 * 相机预览由 Activity 通过 PreviewView 负责，本控件只负责绘制。
 */
class ScanLineView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val strokeColor: Int
    private val cornerRadius: Float

    init {
        val a = context.obtainStyledAttributes(attrs, R.styleable.ScanLineView)
        strokeColor = a.getColor(
            R.styleable.ScanLineView_strokeColor,
            ContextCompat.getColor(context, R.color.theme_color)
        )
        cornerRadius = a.getDimension(
            R.styleable.ScanLineView_cornerRadius,
            dp(24f)
        )
        a.recycle()
    }

    private val inset = dp(4f)
    private val armLength = dp(26f)

    private val cornerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = strokeColor
        style = Paint.Style.STROKE
        strokeWidth = dp(3f)
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val scanPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = dp(2f)
        strokeCap = Paint.Cap.ROUND
    }

    private val cornerPath = Path()
    private var progress = 0f

    private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 2400L
        repeatCount = ValueAnimator.INFINITE
        repeatMode = ValueAnimator.REVERSE
        interpolator = LinearInterpolator()
        addUpdateListener { animation ->
            progress = animation.animatedValue as Float
            postInvalidateOnAnimation()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        buildCornerPath()
        if (w > 0) {
            scanPaint.shader = LinearGradient(
                inset, 0f, w.toFloat() - inset, 0f,
                intArrayOf(Color.TRANSPARENT, strokeColor, Color.TRANSPARENT),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
    }

    /**
     * 左上角的 L 形圆角定位角，绘制时按中心旋转复用至其余三角
     * */
    private fun buildCornerPath() {
        cornerPath.reset()
        cornerPath.moveTo(inset + armLength, inset)
        cornerPath.lineTo(inset + cornerRadius, inset)
        cornerPath.quadTo(inset, inset, inset, inset + cornerRadius)
        cornerPath.lineTo(inset, inset + armLength)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        for (i in 0 until 4) {
            canvas.save()
            canvas.rotate(i * 90f, cx, cy)
            canvas.drawPath(cornerPath, cornerPaint)
            canvas.restore()
        }
        val top = inset + armLength
        val y = top + progress * (height - 2 * top)
        canvas.drawLine(inset, y, width.toFloat() - inset, y, scanPaint)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        animator.start()
    }

    override fun onDetachedFromWindow() {
        animator.cancel()
        super.onDetachedFromWindow()
    }

    private fun dp(value: Float): Float = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics
    )
}
