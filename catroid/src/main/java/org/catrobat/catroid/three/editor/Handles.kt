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

import com.badlogic.gdx.graphics.Camera
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.VertexAttributes.Usage
import com.badlogic.gdx.graphics.g3d.Material
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.ModelBatch
import com.badlogic.gdx.graphics.g3d.ModelInstance
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.attributes.IntAttribute
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.BoxShapeBuilder
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.ConeShapeBuilder
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.CylinderShapeBuilder
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.EllipseShapeBuilder
import com.badlogic.gdx.math.Intersector
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.Disposable
import kotlin.math.abs

enum class Axis(val direction: Vector3, val color: Color) {
    X(Vector3(1f, 0f, 0f), Color.valueOf("FF4B55")),
    Y(Vector3(0f, 1f, 0f), Color.valueOf("4CD964")),
    Z(Vector3(0f, 0f, 1f), Color.valueOf("3D8BFF"));

    /** Brings something that points up to the direction of this axis. */
    fun orient(matrix: Matrix4): Matrix4 = when (this) {
        X -> matrix.rotate(Vector3.Z, -90f)
        Y -> matrix
        Z -> matrix.rotate(Vector3.X, 90f)
    }
}

enum class EditMode { MOVE, TURN, SIZE }

/** The arrows and rings at the selected object. They always have the same size on the screen. */
class Handles : Disposable {
    private val batchDelegate = lazy(LazyThreadSafetyMode.NONE) { ModelBatch() }
    private val batch by batchDelegate
    private val models = EditMode.entries.associateWith { mode -> Axis.entries.associateWith { create(mode, it) } }
    private val instances = models.mapValues { (_, axes) -> axes.mapValues { ModelInstance(it.value) } }
    private val center = Vector3()
    private val view = Vector3()
    private var scale = 1f

    private fun create(mode: EditMode, axis: Axis): Model = ModelBuilder().run {
        begin()
        val material = Material(ColorAttribute.createDiffuse(axis.color), IntAttribute.createCullFace(GL20.GL_NONE))
        val part = part("handle", GL20.GL_TRIANGLES, (Usage.Position or Usage.Normal).toLong(), material)
        if (mode == EditMode.TURN) {
            EllipseShapeBuilder.build(
                part, 2 * RING, 2 * RING, 2 * (RING - RING_WIDTH), 2 * (RING - RING_WIDTH), DIVISIONS, Vector3.Zero, Vector3.Y
            )
            CylinderShapeBuilder.build(part, 2 * RING, RING_WIDTH, 2 * RING, DIVISIONS, 0f, 360f, false)
        } else {
            part.setVertexTransform(Matrix4().translate(0f, SHAFT / 2, 0f))
            CylinderShapeBuilder.build(part, SHAFT_WIDTH, SHAFT, SHAFT_WIDTH, 12)
            part.setVertexTransform(Matrix4().translate(0f, SHAFT + TIP / 2, 0f))
            if (mode == EditMode.MOVE) {
                ConeShapeBuilder.build(part, TIP * 0.8f, TIP, TIP * 0.8f, 20)
            } else {
                BoxShapeBuilder.build(part, TIP * 0.7f, TIP * 0.7f, TIP * 0.7f)
            }
        }
        end()
    }

    fun update(camera: Camera, position: Vector3) {
        center.set(position)
        view.set(position).sub(camera.position)
        scale = view.len() * ON_SCREEN
        view.nor()
    }

    fun draw(camera: Camera, mode: EditMode, active: Axis?) {
        batch.begin(camera)
        for ((axis, instance) in instances.getValue(mode)) {
            if (!isUseful(mode, axis)) {
                continue
            }
            axis.orient(instance.transform.setToTranslation(center)).scale(scale, scale, scale)
            (instance.materials.first().get(ColorAttribute.Diffuse) as ColorAttribute).color
                .set(axis.color).lerp(Color.WHITE, if (axis == active) 0.6f else 0f)
            batch.render(instance)
        }
        batch.end()
    }

    /** Finds the handle at a point of the screen. [project] brings a point of the world to the screen. */
    fun find(mode: EditMode, point: Vector2, reach: Float, project: (Vector3) -> Vector2): Axis? =
        Axis.entries.filter { isUseful(mode, it) }.map { it to distance(mode, it, point, project) }.filter { it.second < reach }.minByOrNull { it.second }?.first

    /** An arrow that points to the viewer cannot be pulled, and it would cover the object. */
    private fun isUseful(mode: EditMode, axis: Axis) =
        if (mode == EditMode.TURN) abs(view.dot(axis.direction)) > FROM_THE_SIDE else abs(view.dot(axis.direction)) < FROM_THE_FRONT

    private fun distance(mode: EditMode, axis: Axis, point: Vector2, project: (Vector3) -> Vector2): Float {
        if (mode != EditMode.TURN) {
            val start = project(Vector3(center).mulAdd(axis.direction, scale * SHAFT * 0.6f))
            val end = project(Vector3(center).mulAdd(axis.direction, scale * (SHAFT + TIP)))
            return Intersector.distanceSegmentPoint(start, end, point)
        }
        val transform = axis.orient(Matrix4().translate(center)).scale(scale, scale, scale)
        return (0 until RING_POINTS).minOf { index ->
            val angle = 360f * index / RING_POINTS
            project(Vector3(MathUtils.cosDeg(angle) * RING, 0f, MathUtils.sinDeg(angle) * RING).mul(transform)).dst(point)
        }
    }

    override fun dispose() {
        if (batchDelegate.isInitialized()) {
            batch.dispose()
        }
        models.values.forEach { axes -> axes.values.forEach(Model::dispose) }
    }

    private companion object {
        const val FROM_THE_FRONT = 0.93f
        const val FROM_THE_SIDE = 0.12f
        const val ON_SCREEN = 0.16f
        const val SHAFT = 0.8f
        const val SHAFT_WIDTH = 0.05f
        const val TIP = 0.25f
        const val RING = 1f
        const val RING_WIDTH = 0.06f
        const val RING_POINTS = 72
        const val DIVISIONS = 64
    }
}
