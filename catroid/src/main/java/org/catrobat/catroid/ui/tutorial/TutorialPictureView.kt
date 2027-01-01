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
package org.catrobat.catroid.ui.tutorial

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.Typeface
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.toColorInt
import org.catrobat.catroid.R
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.round
import kotlin.math.sin

/** What a picture of the tutorial shows. */
enum class Picture {
    AXES, GRID, MENU, FILES, PARTS, ID, REPLACE, ADD, ORBIT, ZOOM, SELECT, MOVE, TURN, SIZE, DROP, COPY, FORM, COLOR,
    PHYSICS, VIEW, SKY, BLOCKS, MOTION, JOYSTICK, JUMP, FOLLOW, TOP, LIGHT, TOUCH, GAME
}

/**
 * A moving picture that shows one step of the tutorial. It is drawn in the colors of the app and contains only
 * texts of the app, so it fits every language.
 */
class TutorialPictureView @JvmOverloads constructor(context: Context, attributes: AttributeSet? = null) : View(context, attributes) {
    var picture: Picture = Picture.AXES
        private set
    private var texts = emptyList<String>()

    /** Seconds since the picture was started. */
    internal var time = 0f
        set(value) {
            field = value
            invalidate()
        }
    private var startedAt = 0L
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val box = RectF()
    private val cardColor = color(R.color.md_surface_container_high)
    private val textColor = color(R.color.md_on_surface)
    private val accent = color(R.color.md_primary)
    private val onAccent = color(R.color.md_on_primary)
    private val accentLight = color(R.color.md_primary_container)
    private val touchColor = color(R.color.md_tertiary)
    private val gridColor = ColorUtils.setAlphaComponent(textColor, GRID_ALPHA)

    private fun color(id: Int) = ContextCompat.getColor(context, id)

    fun show(picture: Picture, texts: List<String> = emptyList()) {
        this.picture = picture
        this.texts = texts
        startedAt = 0L
        time = 0f
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val wanted = minOf(width * ASPECT, resources.displayMetrics.heightPixels * HIGHEST).toInt()
        val isLimited = MeasureSpec.getMode(heightMeasureSpec) != MeasureSpec.UNSPECIFIED
        val height = if (isLimited) minOf(wanted, MeasureSpec.getSize(heightMeasureSpec)) else wanted
        setMeasuredDimension(width, height)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width == 0 || height == 0) {
            return
        }
        canvas.save()
        box.set(0f, 0f, width.toFloat(), height.toFloat())
        path.rewind()
        path.addRoundRect(box, unit * CORNER, unit * CORNER, Path.Direction.CW)
        canvas.clipPath(path)
        canvas.drawColor(cardColor)
        draw(canvas, SketchWorld(canvas, width.toFloat(), height.toFloat()))
        canvas.restore()
        moveOn()
    }

    /** People who turned animations off see the picture at a moment that explains the most. */
    private fun moveOn() {
        if (!isAttachedToWindow || !isShown) {
            startedAt = 0L
            return
        }
        if (!ValueAnimator.areAnimatorsEnabled()) {
            if (time != STILL) {
                time = STILL
            }
            return
        }
        val now = SystemClock.uptimeMillis()
        if (startedAt == 0L) {
            startedAt = now - (time * MILLISECONDS).toLong()
        }
        postOnAnimation { time = (SystemClock.uptimeMillis() - startedAt) / MILLISECONDS }
    }

    // Time

    /** Goes from 0 to 1 again and again. */
    private fun loop(seconds: Float) = time / seconds - floor(time / seconds)

    /** Goes softly from 0 to 1 while [part] of the whole goes from [from] to [to]. */
    private fun during(part: Float, from: Float, to: Float): Float {
        val value = ((part - from) / (to - from)).coerceIn(0f, 1f)
        return value * value * (3 - 2 * value)
    }

    private fun mix(from: Float, to: Float, part: Float) = from + (to - from) * part

    private fun swing(seconds: Float) = sin(loop(seconds) * 2 * PI.toFloat())

    // Drawing

    private val unit get() = height / 100f

    private fun draw(canvas: Canvas, world: SketchWorld) {
        when (picture) {
            Picture.MENU -> drawMenu(canvas)
            Picture.FORM -> drawForm(canvas)
            Picture.FILES -> drawFiles(canvas, listOf("GLB", "GLTF", "FBX", "OBJ"), false)
            Picture.PARTS -> drawFiles(canvas, listOf(".gltf", ".bin", ".png"), true)
            Picture.ID -> drawId(canvas, world)
            Picture.REPLACE -> drawReplace(canvas, world)
            Picture.AXES, Picture.GRID, Picture.ADD, Picture.ORBIT, Picture.ZOOM, Picture.SELECT, Picture.VIEW -> drawLooking(canvas, world)
            Picture.MOVE, Picture.TURN, Picture.SIZE, Picture.DROP, Picture.COPY -> drawEditing(canvas, world)
            else -> drawGame(canvas, world)
        }
    }

    private fun SketchWorld.ground(fill: Int = ColorUtils.setAlphaComponent(accentLight, FLOOR_ALPHA)) =
        floor(FLOOR, fill, gridColor, unit * THIN)

    private fun SketchWorld.cube(x: Float = 0f, y: Float = 0f, z: Float = 0f, size: Float = 2f, turned: Float = 0f, isSelected: Boolean = false, color: Int = CUBE) {
        shadow(Spot(x, y, z), size * SHADOW_SIZE)
        box(Spot(x, y, z), Spot(size, size, size), color, turned, if (isSelected) SELECTION else null)
    }

    /** A small blocky hero who looks to where [turned] says. */
    private fun SketchWorld.hero(x: Float, y: Float, z: Float, turned: Float, step: Float = 0f) {
        shadow(Spot(x, y, z), HERO_SHADOW)
        val radians = Math.toRadians(turned.toDouble())
        val ahead = PointF(sin(radians).toFloat(), cos(radians).toFloat())
        fun part(side: Float, front: Float, up: Float, size: Spot, color: Int) = box(
            Spot(x + ahead.y * side + ahead.x * front, y + up, z - ahead.x * side + ahead.y * front), size, color, turned
        )
        val swing = sin(step) * STEP
        part(-0.28f, swing, 0f, Spot(0.36f, 0.6f, 0.4f), TROUSERS)
        part(0.28f, -swing, 0f, Spot(0.36f, 0.6f, 0.4f), TROUSERS)
        part(0f, 0f, 0.6f, Spot(1.05f, 0.95f, 0.6f), SHIRT)
        part(0f, 0f, 1.55f, Spot(0.85f, 0.75f, 0.75f), SKIN)
        part(0f, 0f, 2.3f, Spot(0.95f, 0.2f, 0.85f), HAIR)
        part(-0.2f, 0.39f, 1.9f, Spot(0.14f, 0.18f, 0.04f), Color.BLACK)
        part(0.2f, 0.39f, 1.9f, Spot(0.14f, 0.18f, 0.04f), Color.BLACK)
    }

    private fun SketchWorld.arrow(canvas: Canvas, from: Spot, to: Spot, color: Int, name: String? = null) {
        line(from, to, color, unit * THICK)
        val end = project(to)
        val start = project(from)
        val length = PointF.length(end.x - start.x, end.y - start.y).coerceAtLeast(1f)
        val x = (end.x - start.x) / length * unit * TIP
        val y = (end.y - start.y) / length * unit * TIP
        path.rewind()
        path.moveTo(end.x + x * 1.6f, end.y + y * 1.6f)
        path.lineTo(end.x - y, end.y + x)
        path.lineTo(end.x + y, end.y - x)
        path.close()
        fill(color)
        canvas.drawPath(path, paint)
        name?.let { text(canvas, it, end.x + x * 3.4f, end.y + y * 3.4f, unit * 9, color, true) }
    }

    private fun SketchWorld.arrows(canvas: Canvas, at: Spot, length: Float = 2.3f, names: Boolean = false) {
        arrow(canvas, at, at.copy(x = at.x + length), RED, "x".takeIf { names })
        arrow(canvas, at, at.copy(y = at.y + length), GREEN, "y".takeIf { names })
        arrow(canvas, at, at.copy(z = at.z + length), BLUE, "z".takeIf { names })
    }

    private fun fill(color: Int) {
        paint.style = Paint.Style.FILL
        paint.color = color
    }

    private fun stroke(color: Int, thickness: Float) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = thickness
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = color
    }

    /** Text with its middle at the given point. It gets smaller if it is wider than [widest]. */
    private fun text(
        canvas: Canvas, text: String, x: Float, y: Float, size: Float, color: Int, isBold: Boolean = false,
        widest: Float = Float.MAX_VALUE, align: Paint.Align = Paint.Align.CENTER
    ) {
        fill(color)
        paint.typeface = if (isBold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        paint.textSize = size
        paint.textAlign = align
        val width = paint.measureText(text)
        if (width > widest) {
            paint.textSize = size * widest / width
        }
        canvas.drawText(text, x, y - (paint.ascent() + paint.descent()) / 2, paint)
    }

    private fun card(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float, color: Int, corner: Float = 4f) {
        fill(color)
        box.set(left, top, right, bottom)
        canvas.drawRoundRect(box, unit * corner, unit * corner, paint)
    }

    /** A finger on the screen. Without [isDown] it is above it. */
    private fun finger(canvas: Canvas, point: PointF, isDown: Boolean = true) {
        fill(ColorUtils.setAlphaComponent(touchColor, if (isDown) TOUCH_ALPHA else HOVER_ALPHA))
        canvas.drawCircle(point.x, point.y, unit * if (isDown) 8f else 6f, paint)
        if (isDown) {
            stroke(touchColor, unit)
            canvas.drawCircle(point.x, point.y, unit * (8f + 3f * loop(0.8f)), paint)
        }
        fill(touchColor)
        canvas.drawCircle(point.x, point.y, unit * 3.4f, paint)
    }

    private fun icon(canvas: Canvas, id: Int, x: Float, y: Float, size: Float, color: Int) {
        val drawable = AppCompatResources.getDrawable(context, id)?.mutate() ?: return
        drawable.setTint(color)
        // Some icons have empty space at the sides.
        val scale = size / 2 / minOf(drawable.intrinsicWidth, drawable.intrinsicHeight).coerceAtLeast(1)
        val halfWidth = drawable.intrinsicWidth * scale
        val halfHeight = drawable.intrinsicHeight * scale
        drawable.setBounds((x - halfWidth).toInt(), (y - halfHeight).toInt(), (x + halfWidth).toInt(), (y + halfHeight).toInt())
        drawable.draw(canvas)
    }

    // The app

    /** The three dots of a project are tapped, and the menu opens. */
    private fun drawMenu(canvas: Canvas) {
        val part = loop(4.5f)
        val left = width * 0.14f
        val right = width * 0.86f
        card(canvas, left, unit * 10, right, unit * 120, color(R.color.md_surface))
        text(canvas, "⋮", right - unit * 7, unit * 20, unit * 13, textColor, true)
        repeat(3) { index ->
            val top = unit * (34 + index * 22)
            card(canvas, left + unit * 6, top, right - unit * 6, top + unit * 17, cardColor)
            card(canvas, left + unit * 10, top + unit * 3, left + unit * 21, top + unit * 14, listOf(SKIN, GRASS, CUBE)[index])
        }
        val opened = during(part, 0.22f, 0.32f)
        if (opened > 0f) {
            val items = listOf(null) + texts.ifEmpty { listOf(null) } + listOf(null)
            val menuLeft = mix(right, width * 0.36f, opened)
            val menuHeight = (items.size * 16f + 6) * opened
            card(canvas, menuLeft - unit, unit * 13, right - unit * 2, unit * (15 + menuHeight), gridColor)
            card(canvas, menuLeft, unit * 14, right - unit * 3, unit * (14 + menuHeight), cardColor)
            if (opened == 1f) {
                drawMenuItems(canvas, items, menuLeft, right - unit * 3, part)
            }
        }
        val dots = PointF(right - unit * 7, unit * 20)
        val item = PointF(width * 0.56f, unit * 41)
        val way = during(part, 0.4f, 0.6f)
        finger(canvas, PointF(mix(dots.x, item.x, way), mix(dots.y, item.y, way)), part in 0.14f..0.3f || part > 0.66f)
    }

    private fun drawMenuItems(canvas: Canvas, items: List<String?>, left: Float, right: Float, part: Float) {
        items.forEachIndexed { index, text ->
            val middle = unit * (25 + index * 16)
            if (text == null) {
                card(canvas, left + unit * 6, middle - unit * 2, left + unit * 34, middle + unit * 2, gridColor, 2f)
            } else {
                if (index == 1 && part > 0.66f) {
                    card(canvas, left + unit * 2, middle - unit * 7, right - unit * 2, middle + unit * 7, accentLight)
                }
                text(canvas, text, left + unit * 6, middle, unit * 7.5f, textColor, true, right - left - unit * 12, Paint.Align.LEFT)
            }
        }
    }

    private fun drawForm(canvas: Canvas) {
        val shown = (loop(5f) * (texts.size + 1)).toInt()
        val left = width * 0.16f
        val right = width * 0.84f
        card(canvas, left, unit * 6, right, unit * 94, color(R.color.md_surface), 6f)
        icon(canvas, R.drawable.ic_edit, right - unit * 10, unit * 15, unit * 12, accent)
        texts.forEachIndexed { index, label ->
            val top = unit * (10 + index * 20)
            text(canvas, label, left + unit * 7, top + unit * 4, unit * 6, textColor, true, width * 0.45f, Paint.Align.LEFT)
            card(canvas, left + unit * 7, top + unit * 9, right - unit * 20, top + unit * 15, if (index == shown) accentLight else cardColor, 2f)
            card(canvas, left + unit * 10, top + unit * 11, left + unit * (30 + index * 9), top + unit * 13, gridColor, 1f)
        }
    }

    private fun drawFiles(canvas: Canvas, names: List<String>, isTogether: Boolean) {
        val part = loop(5f)
        val middle = PointF(width / 2f, unit * 70)
        icon(canvas, R.drawable.ic_folder, middle.x, middle.y, unit * 46, accent)
        names.forEachIndexed { index, name ->
            val start = if (isTogether) 0.45f else 0.1f + index * 0.18f
            val way = during(part, start, start + 0.25f)
            val x = mix(width * (index + 1f) / (names.size + 1), middle.x, way)
            val y = mix(unit * 24, middle.y, way)
            val size = 1f - way * 0.75f
            if (way < 1f) {
                drawFile(canvas, name, x, y, size)
                val picked = isTogether && part > 0.08f + index * 0.1f
                if (picked) {
                    fill(GREEN)
                    canvas.drawCircle(x + unit * 9 * size, y - unit * 13 * size, unit * 5 * size, paint)
                    text(canvas, "✓", x + unit * 9 * size, y - unit * 13 * size, unit * 7 * size, Color.WHITE, true)
                }
            }
        }
        if (isTogether && part < 0.4f) {
            val index = (part / 0.12f).toInt().coerceAtMost(names.lastIndex)
            finger(canvas, PointF(width * (index + 1f) / (names.size + 1), unit * 32))
        }
    }

    private fun drawFile(canvas: Canvas, name: String, x: Float, y: Float, size: Float) {
        card(canvas, x - unit * 11 * size, y - unit * 15 * size, x + unit * 11 * size, y + unit * 15 * size, accent, 3 * size)
        text(canvas, name, x, y + unit * 2 * size, unit * 7.5f * size, onAccent, true, unit * 19 * size)
    }

    private fun label(canvas: Canvas, name: String, x: Float, y: Float) {
        val half = unit * (6 + name.length * 2.4f)
        card(canvas, x - half, y - unit * 6, x + half, y + unit * 6, accent, 6f)
        text(canvas, name, x, y, unit * 7.5f, onAccent, true)
    }

    private fun drawId(canvas: Canvas, world: SketchWorld) {
        world.target = Spot(0f, 1.4f, 0f)
        world.distance = 11f
        world.ground()
        world.hero(0f, 0f, 0f, 20f + 15f * swing(4f))
        world.finish()
        val top = world.project(Spot(0f, 2.9f, 0f))
        label(canvas, "hero", top.x, top.y - unit * 6 + unit * swing(2f))
    }

    private fun drawReplace(canvas: Canvas, world: SketchWorld) {
        val part = loop(4f)
        world.target = Spot(0f, 1.4f, 0f)
        world.distance = 11f
        world.ground()
        if (part < 0.5f) {
            world.box(Spot(0f, 0f, 0f), Spot(1f, 1.6f, 0.7f), Color.LTGRAY, 20f)
            world.box(Spot(0f, 1.6f, 0f), Spot(0.8f, 0.8f, 0.8f), Color.LTGRAY, 20f)
        } else {
            world.hero(0f, 0f, 0f, 20f)
        }
        world.finish()
        val top = world.project(Spot(0f, 2.9f, 0f))
        label(canvas, "hero", top.x, top.y - unit * 6)
    }

    // The editor

    private fun drawLooking(canvas: Canvas, world: SketchWorld) {
        val part = loop(5f)
        when (picture) {
            Picture.AXES -> {
                world.turn = 30f + 14f * swing(9f)
                world.ground()
                world.arrows(canvas, Spot(0f, 0f, 0f), 3f, true)
            }
            Picture.GRID -> {
                world.ground()
                val count = 1 + (loop(3f) * 2).toInt()
                repeat(count) { index ->
                    val x = -1f + index
                    world.polygon(listOf(Spot(x, 0f, 1f), Spot(x + 1, 0f, 1f), Spot(x + 1, 0f, 2f), Spot(x, 0f, 2f)), SELECTION)
                }
                world.cube()
                world.finish()
            }
            Picture.ADD -> drawAdd(canvas, world, part)
            Picture.ORBIT -> {
                val way = swing(5f)
                world.turn = 28f - way * 45f
                world.ground()
                world.cube()
                world.finish()
                finger(canvas, PointF(width * (0.5f + way * 0.28f), unit * 86))
            }
            Picture.ZOOM -> {
                val way = (1 + swing(4f)) / 2
                world.distance = mix(19f, 9f, way)
                world.ground()
                world.cube()
                world.finish()
                finger(canvas, PointF(width / 2f - unit * mix(14f, 45f, way), unit * mix(58f, 80f, way)))
                finger(canvas, PointF(width / 2f + unit * mix(14f, 45f, way), unit * mix(44f, 22f, way)))
            }
            Picture.SELECT -> {
                world.ground()
                val isFirst = part < 0.5f
                world.cube(-2.2f, isSelected = isFirst && part > 0.15f)
                world.cube(2.2f, isSelected = !isFirst && part > 0.65f, color = GRASS)
                world.finish()
                val isDown = part % 0.5f > 0.12f && part % 0.5f < 0.3f
                finger(canvas, world.project(Spot(if (isFirst) -2.2f else 2.2f, 1.2f, 0.5f)), isDown)
            }
            else -> drawStartView(canvas, world)
        }
    }

    private fun drawAdd(canvas: Canvas, world: SketchWorld, part: Float) {
        world.ground()
        val fall = during(part, 0.28f, 0.45f)
        if (part > 0.28f) {
            world.cube(y = (1 - fall) * 4f, isSelected = part > 0.45f)
        }
        world.finish()
        val button = PointF(width - unit * 20, unit * 80)
        card(canvas, button.x - unit * 11, button.y - unit * 11, button.x + unit * 11, button.y + unit * 11, accent, 7f)
        text(canvas, "+", button.x, button.y, unit * 17, onAccent, true)
        finger(canvas, button, part in 0.12f..0.28f)
    }

    /** One sees from outside where the camera stands and what it sees. */
    private fun drawStartView(canvas: Canvas, world: SketchWorld) {
        world.turn = 48f
        world.distance = 17f
        world.ground()
        val angle = 0.5f * swing(6f)
        val eye = Spot(sin(angle) * 5f, 2.6f, cos(angle) * 5f)
        world.cube()
        world.finish()
        listOf(Spot(-1.3f, 2.3f, 0f), Spot(1.3f, 2.3f, 0f), Spot(1.3f, 0f, 0f), Spot(-1.3f, 0f, 0f)).forEach {
            world.line(eye, it, ColorUtils.setAlphaComponent(touchColor, TOUCH_ALPHA * 2), unit)
        }
        val point = world.project(eye)
        fill(touchColor)
        canvas.drawCircle(point.x, point.y, unit * 9, paint)
        icon(canvas, R.drawable.ic_video_pos, point.x, point.y, unit * 12, color(R.color.md_on_tertiary))
    }

    private fun drawEditing(canvas: Canvas, world: SketchWorld) {
        when (picture) {
            Picture.MOVE -> drawMove(canvas, world)
            Picture.TURN -> drawTurn(canvas, world)
            Picture.SIZE -> {
                world.ground()
                val size = 2f + swing(4f)
                world.cube(size = size, isSelected = true)
                world.finish()
                finger(canvas, PointF(width / 2f, unit * (56 - 22 * swing(4f))))
            }
            Picture.DROP -> {
                val part = loop(3.5f)
                world.target = Spot(0f, 2f, 0f)
                world.ground()
                world.box(Spot(0f, 0f, 0f), Spot(3f, 1f, 3f), GRASS)
                world.box(Spot(0f, mix(3.6f, 1f, during(part, 0.35f, 0.5f)), 0f), Spot(1.6f, 1.6f, 1.6f), CUBE, 0f, SELECTION)
                world.finish()
                val x = unit * 20
                card(canvas, x - unit * 11, unit * 69, x + unit * 11, unit * 91, accentLight, 7f)
                icon(canvas, R.drawable.ic_three_drop, x, unit * 80, unit * 14, accent)
                finger(canvas, PointF(x, unit * 80), part in 0.2f..0.4f)
            }
            else -> {
                world.ground()
                val count = 1 + (loop(4f) * 4).toInt()
                repeat(count) { world.cube(-3f + it * 2f, isSelected = it == count - 1) }
                world.finish()
            }
        }
    }

    private fun drawMove(canvas: Canvas, world: SketchWorld) {
        val part = loop(7f)
        val x = snap(3f * (during(part, 0.1f, 0.3f) - during(part, 0.75f, 0.95f)))
        val y = snap(2f * (during(part, 0.42f, 0.58f) - during(part, 0.62f, 0.75f)))
        world.target = Spot(1f, 1.4f, 0f)
        world.distance = 15f
        world.ground()
        world.cube(x, y, isSelected = true)
        world.finish()
        val middle = Spot(x, y + 1, 0f)
        world.arrows(canvas, middle)
        val isUp = part in 0.36f..0.75f
        val isMoving = part in 0.06f..0.32f || part in 0.4f..0.75f || part > 0.78f
        finger(canvas, world.project(if (isUp) middle.copy(y = middle.y + 2.3f) else middle.copy(x = middle.x + 2.3f)), isMoving)
    }

    private fun snap(value: Float) = round(value * 2) / 2

    private fun drawTurn(canvas: Canvas, world: SketchWorld) {
        val angle = round(60f * swing(6f) / SNAP_ANGLE) * SNAP_ANGLE
        world.ground()
        world.cube(turned = angle, isSelected = true)
        world.finish()
        fun ring(color: Int, spot: (Float, Float) -> Spot) {
            val around = (0..RING).map { it * 2 * PI.toFloat() / RING }.map { spot(cos(it) * 2.1f, sin(it) * 2.1f) }
            around.zipWithNext().forEach { (from, to) -> world.line(from, to, color, unit * 1.6f) }
        }
        ring(RED) { a, b -> Spot(0f, 1 + a, b) }
        ring(BLUE) { a, b -> Spot(a, 1 + b, 0f) }
        ring(GREEN) { a, b -> Spot(a, 1f, b) }
        val radians = Math.toRadians(angle + 35.0)
        finger(canvas, world.project(Spot(sin(radians).toFloat() * 2.1f, 1f, cos(radians).toFloat() * 2.1f)))
    }

    // The game

    private fun drawGame(canvas: Canvas, world: SketchWorld) {
        world.target = Spot(0f, 1.3f, 0f)
        when (picture) {
            Picture.COLOR -> {
                world.ground()
                val colors = listOf(Color.WHITE, CUBE, GRASS, SKIN)
                val position = loop(6f) * colors.size
                val index = position.toInt()
                val color = ColorUtils.blendARGB(colors[index], colors[(index + 1) % colors.size], during(position - index, 0.6f, 1f))
                world.cube(turned = time * 20, color = color)
                world.finish()
            }
            Picture.PHYSICS -> drawPhysics(world)
            Picture.SKY -> drawSky(canvas, world)
            Picture.BLOCKS -> {
                world.ground()
                val grown = during(loop(4f), 0.3f, 0.45f) - during(loop(4f), 0.85f, 1f)
                world.cube(size = 2f + grown, color = ColorUtils.blendARGB(Color.WHITE, CUBE, grown))
                world.finish()
                val top = world.project(Spot(0f, 2.6f + grown, 0f))
                label(canvas, "object", top.x, top.y - unit * 5)
            }
            Picture.MOTION -> {
                world.ground()
                val way = (1 + swing(5f)) / 2
                world.box(Spot(-2.4f, way * 2.4f, 0f), Spot(2f, 0.4f, 2f), GRASS)
                world.shadow(Spot(-2.4f, way * 2.4f, 0f), 1.1f)
                world.box(Spot(2f, 0.8f + 0.2f * swing(2f), 0f), Spot(1.5f, 1.5f, 0.3f), SELECTION, time * 120)
                world.shadow(Spot(2f, 0.8f, 0f), 0.8f)
                world.finish()
            }
            Picture.LIGHT -> drawLight(canvas, world)
            else -> drawHero(canvas, world)
        }
    }

    private fun drawPhysics(world: SketchWorld) {
        val part = loop(3.5f)
        world.target = Spot(0f, 2f, 0f)
        world.ground()
        world.box(Spot(-2.2f, 0f, 0f), Spot(2.4f, 1.4f, 2.4f), GRASS)
        val fall = part * part * 9f
        world.ball(Spot(-2.2f, maxOf(5f - fall, 2.1f), 0f), 0.7f, CUBE)
        // The other box lets the ball through.
        val y = maxOf(5f - fall, 0.7f)
        world.shadow(Spot(2.2f, y, 0f), 0.7f)
        world.finish()
        world.ball(Spot(2.2f, y, 0f), 0.7f, CUBE)
        world.finish()
        world.box(Spot(2.2f, 0f, 0f), Spot(2.4f, 1.4f, 2.4f), ColorUtils.setAlphaComponent(Color.GRAY, GHOST), 0f, gridColor)
        world.finish()
    }

    private fun drawSky(canvas: Canvas, world: SketchWorld) {
        val colors = listOf("#87CEEB", "#FFB27A", "#26315F").map { it.toColorInt() }
        val position = loop(7f) * colors.size
        val index = position.toInt()
        canvas.drawColor(ColorUtils.blendARGB(colors[index], colors[(index + 1) % colors.size], during(position - index, 0.6f, 1f)))
        world.tilt = 12f
        world.ground(GRASS)
        world.cube()
        world.finish()
    }

    private fun drawLight(canvas: Canvas, world: SketchWorld) {
        val way = swing(7f)
        canvas.drawColor(ColorUtils.blendARGB(SKY, EVENING, abs(way)))
        world.tilt = 20f
        world.ground(ColorUtils.blendARGB(GRASS, EVENING, abs(way) * 0.3f))
        val shift = way * 3.5f
        world.polygon(
            listOf(Spot(-1f, 0f, 1f), Spot(1f, 0f, 1f), Spot(1 + shift, 0f, -1.6f), Spot(-1 + shift, 0f, -1.6f)),
            ColorUtils.setAlphaComponent(Color.BLACK, GHOST)
        )
        world.box(Spot(0f, 0f, 0f), Spot(2f, 2f, 2f), CUBE)
        world.finish()
        fill(SELECTION)
        canvas.drawCircle(width * (0.5f - way * 0.36f), unit * (16 + 16 * abs(way)), unit * 8, paint)
    }

    private fun drawHero(canvas: Canvas, world: SketchWorld) {
        val part = loop(5f)
        val step = time * 9
        when (picture) {
            Picture.JOYSTICK -> drawJoystick(canvas, world, step)
            Picture.JUMP -> {
                world.ground()
                val isWaving = part > 0.5f
                val height = if (isWaving) abs(sin(part * 8 * PI.toFloat())) * 1.1f else 0f
                world.hero(0f, height, 0f, 25f + if (isWaving) part * 720f else 0f, if (isWaving) 0f else step)
                world.finish()
            }
            Picture.FOLLOW -> {
                world.turn = 180f + 25f * swing(6f)
                world.target = Spot(0f, 1.6f, 0f)
                world.distance = 11f
                drawWalking(world, step)
            }
            Picture.TOP -> {
                world.tilt = mix(50f, 84f, (1 + swing(6f)) / 2)
                world.turn = 0f
                drawWalking(world, step)
            }
            Picture.TOUCH -> {
                world.ground()
                val x = mix(-3.4f, 3.4f, during(part, 0.05f, 0.8f))
                if (x < 0.6f) {
                    coin(world, 1.2f, 0f)
                }
                world.hero(x, 0f, 0f, 90f, step)
                world.finish()
                if (x >= 0.6f) {
                    val point = world.project(Spot(1.2f, 2.6f + part, 0f))
                    text(canvas, "+1", point.x, point.y, unit * 14, touchColor, true)
                }
            }
            else -> {
                world.target = Spot(0f, 1f, 0f)
                world.distance = 15f
                canvas.drawColor(SKY)
                world.ground(GRASS)
                listOf(Spot(-3f, 0f, -2f), Spot(3f, 0f, -3f), Spot(3.4f, 0f, 1.4f)).forEach { world.box(it, Spot(1.6f, 1.2f, 1.6f), SKIN) }
                coin(world, -3f, -2f, 2.2f)
                coin(world, 3f, -3f, 2.2f)
                val angle = time
                world.hero(sin(angle) * 1.8f, 0f, cos(angle) * 1.8f, Math.toDegrees(angle.toDouble()).toFloat() + 90f, step)
                world.finish()
            }
        }
    }

    private fun coin(world: SketchWorld, x: Float, z: Float, height: Float = 0.9f) {
        world.ball(Spot(x, height + 0.15f * swing(1.6f), z), 0.5f, SELECTION)
    }

    /** The hero stays in the middle while the world passes by. */
    private fun drawWalking(world: SketchWorld, step: Float) {
        world.ground()
        val way = time * 1.6f
        listOf(Spot(-2.6f, 0f, 0f), Spot(2.4f, 0f, 3f), Spot(-2.2f, 0f, 6f), Spot(2.8f, 0f, 8f)).forEach {
            val z = (it.z - way).mod(WAY) - WAY / 2
            world.box(it.copy(z = z), Spot(1.2f, 1.2f, 1.2f), GRASS)
        }
        world.hero(0f, 0f, 0f, 0f, step)
        world.finish()
    }

    private fun drawJoystick(canvas: Canvas, world: SketchWorld, step: Float) {
        val angle = time * 1.1f
        world.target = Spot(-0.8f, 1.2f, 0f)
        world.turn = 0f
        world.tilt = 35f
        world.ground()
        world.hero(1.4f + sin(angle) * 1.6f, 0f, -cos(angle) * 1.6f, 180f - Math.toDegrees(angle.toDouble()).toFloat() - 90f, step)
        world.finish()
        val middle = PointF(width * 0.2f, unit * 66)
        fill(ColorUtils.setAlphaComponent(accent, TOUCH_ALPHA))
        canvas.drawCircle(middle.x, middle.y, unit * 22, paint)
        stroke(accent, unit)
        canvas.drawCircle(middle.x, middle.y, unit * 22, paint)
        // The hero walks to where the knob points.
        finger(canvas, PointF(middle.x + cos(angle) * unit * 13, middle.y + sin(angle) * unit * 13))
    }

    private companion object {
        const val ASPECT = 0.62f
        const val HIGHEST = 0.45f
        const val CORNER = 9f
        const val MILLISECONDS = 1000f
        const val STILL = 1.5f
        const val THIN = 0.4f
        const val THICK = 1.8f
        const val TIP = 3f
        const val FLOOR = 5
        const val FLOOR_ALPHA = 110
        const val GRID_ALPHA = 50
        const val TOUCH_ALPHA = 90
        const val HOVER_ALPHA = 40
        const val GHOST = 90
        const val SNAP_ANGLE = 15f
        const val RING = 40
        const val WAY = 11f
        const val STEP = 0.22f
        const val SHADOW_SIZE = 0.62f
        const val HERO_SHADOW = 0.75f
        val RED = "#FF4B55".toColorInt()
        val GREEN = "#37B84D".toColorInt()
        val BLUE = "#3D8BFF".toColorInt()
        val SELECTION = "#FFB300".toColorInt()
        val CUBE = "#4F8DF7".toColorInt()
        val GRASS = "#6FBF5E".toColorInt()
        val SKIN = "#F2A76B".toColorInt()
        val SHIRT = "#F15B5B".toColorInt()
        val TROUSERS = "#34508C".toColorInt()
        val HAIR = "#4A3226".toColorInt()
        val SKY = "#9BD6F5".toColorInt()
        val EVENING = "#F7A072".toColorInt()
    }
}
