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
package org.catrobat.catroid.test.ui.paint

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PointF
import android.net.Uri
import android.os.Looper
import android.view.View
import org.catrobat.catroid.ProjectManager
import org.catrobat.catroid.R
import org.catrobat.catroid.content.Project
import org.catrobat.catroid.ui.ImportFromPocketPaintLauncher
import org.catrobat.catroid.ui.ProjectActivity
import org.catrobat.catroid.ui.paint.brush.Brushes
import org.catrobat.catroid.ui.paint.brush.NextBrushTool
import org.catrobat.catroid.ui.paint.vector.SvgReader
import org.catrobat.catroid.ui.paint.vector.SvgWriter
import org.catrobat.catroid.ui.paint.vector.VectorLayers
import org.catrobat.catroid.ui.paint.vector.VectorTool
import org.catrobat.paintroid.MainActivity
import org.catrobat.paintroid.command.serialization.CommandSerializer
import org.catrobat.paintroid.common.LOAD_IMAGE_DEFAULT
import org.catrobat.paintroid.common.LOAD_IMAGE_IMPORT_PNG
import org.catrobat.paintroid.contract.MainActivityContracts
import org.catrobat.paintroid.presenter.MainActivityPresenter
import org.catrobat.paintroid.tools.Tool
import org.catrobat.paintroid.tools.ToolType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import java.io.ByteArrayOutputStream
import java.io.File

/** Uses the brushes and the vector tool in the paint editor. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [28, 34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NextPaintDrawingTest(private val qualifiers: String) {

    private lateinit var controller: ActivityController<MainActivity>
    private val activity: MainActivity
        get() = controller.get()
    private val vectorTool
        get() = activity.toolReference.tool as VectorTool
    private val bitmap: Bitmap
        get() = requireNotNull(activity.layerModel.currentLayer).bitmap
    private val layerDrawing
        get() = VectorLayers.drawingOf(activity.layerModel.currentLayer)

    private val commandSerializer: CommandSerializer
        get() {
            val field = MainActivity::class.java.getDeclaredField("commandSerializer")
            field.isAccessible = true
            return field.get(activity) as CommandSerializer
        }

    private fun open() {
        RuntimeEnvironment.setQualifiers(qualifiers)
        val projectActivity = Robolectric.buildActivity(ProjectActivity::class.java).get()
        ProjectManager.getInstance().currentProject = Project(projectActivity, "Next Paint")
        ImportFromPocketPaintLauncher(projectActivity).startActivityForResult(1)
        val intent: Intent = shadowOf(projectActivity).nextStartedActivityForResult.intent
        controller = Robolectric.buildActivity(MainActivity::class.java, intent).setup()
        idle()
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    /** Commands run on another thread. */
    private fun waitFor(condition: () -> Boolean) {
        val end = System.nanoTime() + 5_000_000_000L
        while (!condition()) {
            assertTrue("Took too long", System.nanoTime() < end)
            Thread.sleep(5)
            idle()
        }
        idle()
    }

    private fun waitForCommands() = waitFor {
        !activity.commandManager.isBusy && (activity.toolReference.tool as? VectorTool)?.isBusy != true
    }

    private fun tap(id: Int) {
        activity.findViewById<View>(id).performClick()
        idle()
    }

    private fun draw(vararg points: Pair<Int, Int>) {
        val tool = requireNotNull(activity.toolReference.tool)
        fun point(place: Pair<Int, Int>) = PointF(place.first.toFloat(), place.second.toFloat())
        tool.handleDown(point(points.first()))
        points.drop(1).forEach { tool.handleMove(point(it), true) }
        tool.handleUp(point(points.last()))
        Thread.sleep(20)
        waitForCommands()
    }

    private fun openVectorTool() {
        open()
        tap(R.id.next_paint_tools_vector)
        assertTrue(activity.toolReference.tool is VectorTool)
    }

    private fun undo() {
        activity.commandManager.undo()
        Thread.sleep(20)
        waitForCommands()
    }

    @Test
    fun testBrushIsSelectedInSheet() {
        open()
        tap(R.id.next_paint_tools_brushes)
        val dialog = ShadowDialog.getLatestDialog()
        assertTrue(dialog.isShowing)
        val list = dialog.findViewById<androidx.recyclerview.widget.RecyclerView>(
            R.id.next_paint_brush_list
        )
        assertEquals(Brushes.all.size, list.adapter?.itemCount)
        list.measure(
            View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.EXACTLY)
        )
        list.layout(0, 0, 600, 600)
        requireNotNull(list.findViewHolderForAdapterPosition(1)).itemView.performClick()
        idle()
        assertEquals(Brushes.all[1], (activity.toolReference.tool as NextBrushTool).brush)
    }

    @Test
    fun testBrushDrawsAndIsUndone() {
        open()
        val tool = activity.toolReference.tool as NextBrushTool
        tool.select(Brushes.find("oil"))
        draw(100 to 100, 150 to 120, 200 to 100)
        waitFor { bitmap.getPixel(150, 110) != 0 }
        activity.commandManager.undo()
        waitFor { VectorLayers.isEmpty(bitmap) }
    }

    @Test
    fun testVectorShapesStayEditable() {
        openVectorTool()
        tap(R.id.next_paint_vector_rectangle)
        draw(50 to 50, 100 to 100, 150 to 150)
        assertEquals(VectorTool.Mode.SELECT, vectorTool.mode)
        assertEquals(1, vectorTool.selection.size)
        vectorTool.setFill(Color.RED)
        waitForCommands()
        assertEquals(Color.RED, bitmap.getPixel(100, 100))

        draw(100 to 100, 150 to 100, 200 to 100)
        assertEquals(Color.RED, bitmap.getPixel(200, 100))
        assertEquals(0, bitmap.getPixel(80, 100))
        assertEquals(1, activity.layerModel.layerCount)

        undo()
        assertEquals(Color.RED, bitmap.getPixel(100, 100))
        assertEquals(0, bitmap.getPixel(200, 100))
        assertEquals(1, layerDrawing?.shapes?.size)
        undo()
        undo()
        assertTrue(VectorLayers.isEmpty(bitmap))
        assertTrue(vectorTool.drawing.shapes.isEmpty())
    }

    @Test
    fun testVectorShapeOverDrawingIsOnNewLayer() {
        open()
        draw(20 to 20, 60 to 20, 100 to 20)
        waitFor { !VectorLayers.isEmpty(bitmap) }
        tap(R.id.next_paint_tools_vector)
        tap(R.id.next_paint_vector_ellipse)
        draw(50 to 50, 100 to 100, 150 to 150)
        assertEquals(2, activity.layerModel.layerCount)
        assertEquals(1, layerDrawing?.shapes?.size)
        draw(100 to 100, 120 to 100, 140 to 100)
        assertEquals(2, activity.layerModel.layerCount)
        undo()
        undo()
        assertEquals(1, activity.layerModel.layerCount)
        assertNull(layerDrawing)
        assertFalse(VectorLayers.isEmpty(bitmap))
    }

    @Test
    fun testBrushOnVectorLayerEndsEditing() {
        openVectorTool()
        tap(R.id.next_paint_vector_star)
        draw(50 to 50, 100 to 100, 150 to 150)
        assertNotNull(layerDrawing)
        activity.defaultToolController.switchTool(ToolType.BRUSH)
        draw(20 to 180, 60 to 180, 100 to 180)
        waitFor { layerDrawing == null }
        activity.commandManager.undo()
        waitFor { layerDrawing != null }
    }

    @Test
    fun testPenPathAndNodes() {
        openVectorTool()
        tap(R.id.next_paint_vector_pen)
        draw(50 to 50)
        draw(250 to 50)
        draw(250 to 200)
        assertEquals(3, vectorTool.drawing.shapes.single().contours.single().nodes.size)
        draw(50 to 50)
        assertNull(vectorTool.penShape)
        assertTrue(vectorTool.isClosed)
        assertEquals(3, vectorTool.drawing.shapes.single().contours.single().nodes.size)

        tap(R.id.next_paint_vector_nodes)
        draw(250 to 200)
        assertNotNull(vectorTool.selectedNode)
        draw(250 to 200, 250 to 230, 250 to 260)
        assertEquals(260f, vectorTool.drawing.shapes.single().bounds.bottom, 1f)
        vectorTool.toggleCorner()
        waitForCommands()
        assertFalse(vectorTool.hasCorner)
        draw(150 to 50)
        assertEquals(4, vectorTool.drawing.shapes.single().contours.single().nodes.size)
        vectorTool.delete()
        waitForCommands()
        assertEquals(3, vectorTool.drawing.shapes.single().contours.single().nodes.size)
    }

    @Test
    fun testCanceledTouchChangesNothing() {
        openVectorTool()
        tap(R.id.next_paint_vector_heart)
        draw(50 to 50, 100 to 100, 150 to 150)
        val before = bitmap.copy(Bitmap.Config.ARGB_8888, false)
        val tool = vectorTool
        tool.handleDown(PointF(100f, 100f))
        tool.handleMove(PointF(200f, 200f), true)
        assertFalse(before.sameAs(bitmap))
        tool.resetInternalState(Tool.StateChange.MOVE_CANCELED)
        assertTrue(before.sameAs(bitmap))
    }

    @Test
    fun testEditActions() {
        openVectorTool()
        tap(R.id.next_paint_vector_triangle)
        draw(50 to 50, 100 to 100, 150 to 150)
        tap(R.id.next_paint_vector_duplicate)
        waitForCommands()
        assertEquals(2, vectorTool.drawing.shapes.size)
        draw(5 to 5, 200 to 200, 300 to 250)
        assertEquals(2, vectorTool.selection.size)
        tap(R.id.next_paint_vector_group)
        waitForCommands()
        assertTrue(vectorTool.isGroup)
        tap(R.id.next_paint_vector_delete)
        waitForCommands()
        assertTrue(vectorTool.drawing.shapes.isEmpty())
    }

    @Test
    fun testVectorToolSurvivesRecreation() {
        openVectorTool()
        tap(R.id.next_paint_vector_star)
        draw(50 to 50, 100 to 100, 150 to 150)
        val shapes = vectorTool.drawing.shapes
        controller.recreate()
        idle()
        assertEquals(shapes, vectorTool.drawing.shapes)
        assertEquals(VectorTool.Mode.SELECT, vectorTool.mode)
        assertEquals(1, vectorTool.selection.size)
        assertEquals(
            activity.getString(R.string.button_vector),
            activity.bottomNavigationViewHolder.bottomNavigationView.menu
                .findItem(R.id.action_current_tool).title
        )
        tap(R.id.next_paint_vector_duplicate)
        waitForCommands()
        assertEquals(2, vectorTool.drawing.shapes.size)
    }

    @Test
    fun testCommandsAreSavedAndLoaded() {
        openVectorTool()
        tap(R.id.next_paint_vector_star)
        draw(50 to 50, 100 to 100, 150 to 150)
        val shapes = vectorTool.drawing.shapes
        activity.defaultToolController.switchTool(ToolType.BRUSH)
        (activity.toolReference.tool as NextBrushTool).select(Brushes.find("hearts"))
        draw(200 to 50, 250 to 100, 300 to 50)
        waitFor { layerDrawing == null }
        val expected = bitmap.copy(Bitmap.Config.ARGB_8888, false)

        val serializer = commandSerializer
        val file = File.createTempFile("image", null)
        serializer.writeToInternalMemory(file.outputStream())
        val loaded = requireNotNull(serializer.readFromInternalMemory(file.inputStream()))
        file.delete()

        // Loading starts later on another thread, it replaces all layers
        val oldLayer = activity.layerModel.currentLayer
        activity.commandManager.loadCommandsCatrobatImage(loaded.commandManagerModel)
        waitFor { activity.layerModel.currentLayer.let { it != null && it !== oldLayer } }
        waitForCommands()
        assertTrue(expected.sameAs(bitmap))
        activity.commandManager.undo()
        waitFor { layerDrawing != null }
        assertEquals(shapes, layerDrawing?.shapes)
    }

    @Test
    fun testExportedSvgCanBeImported() {
        openVectorTool()
        tap(R.id.next_paint_vector_star)
        draw(50 to 50, 100 to 100, 150 to 150)
        val before = bitmap.copy(Bitmap.Config.ARGB_8888, false)
        val svg = SvgWriter.write(activity.layerModel)
        val image = SvgReader.read(svg.byteInputStream())
        assertTrue(image.isComplete)
        undo()
        assertNotEquals(0, image.shapes.size)
        vectorTool.insert(image)
        waitForCommands()
        val star = vectorTool.drawing.shapes.single()
        assertEquals(10, star.contours.single().nodes.size)
        assertEquals(before.getPixel(100, 100), bitmap.getPixel(100, 100))
    }

    private fun load(requestCode: Int, svg: String) {
        val file = File.createTempFile("image", ".svg")
        file.writeText(svg)
        val presenter = activity.presenter as MainActivityPresenter
        val field = MainActivityPresenter::class.java.getDeclaredField("interactor")
        field.isAccessible = true
        (field.get(presenter) as MainActivityContracts.Interactor).loadFile(
            presenter, requestCode, Uri.fromFile(file), activity, false, commandSerializer
        )
        waitFor { layerDrawing != null }
        waitForCommands()
        file.delete()
    }

    @Test
    fun testSvgFileIsOpenedAsShapes() {
        open()
        load(LOAD_IMAGE_DEFAULT, SVG)
        assertEquals(1024, activity.layerModel.width)
        assertEquals(512, activity.layerModel.height)
        assertEquals(2, layerDrawing?.shapes?.size)
        assertEquals(Color.RED, bitmap.getPixel(100, 100))
        tap(R.id.next_paint_tools_vector)
        assertEquals(2, vectorTool.drawing.shapes.size)
    }

    @Test
    fun testSvgFileIsImportedToVectorTool() {
        open()
        val width = activity.layerModel.width
        load(LOAD_IMAGE_IMPORT_PNG, SVG)
        assertEquals(width, activity.layerModel.width)
        assertEquals(2, vectorTool.selection.size)
        assertTrue(vectorTool.isGroup)
    }

    @Test
    fun testPickedSvgIsImportedOnlyOnce() {
        openVectorTool()
        val uri = Uri.parse("content://files/picture.svg")
        shadowOf(activity.contentResolver).registerInputStream(uri, SVG.byteInputStream())
        tap(R.id.next_paint_vector_import)
        val request = shadowOf(activity).nextStartedActivityForResult
        assertEquals(Intent.ACTION_OPEN_DOCUMENT, request.intent.action)
        shadowOf(activity)
            .receiveResult(request.intent, Activity.RESULT_OK, Intent().setData(uri))
        waitFor { layerDrawing?.shapes?.size == 2 }
        waitForCommands()
        shadowOf(activity.contentResolver).registerInputStream(uri, SVG.byteInputStream())
        controller.recreate()
        repeat(20) {
            Thread.sleep(10)
            idle()
        }
        waitForCommands()
        assertEquals(2, layerDrawing?.shapes?.size)
    }

    @Test
    fun testSvgIsExportedToFile() {
        openVectorTool()
        tap(R.id.next_paint_vector_heart)
        draw(50 to 50, 100 to 100, 150 to 150)
        val uri = Uri.parse("content://files/export.svg")
        val output = ByteArrayOutputStream()
        shadowOf(activity.contentResolver).registerOutputStream(uri, output)
        tap(R.id.next_paint_vector_export)
        val request = shadowOf(activity).nextStartedActivityForResult
        assertEquals("image/svg+xml", request.intent.type)
        shadowOf(activity)
            .receiveResult(request.intent, Activity.RESULT_OK, Intent().setData(uri))
        waitFor { output.size() > 0 }
        assertEquals(1, SvgReader.read(output.toByteArray().inputStream()).shapes.size)
    }

    @Test
    fun testColorItemColorsSelection() {
        openVectorTool()
        tap(R.id.next_paint_vector_rectangle)
        draw(50 to 50, 100 to 100, 150 to 150)
        tap(R.id.action_color_picker)
        val dialog = ShadowDialog.getLatestDialog()
        assertTrue(dialog.isShowing)
        assertNotNull(dialog.findViewById<View>(R.id.color_picker_view))
    }

    companion object {
        private const val SVG = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1024 512">
            <rect width="500" height="512" fill="red"/><circle cx="800" cy="200" r="90"/></svg>"""

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun data() = listOf(
            arrayOf("w400dp-h860dp-port"),
            arrayOf("w860dp-h400dp-land")
        )
    }
}
