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
package org.catrobat.catroid.three.editor

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Intersector
import com.badlogic.gdx.math.Plane
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.math.collision.Ray
import com.badlogic.gdx.utils.Disposable
import org.catrobat.catroid.three.Appearance
import org.catrobat.catroid.three.ModelSource
import org.catrobat.catroid.three.Object3D
import org.catrobat.catroid.three.Placement
import org.catrobat.catroid.three.Renderer3D
import org.catrobat.catroid.three.SceneContent
import org.catrobat.catroid.three.ScreenArea
import org.catrobat.catroid.three.World3D
import org.catrobat.catroid.three.model.Shape
import kotlin.math.abs
import kotlin.math.round

/** What the buttons around the editor have to know. */
data class EditorState(
    val ids: List<String> = emptyList(),
    val selected: Placement? = null,
    val animations: List<String> = emptyList(),
    val hasSky: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false
)

/** How the user changed the view: with one finger around the scene, or with two to another place or nearer. */
enum class EditorLook { TURNED, MOVED }

/**
 * The editor in which 3D objects are placed with the fingers. One finger moves the selected object or turns
 * the camera, two fingers move the camera and bring it nearer. Everything here runs on the thread that draws.
 */
class Editor3D(
    models: ModelSource, content: SceneContent, private val background: Color,
    private val onLook: (EditorLook) -> Unit = {}, private val onChange: (EditorState) -> Unit
) : InputAdapter(), Disposable {
    val world = World3D(models)
    var mode = EditMode.MOVE

    /** Whether objects are placed at round numbers. */
    var isSnapping = true


    // The graphics chip is not needed before something is drawn.
    private val rendererDelegate = lazy(LazyThreadSafetyMode.NONE) { Renderer3D() }
    private val renderer by rendererDelegate
    private val linesDelegate = lazy(LazyThreadSafetyMode.NONE) { ShapeRenderer() }
    private val lines by linesDelegate
    private val handles = Handles()
    private val camera = EditorCamera(world.camera)
    private val undo = ArrayList<SceneContent>()
    private val redo = ArrayList<SceneContent>()
    private var start = Pair(Vector3(content.camera), Vector3(content.target))
    private var selected: Object3D? = null

    /** Only one object can be moved. Taps do not select another one. */
    private var isPinned = false

    /** Objects whose file cannot be shown at the moment. They must not get lost. */
    private var hidden = emptyList<Placement>()
    private var width = 1
    private var height = 1

    init {
        world.isRunning = false
        show(content)
        camera.set(content.camera, content.target)
        tell()
    }

    // Changing the scene

    private fun show(content: SceneContent) {
        world.show(content)
        hidden = content.objects.filter { world.find(it.id) == null }
    }

    fun content() = SceneContent(
        world.objects.map { it.toPlacement() } + hidden, Vector3(start.first), Vector3(start.second), world.sky?.cpy()
    )

    private fun tell() = onChange(
        EditorState(
            world.objects.map { it.id }, selected?.toPlacement(), selected?.loaded?.animations.orEmpty(),
            world.sky != null, undo.isNotEmpty(), redo.isNotEmpty()
        )
    )

    private fun remember(content: SceneContent = content()) {
        undo.add(content)
        if (undo.size > MAX_UNDO) {
            undo.removeAt(0)
        }
        redo.clear()
    }

    private fun change(action: () -> Unit) {
        val before = content()
        action()
        if (content() != before) {
            remember(before)
        }
        tell()
    }

    fun undo() = restore(undo, redo)

    fun redo() = restore(redo, undo)

    private fun restore(from: ArrayList<SceneContent>, to: ArrayList<SceneContent>) {
        val content = from.removeLastOrNull() ?: return
        to.add(content())
        replace(content)
    }

    /** Tries again to show the objects whose file could not be shown. */
    fun showHidden() {
        if (hidden.isNotEmpty()) {
            replace(content())
        }
    }

    private fun replace(content: SceneContent) {
        val id = selected?.id
        val position = Vector3(world.camera.position)
        val target = Vector3(world.camera.target)
        show(content)
        world.camera.position.set(position)
        world.camera.target.set(target)
        start = Pair(Vector3(content.camera), Vector3(content.target))
        selected = id?.let(world::find)
        tell()
    }

    /** Puts a new object to where the camera looks and selects it. */
    fun add(appearance: Appearance, id: String) = change {
        val item = world.add(unusedId(id), appearance) ?: return@change
        if (appearance.shape != Shape.GROUND) {
            val target = camera.target()
            item.position.set(snap(target.x, GRID), 0f, snap(target.z, GRID))
            drop(item)
            item.loaded.animations.firstOrNull()?.let { item.play(it, true) }
        }
        selected = item
    }

    private fun unusedId(id: String): String =
        if (isUnused(id)) id else generateSequence(2) { it + 1 }.map { "$id $it" }.first(::isUnused)

    private fun isUnused(id: String) = world.find(id) == null && hidden.none { it.id == id }

    fun select(id: String?) {
        selected = id?.let(world::find)
        tell()
    }

    /** Shows the object of [placement] and lets the user move only this one. */
    fun pin(placement: Placement) {
        isPinned = true
        selected = world.add(placement) ?: world.add(placement.copy(appearance = Appearance(Shape.CUBE)))
        selected?.let { camera.show(it.center(Vector3()), maxOf(it.radius, SMALLEST_VIEW)) }
        tell()
    }

    fun changeSelected(action: (Object3D) -> Unit) {
        selected?.let { change { action(it) } }
    }

    fun duplicate() {
        val original = selected ?: return
        change {
            val copy = world.copy(original.id, unusedId(original.id.replace(NUMBER, ""))) ?: return@change
            copy.position.x += maxOf(GRID, snap(original.loaded.bounds.width * original.scale, GRID))
            selected = copy
        }
    }

    fun delete() = changeSelected {
        world.remove(it.id)
        selected = null
    }

    /** Gives the selected object the values of [placement]. An ID that another object has is not taken over. */
    fun replaceSelected(placement: Placement) = changeSelected { item ->
        val changed = (if (isUnused(placement.id)) world.rename(item.id, placement.id) else null) ?: item
        changed.position.set(placement.position)
        changed.rotation.set(placement.rotation)
        changed.size = placement.size
        changed.color.set(placement.color)
        changed.behavior = placement.behavior
        if (placement.animation.isEmpty()) {
            changed.stopAnimation()
        } else if (placement.animation != changed.animation) {
            changed.play(placement.animation, true)
        }
        selected = changed
    }

    /** Puts the selected object onto what is below it. */
    fun drop() = changeSelected(::drop)

    private fun drop(item: Object3D) {
        val top = item.position.y + maxOf(item.height, GRID)
        val ray = Ray(Vector3(item.position.x, top, item.position.z), Vector3(0f, -1f, 0f))
        val below = world.objects.filter { it !== item }.map { it.cast(ray) }.filter { it >= 0f }.minOrNull()
        item.position.y = below?.let { top - it } ?: 0f
    }

    fun setSky(color: Color?) = change { world.sky = color }

    // The camera

    /** The scene starts with what one sees now. */
    fun useViewAsStart() = change { start = Pair(Vector3(world.camera.position), Vector3(world.camera.target)) }

    fun showStart() = camera.set(start.first, start.second)

    fun showSelected() {
        val item = selected
        if (item == null) {
            showStart()
        } else {
            camera.show(item.center(Vector3()), item.radius)
        }
    }

    // Drawing

    fun resize(width: Int, height: Int) {
        this.width = width
        this.height = height
        world.camera.camera.viewportWidth = width.toFloat()
        world.camera.camera.viewportHeight = height.toFloat()
        world.update(0f)
    }

    fun render(delta: Float) {
        world.update(delta)
        val area = ScreenArea(0, 0, width, height)
        Gdx.gl.glViewport(0, 0, width, height)
        Gdx.gl.glClearColor(background.r, background.g, background.b, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT or GL20.GL_DEPTH_BUFFER_BIT)
        renderer.render(world, area)
        drawLines()
        selected?.let { item ->
            handles.update(world.camera.camera, item.center(Vector3()))
            Gdx.gl.glClear(GL20.GL_DEPTH_BUFFER_BIT)
            handles.draw(world.camera.camera, mode, axis)
        }
    }

    private fun drawLines() {
        val lens = world.camera.camera
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST)
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        lines.projectionMatrix = lens.combined
        Gdx.gl.glLineWidth(THIN)
        lines.begin(ShapeRenderer.ShapeType.Line)
        val x = round(world.camera.target.x)
        val z = round(world.camera.target.z)
        for (index in -GRID_SIZE..GRID_SIZE) {
            lineAlong(x + index, z, false)
            lineAlong(z + index, x, true)
        }
        lines.end()
        Gdx.gl.glLineWidth(THICK)
        lines.begin(ShapeRenderer.ShapeType.Line)
        selected?.let { item ->
            lines.color = SELECTION
            lines.transformMatrix = item.placement()
            val bounds = item.loaded.bounds
            lines.box(bounds.min.x, bounds.min.y, bounds.max.z, bounds.width, bounds.height, bounds.depth)
            lines.flush()
            lines.identity()
            // Shows how high the object is above the ground.
            lines.color = Axis.Y.color
            lines.line(item.position.x, 0f, item.position.z, item.position.x, item.position.y, item.position.z)
        }
        lines.end()
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST)
    }

    /** The lines through the origin have the colors of the axes. */
    private fun lineAlong(position: Float, middle: Float, isX: Boolean) {
        val isAxis = position == 0f
        lines.color = if (!isAxis) GRID_COLOR else if (isX) Axis.X.color else Axis.Z.color
        val from = middle - GRID_SIZE
        val to = middle + GRID_SIZE
        if (isX) {
            lines.line(from, 0f, position, to, 0f, position)
        } else {
            lines.line(position, 0f, from, position, 0f, to)
        }
    }

    // Touching

    private val fingers = LinkedHashMap<Int, Vector2>()
    private val first = Vector2()
    private var wasMoved = false
    private var isEditing = false
    private var axis: Axis? = null
    private var before: SceneContent? = null
    private val origin = Vector3()
    private val originalRotation = Vector3()
    private var originalSize = 0f
    private val grabbed = Vector3()

    private fun ray(point: Vector2): Ray = world.camera.camera.getPickRay(point.x, point.y, 0f, 0f, width.toFloat(), height.toFloat())

    private fun project(point: Vector3): Vector2 =
        world.camera.camera.project(point, 0f, 0f, width.toFloat(), height.toFloat()).let { Vector2(it.x, height - it.y) }

    override fun touchDown(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        val point = Vector2(screenX.toFloat(), screenY.toFloat())
        fingers[pointer] = point
        if (fingers.size == 1) {
            first.set(point)
            wasMoved = false
            startEditing(point)
        } else if (isEditing) {
            // The second finger means the camera, so nothing happens to the object.
            if (wasMoved) {
                finishEditing()
            }
            isEditing = false
            axis = null
        }
        return true
    }

    private fun startEditing(point: Vector2) {
        val item = selected ?: return
        val center = item.center(Vector3())
        handles.update(world.camera.camera, center)
        val isTouched = world.pick(ray(point)) === item
        axis = handles.find(mode, point, height * if (isTouched) REACH_ON_OBJECT else REACH, ::project)
        isEditing = axis != null || isTouched
        if (isEditing) {
            before = content()
            origin.set(item.position)
            originalRotation.set(item.rotation)
            originalSize = item.size
            grab(point)?.let(grabbed::set) ?: run { isEditing = false }
        }
    }

    /** The point that is moved with the finger. */
    private fun grab(point: Vector2): Vector3? {
        val ray = ray(point)
        val axis = axis
        if (axis != null && mode != EditMode.TURN) {
            return nearestOnAxis(ray, axis)
        }
        val normal = if (axis != null) axis.direction else Vector3.Y
        val center = if (axis != null) origin.cpy().add(selected!!.center(Vector3()).sub(selected!!.position)) else grabHeight(ray)
        val result = Vector3()
        return if (Intersector.intersectRayPlane(ray, Plane(normal, center), result) && result.dst(ray.origin) < FARTHEST) result else null
    }

    private var heightOfGrab: Vector3? = null

    /** An object is moved at the height where it was touched, so that it stays under the finger. */
    private fun grabHeight(ray: Ray): Vector3 = heightOfGrab ?: run {
        val distance = selected!!.cast(ray)
        ray.getEndPoint(Vector3(), distance).also { heightOfGrab = it }
    }

    private fun nearestOnAxis(ray: Ray, axis: Axis): Vector3? {
        val dot = ray.direction.dot(axis.direction)
        val divisor = 1f - dot * dot
        if (divisor < PARALLEL) {
            return null
        }
        val offset = Vector3(ray.origin).sub(origin)
        val along = (offset.dot(axis.direction) - offset.dot(ray.direction) * dot) / divisor
        return Vector3(origin).mulAdd(axis.direction, along)
    }

    override fun touchDragged(screenX: Int, screenY: Int, pointer: Int): Boolean {
        val finger = fingers[pointer] ?: return false
        val point = Vector2(screenX.toFloat(), screenY.toFloat())
        if (fingers.size == 1 && !wasMoved) {
            if (point.dst(first) < height * TAP_DISTANCE) {
                return true
            }
            wasMoved = true
        }
        if (isEditing) {
            edit(point)
        } else if (fingers.size == 1) {
            camera.orbit((point.x - finger.x) / height, (point.y - finger.y) / height)
            onLook(EditorLook.TURNED)
        } else {
            wasMoved = true
            val other = fingers.entries.first { it.key != pointer }.value
            camera.pan((point.x - finger.x) / height / 2, (point.y - finger.y) / height / 2)
            camera.zoom(point.dst(other).coerceAtLeast(1f) / finger.dst(other).coerceAtLeast(1f))
            onLook(EditorLook.MOVED)
        }
        finger.set(point)
        return true
    }

    private fun edit(point: Vector2) {
        val item = selected ?: return
        val axis = axis
        when (mode) {
            EditMode.MOVE -> {
                val moved = grab(point)?.sub(grabbed) ?: return
                item.position.set(origin)
                if (axis == null || axis == Axis.X) item.position.x = snap(origin.x + moved.x, GRID)
                if (axis == Axis.Y) item.position.y = snap(origin.y + moved.y, GRID)
                if (axis == null || axis == Axis.Z) item.position.z = snap(origin.z + moved.z, GRID)
            }
            EditMode.TURN -> {
                item.rotation.set(originalRotation)
                val angle = if (axis == null) (point.x - first.x) / height * TURN_BY_DRAG else angle(axis, grab(point) ?: return)
                when (axis) {
                    Axis.X -> item.rotation.x = snap(originalRotation.x + angle, SNAP_ANGLE)
                    Axis.Z -> item.rotation.z = snap(originalRotation.z + angle, SNAP_ANGLE)
                    else -> item.rotation.y = snap(originalRotation.y + angle, SNAP_ANGLE)
                }
            }
            EditMode.SIZE -> {
                val center = project(item.center(Vector3()))
                val factor = if (axis != null) {
                    point.dst(center) / first.dst(center).coerceAtLeast(1f)
                } else {
                    Math.pow(SIZE_BY_DRAG, ((first.y - point.y) / height).toDouble()).toFloat()
                }
                item.size = snap(originalSize * factor, SNAP_SIZE).coerceAtLeast(if (isSnapping) SNAP_SIZE else 1f)
            }
        }
        tell()
    }

    private fun angle(axis: Axis, point: Vector3): Float {
        val center = selected!!.center(Vector3())
        val from = Vector3(grabbed).sub(center).nor()
        val to = Vector3(point).sub(center).nor()
        val sine = Vector3(from).crs(to).dot(axis.direction)
        return Math.toDegrees(Math.atan2(sine.toDouble(), from.dot(to).toDouble())).toFloat()
    }

    private fun snap(value: Float, step: Float) = if (isSnapping) round(value / step) * step else value

    override fun touchUp(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        fingers.remove(pointer) ?: return false
        if (fingers.isEmpty()) {
            if (!wasMoved && !isPinned) {
                select(world.pick(ray(first))?.id)
            } else if (wasMoved && isEditing) {
                finishEditing()
            }
        }
        isEditing = false
        axis = null
        heightOfGrab = null
        return true
    }

    private fun finishEditing() {
        before?.let(::remember)
        before = null
        tell()
    }

    override fun touchCancelled(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        wasMoved = true
        return touchUp(screenX, screenY, pointer, button)
    }

    override fun scrolled(amountX: Float, amountY: Float): Boolean {
        camera.zoom(if (abs(amountY) > 0f) Math.pow(SCROLL, -amountY.toDouble()).toFloat() else 1f)
        return true
    }

    override fun dispose() {
        if (rendererDelegate.isInitialized()) {
            renderer.dispose()
        }
        if (linesDelegate.isInitialized()) {
            lines.dispose()
        }
        handles.dispose()
    }

    private companion object {
        const val SMALLEST_VIEW = 2f
        const val MAX_UNDO = 50
        const val GRID = 0.5f
        const val SNAP_ANGLE = 15f
        const val SNAP_SIZE = 10f
        const val GRID_SIZE = 20
        const val THIN = 1.5f
        const val THICK = 4f
        const val REACH = 0.035f
        const val REACH_ON_OBJECT = 0.018f
        const val TAP_DISTANCE = 0.012f
        const val FARTHEST = 80f
        const val PARALLEL = 0.01f
        const val TURN_BY_DRAG = 360f
        const val SIZE_BY_DRAG = 8.0
        const val SCROLL = 1.15
        val GRID_COLOR: Color = Color.valueOf("80808070")
        val SELECTION: Color = Color.valueOf("FFB300")

        /** The number at the end of the ID of a copy. */
        val NUMBER = Regex(" \\d+$")
    }
}
