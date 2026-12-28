/*
 * Catroid: An on-device visual programming system for Android devices
 * Copyright (C) 2010-2026 The Catrobat Team
 * (<http://developer.catrobat.org/credits>)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as
 * published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * An additional term exception under section 7 of the GNU Affero
 * General Public License, version 3, is available at
 * http://developer.catrobat.org/license_additional_term
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package org.catrobat.catroid.ui

import android.content.res.Resources
import android.content.res.TypedArray
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.util.LruCache
import androidx.annotation.ColorInt
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.withClip
import androidx.core.graphics.withTranslation
import org.catrobat.catroid.R
import org.xmlpull.v1.XmlPullParser

/**
 * The look of a block: a glossy face that stands on a darker edge, so that the block seems solid,
 * with a notch on top that takes the tab of the block above. [shine] moves a band of light over it.
 *
 * Used in XML as `<drawable class="org.catrobat.catroid.ui.BlockDrawable" app:blockColor="…" />`.
 */
class BlockDrawable() : Drawable() {
    enum class BlockShape { BODY, HEADER, CATEGORY }

    private class State(@ColorInt val color: Int, val shape: BlockShape, val density: Float) : ConstantState() {
        override fun newDrawable(): Drawable = BlockDrawable(this)
        override fun getChangingConfigurations() = 0
    }

    /**
     * The paths of a block. Bubbles and rim are cut to the face here, because cutting them in every
     * frame makes scrolling slow. Blocks of the same size share them.
     */
    private class Outline(val solid: Path, val face: Path, val bubbles: Path, val rim: Path)

    private data class OutlineKey(val width: Int, val height: Int, val shape: BlockShape, val density: Float)

    private var state = State(Color.GRAY, BlockShape.BODY, 1f)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rim = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bubble = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shinePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var outline: Outline? = null
    private val paints = listOf(fill, edge, rim, bubble, shinePaint)

    /** Where the band of light is: 0 is left of the block and 1 is right of it. Both are invisible. */
    var shine = 0f
        set(value) {
            field = value
            invalidateSelf()
        }

    private constructor(state: State) : this() {
        this.state = state
    }

    constructor(@ColorInt color: Int, shape: BlockShape, density: Float) : this(State(color, shape, density))

    val color: Int
        @ColorInt get() = state.color

    private fun dp(value: Float) = value * state.density

    override fun inflate(r: Resources, parser: XmlPullParser, attrs: AttributeSet, theme: Resources.Theme?) {
        super.inflate(r, parser, attrs, theme)
        val values: TypedArray = theme?.obtainStyledAttributes(attrs, R.styleable.BlockDrawable, 0, 0)
            ?: r.obtainAttributes(attrs, R.styleable.BlockDrawable)
        state = State(
            values.getColor(R.styleable.BlockDrawable_blockColor, Color.GRAY),
            BlockShape.values()[values.getInt(R.styleable.BlockDrawable_blockShape, 0)],
            r.displayMetrics.density
        )
        values.recycle()
    }

    override fun getConstantState(): ConstantState = state

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        if (bounds.isEmpty) {
            outline = null
            return
        }
        val key = OutlineKey(bounds.width(), bounds.height(), state.shape, state.density)
        outline = outlines[key] ?: createOutline(bounds.width().toFloat(), bounds.height().toFloat())
            .also { outlines.put(key, it) }
        setColors(bounds.width().toFloat(), bounds.height().toFloat())
    }

    private fun createOutline(width: Float, height: Float): Outline {
        val solid = Path()
        val face = Path()
        when (state.shape) {
            BlockShape.CATEGORY -> {
                addCard(solid, width, height - dp(CARD_INSET_Y))
                addCard(face, width, height - dp(CARD_INSET_Y + EDGE))
            }
            else -> {
                addBlock(solid, width, height - dp(TAB))
                addTab(solid, height - dp(TAB))
                addBlock(face, width, height - dp(TAB + EDGE))
            }
        }
        val bubbles = Path()
        for ((x, y, radius) in listOf(Triple(dp(26f), dp(14f), dp(44f)), Triple(dp(78f), height, dp(34f)))) {
            val circle = Path().apply { addCircle(width - x, y, radius, Path.Direction.CW) }
            circle.op(face, Path.Op.INTERSECT)
            bubbles.addPath(circle)
        }
        val rimPath = Path()
        val stroke = Paint().apply {
            style = Paint.Style.STROKE
            strokeWidth = dp(2f)
        }
        stroke.getFillPath(face, rimPath)
        rimPath.op(face, Path.Op.INTERSECT)
        return Outline(solid, face, bubbles, rimPath)
    }

    private fun setColors(width: Float, height: Float) {
        val isLight = ColorUtils.calculateLuminance(color) > LIGHT_LUMINANCE
        val top = ColorUtils.blendARGB(color, Color.WHITE, if (isLight) 0f else TOP_LIGHT)
        val bottom = ColorUtils.blendARGB(color, Color.BLACK, if (isLight) BOTTOM_DARK / 2 else BOTTOM_DARK)
        fill.shader = LinearGradient(
            0f, 0f, 0f, height, intArrayOf(top, color, bottom), floatArrayOf(0f, GRADIENT_MIDDLE, 1f),
            Shader.TileMode.CLAMP
        )
        edge.color = ColorUtils.blendARGB(color, Color.BLACK, if (isLight) EDGE_DARK_LIGHT else EDGE_DARK)
        rim.shader = LinearGradient(
            0f, 0f, 0f, height * RIM_LENGTH, white(RIM_ALPHA), white(0f), Shader.TileMode.CLAMP
        )
        bubble.color = if (isLight) Color.TRANSPARENT else white(BUBBLE_ALPHA)
        shinePaint.shader = LinearGradient(
            0f, 0f, width * SHINE_WIDTH, 0f, intArrayOf(white(0f), white(SHINE_ALPHA), white(0f)), null,
            Shader.TileMode.CLAMP
        )
    }

    @ColorInt
    private fun white(alpha: Float) = ColorUtils.setAlphaComponent(Color.WHITE, (alpha * OPAQUE).toInt())

    private fun addCard(path: Path, width: Float, bottom: Float) {
        val radius = dp(CARD_RADIUS)
        path.addRoundRect(
            RectF(dp(CARD_INSET_X), dp(CARD_INSET_Y), width - dp(CARD_INSET_X), bottom), radius, radius,
            Path.Direction.CW
        )
    }

    private fun addBlock(path: Path, width: Float, bottom: Float) {
        var top = 0f
        if (state.shape == BlockShape.HEADER) {
            top = dp(HAT_BODY_TOP)
        }
        val radius = minOf(dp(RADIUS), (bottom - top) / 2, width / 2).coerceAtLeast(0f)
        if (state.shape == BlockShape.HEADER) {
            val hatTop = dp(HAT_TOP)
            path.moveTo(0f, top + radius)
            path.cubicTo(0f, hatTop + dp(4f), dp(14f), hatTop, dp(34f), hatTop)
            path.lineTo(dp(92f), hatTop)
            path.cubicTo(dp(118f), hatTop, dp(118f), top, dp(146f), top)
        } else {
            path.moveTo(0f, radius)
            path.arcTo(0f, 0f, 2 * radius, 2 * radius, 180f, 90f, false)
            path.lineTo(dp(TAB_LEFT), 0f)
            addCurve(path, 0f)
        }
        path.lineTo(width - radius, top)
        path.arcTo(width - 2 * radius, top, width, top + 2 * radius, -90f, 90f, false)
        path.lineTo(width, bottom - radius)
        path.arcTo(width - 2 * radius, bottom - 2 * radius, width, bottom, 0f, 90f, false)
        path.lineTo(radius, bottom)
        path.arcTo(0f, bottom - 2 * radius, 2 * radius, bottom, 90f, 90f, false)
        path.close()
    }

    private fun addTab(path: Path, y: Float) {
        path.moveTo(dp(TAB_LEFT), y)
        addCurve(path, y)
        path.close()
    }

    /** The curve of a tab, which is also the curve of the notch, from left to right. */
    private fun addCurve(path: Path, y: Float) {
        fun x(value: Float) = dp(TAB_LEFT + value)
        path.cubicTo(x(3f), y, x(3f), y + dp(TAB), x(7f), y + dp(TAB))
        path.lineTo(x(TAB_WIDTH - 7f), y + dp(TAB))
        path.cubicTo(x(TAB_WIDTH - 3f), y + dp(TAB), x(TAB_WIDTH - 3f), y, x(TAB_WIDTH), y)
    }

    override fun draw(canvas: Canvas) {
        val paths = outline ?: return
        canvas.withTranslation(bounds.left.toFloat(), bounds.top.toFloat()) {
            drawPath(paths.solid, edge)
            drawPath(paths.face, fill)
            if (bubble.color != Color.TRANSPARENT) {
                drawPath(paths.bubbles, bubble)
            }
            drawPath(paths.rim, rim)
            if (shine > 0f && shine < 1f) {
                withClip(paths.face) {
                    drawShine(this, bounds.width().toFloat(), bounds.height().toFloat())
                }
            }
        }
    }

    private fun drawShine(canvas: Canvas, width: Float, height: Float) {
        val band = width * SHINE_WIDTH
        canvas.withTranslation(-band - height + (width + 2 * band + 2 * height) * shine, 0f) {
            skew(-SHINE_SLOPE, 0f)
            drawRect(0f, 0f, band, height, shinePaint)
        }
    }

    override fun setAlpha(alpha: Int) {
        // Colours of the paints carry their own transparency, so only a solid block is supported.
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paints.forEach { it.colorFilter = colorFilter }
        invalidateSelf()
    }

    override fun getColorFilter(): ColorFilter? = fill.colorFilter

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT

    private companion object {
        val outlines = LruCache<OutlineKey, Outline>(96)

        const val RADIUS = 20f
        const val TAB = 6f
        const val TAB_LEFT = 24f
        const val TAB_WIDTH = 26f
        const val EDGE = 4f
        const val HAT_TOP = 4f
        const val HAT_BODY_TOP = 20f
        const val CARD_RADIUS = 28f
        const val CARD_INSET_X = 12f
        const val CARD_INSET_Y = 4f
        const val LIGHT_LUMINANCE = 0.8
        const val TOP_LIGHT = 0.16f
        const val BOTTOM_DARK = 0.08f
        const val EDGE_DARK = 0.38f
        const val EDGE_DARK_LIGHT = 0.18f
        const val GRADIENT_MIDDLE = 0.45f
        const val RIM_LENGTH = 0.6f
        const val RIM_ALPHA = 0.5f
        const val BUBBLE_ALPHA = 0.07f
        const val SHINE_ALPHA = 0.55f
        const val SHINE_WIDTH = 0.22f
        const val SHINE_SLOPE = 0.35f
        const val OPAQUE = 255
    }
}
