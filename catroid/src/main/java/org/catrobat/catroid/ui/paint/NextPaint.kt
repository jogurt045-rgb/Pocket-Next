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

package org.catrobat.catroid.ui.paint

import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.lifecycle.lifecycleScope
import androidx.test.espresso.idling.CountingIdlingResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.catrobat.catroid.R
import org.catrobat.catroid.ui.paint.brush.BrushCommand
import org.catrobat.catroid.ui.paint.brush.BrushSettings
import org.catrobat.catroid.ui.paint.brush.BrushSheet
import org.catrobat.catroid.ui.paint.brush.NextBrushTool
import org.catrobat.catroid.ui.paint.vector.SvgImage
import org.catrobat.catroid.ui.paint.vector.SvgReader
import org.catrobat.catroid.ui.paint.vector.SvgWriter
import org.catrobat.catroid.ui.paint.vector.VectorCommand
import org.catrobat.catroid.ui.paint.vector.VectorDrawing
import org.catrobat.catroid.ui.paint.vector.VectorTool
import org.catrobat.paintroid.FileIO
import org.catrobat.paintroid.MainActivity
import org.catrobat.paintroid.colorpicker.ColorPickerDialog
import org.catrobat.paintroid.colorpicker.OnColorPickedListener
import org.catrobat.paintroid.command.CommandManager
import org.catrobat.paintroid.command.implementation.CompositeCommand
import org.catrobat.paintroid.command.implementation.SetDimensionCommand
import org.catrobat.paintroid.command.serialization.CommandSerializer
import org.catrobat.paintroid.common.LOAD_IMAGE_DEFAULT
import org.catrobat.paintroid.common.LOAD_IMAGE_IMPORT_PNG
import org.catrobat.paintroid.contract.MainActivityContracts
import org.catrobat.paintroid.controller.DefaultToolController
import org.catrobat.paintroid.iotasks.BitmapReturnValue
import org.catrobat.paintroid.iotasks.LoadImage
import org.catrobat.paintroid.model.CommandManagerModel
import org.catrobat.paintroid.presenter.MainActivityPresenter
import org.catrobat.paintroid.tools.ContextCallback
import org.catrobat.paintroid.tools.Tool
import org.catrobat.paintroid.tools.ToolFactory
import org.catrobat.paintroid.tools.ToolPaint
import org.catrobat.paintroid.tools.ToolType
import org.catrobat.paintroid.tools.Workspace
import org.catrobat.paintroid.tools.implementation.BaseToolWithShape
import org.catrobat.paintroid.tools.implementation.ClippingTool
import org.catrobat.paintroid.tools.implementation.ImportTool
import org.catrobat.paintroid.tools.options.ToolOptionsViewController
import org.catrobat.paintroid.ui.tools.DefaultBrushToolOptionsView
import java.io.IOException

/**
 * Adds the brushes and the vector tool to the paint editor. The editor is a prebuilt library that
 * can not be extended, so this replaces the parts of it that create tools and load files. The
 * version of the library is fixed, NextPaintTest fails if a new version does not have the parts.
 */
class NextPaint private constructor(private val activity: MainActivity) {

    private val presenter = activity.presenter as MainActivityPresenter
    private val openFile =
        FileRequest(OPEN, ActivityResultContracts.OpenDocument()) { importSvg(it) }
    private val createFile =
        FileRequest(CREATE, ActivityResultContracts.CreateDocument(SVG)) { writeSvg(it) }

    init {
        val toolFactory = DefaultToolController::class.java.getDeclaredField("toolFactory")
        toolFactory.isAccessible = true
        toolFactory.set(
            activity.defaultToolController,
            NextToolFactory(toolFactory.get(activity.defaultToolController) as ToolFactory)
        )

        val interactor = MainActivityPresenter::class.java.getDeclaredField("interactor")
        interactor.isAccessible = true
        interactor.set(
            presenter, SvgInteractor(interactor.get(presenter) as MainActivityContracts.Interactor)
        )

        val serializer = MainActivity::class.java.getDeclaredField("commandSerializer")
        serializer.isAccessible = true
        (serializer.get(activity) as CommandSerializer).kryo.apply {
            // The place in this order is the number of the command in saved images
            register(BrushCommand::class.java, BrushCommand.KryoSerializer)
            register(VectorCommand::class.java, VectorCommand.KryoSerializer)
        }

        tile(R.id.next_paint_tools_brushes) { showBrushes() }
        tile(R.id.next_paint_tools_vector) { showVectorTool() }
        tile(R.id.next_paint_tools_import_svg) { pickSvg() }
        tile(R.id.next_paint_tools_export_svg) { exportSvg() }
    }

    private inner class FileRequest<T>(
        private val key: String,
        private val contract: ActivityResultContract<T, Uri?>,
        private val onFile: (Uri) -> Unit
    ) {
        private var launcher = register()

        private fun register(): ActivityResultLauncher<T> =
            activity.activityResultRegistry.register(key, contract) { uri ->
                // The library reports each result twice. The second one would be kept, and
                // delivered when the screen is rotated.
                activity.window.decorView.post {
                    launcher.unregister()
                    launcher = register()
                }
                uri?.let(onFile)
            }

        fun launch(input: T) = launcher.launch(input)
    }

    private fun tile(id: Int, onClick: () -> Unit) =
        activity.findViewById<View>(id).setOnClickListener {
            presenter.hideBottomBarViewHolder()
            onClick()
        }

    /** Handles the buttons at the bottom that would do something else for the vector tool. */
    fun onNavigationItemSelected(item: MenuItem): Boolean {
        val tool = vectorTool ?: return false
        when (item.itemId) {
            R.id.action_current_tool -> {
                presenter.hideBottomBarViewHolder()
                activity.defaultToolController.toggleToolOptionsView()
            }
            R.id.action_color_picker -> {
                val style = tool.style
                val forFill = style.hasFill && !style.hasStroke
                val color = if (forFill) style.fill else style.stroke
                pickColor(color or (0xFF shl 24)) {
                    if (forFill) tool.setFill(it) else tool.setStroke(it)
                    activity.bottomNavigationViewHolder.setColorButtonColor(it)
                }
            }
            else -> return false
        }
        return true
    }

    private val vectorTool
        get() = activity.toolReference.tool as? VectorTool

    private fun showBrushes() {
        val settings = BrushSettings(activity)
        BrushSheet(activity, settings.brush) { brush ->
            val tool = activity.toolReference.tool as? NextBrushTool
            if (tool == null) {
                settings.brush = brush
                presenter.toolClicked(ToolType.BRUSH)
            } else {
                tool.select(brush)
            }
        }.show()
    }

    private fun showVectorTool() {
        val controller = activity.defaultToolController
        if (vectorTool != null) {
            controller.toggleToolOptionsView()
            return
        }
        applyCurrentTool()
        activity.toolPaint.paint.maskFilter = null
        controller.switchTool(ToolType.LAYER)
    }

    /** Some tools draw only when their work is confirmed, changing the tool does this too. */
    private fun applyCurrentTool() {
        val tool = activity.toolReference.tool
        if (tool is ClippingTool) {
            tool.onClickOnButton()
        } else if (tool is BaseToolWithShape && tool !is ImportTool &&
            tool.toolType in activity.defaultToolController.toolList
        ) {
            tool.onClickOnButton()
        }
    }

    /** Shows the vector tool at the bottom, instead of the layers that have its type. */
    private fun showVectorToolName() {
        val menu = activity.bottomNavigationViewHolder.bottomNavigationView.menu
        menu.findItem(R.id.action_current_tool).apply {
            setIcon(R.drawable.ic_pocketpaint_tool_vector)
            setTitle(R.string.button_vector)
        }
        // In landscape the library has replaced the views that show the menu
        val item = activity.findViewById<View>(R.id.action_current_tool)
        item.findViewById<TextView>(R.id.title)?.let { title ->
            title.setText(R.string.button_vector)
            item.findViewById<ImageView>(R.id.icon)
                .setImageResource(R.drawable.ic_pocketpaint_tool_vector)
        }
    }

    fun pickColor(color: Int, onColorPicked: (Int) -> Unit) {
        val manager = activity.supportFragmentManager
        if (manager.isStateSaved || manager.findFragmentByTag(COLOR_DIALOG) != null) {
            return
        }
        val model = activity.model
        val dialog = ColorPickerDialog.newInstance(
            color, model.isOpenedFromCatroid, model.isOpenedFromFormulaEditorInCatroid,
            model.colorHistory
        )
        dialog.addOnColorPickedListener(object : OnColorPickedListener {
            override fun colorChanged(color: Int) {
                model.colorHistory.addColor(color)
                onColorPicked(color)
            }
        })
        presenter.bitmap?.let { bitmap: Bitmap -> dialog.setBitmap(bitmap) }
        dialog.show(manager, COLOR_DIALOG)
    }

    fun pickSvg() = openFile.launch(arrayOf(SVG))

    fun exportSvg() = createFile.launch("${FileIO.filename}.svg")

    private fun importSvg(uri: Uri) = readSvg(uri) { image ->
        if (vectorTool == null) {
            showVectorTool()
        }
        insert(image)
    }

    private fun insert(image: SvgImage) {
        val tool = vectorTool ?: return
        if (tool.isBusy) {
            activity.window.decorView.postDelayed({ insert(image) }, RETRY_DELAY)
        } else {
            tool.insert(image)
        }
    }

    private fun readSvg(uri: Uri, onRead: (SvgImage) -> Unit) {
        activity.lifecycleScope.launch {
            val image = withContext(Dispatchers.IO) {
                try {
                    activity.contentResolver.openInputStream(uri)?.let { SvgReader.read(it) }
                } catch (exception: IOException) {
                    Log.e(TAG, "Can not read SVG", exception)
                    null
                } catch (exception: SecurityException) {
                    Log.e(TAG, "Can not open SVG", exception)
                    null
                }
            }
            when {
                image == null || image.shapes.isEmpty() -> message(R.string.svg_error)
                else -> {
                    if (!image.isComplete) message(R.string.svg_incomplete)
                    onRead(image)
                }
            }
        }
    }

    private fun writeSvg(uri: Uri) {
        activity.lifecycleScope.launch {
            val written = withContext(Dispatchers.IO) {
                try {
                    val model = activity.layerModel
                    val svg = synchronized(model) { SvgWriter.write(model) }
                    activity.contentResolver.openOutputStream(uri, "wt")?.use {
                        it.write(svg.toByteArray())
                        true
                    } ?: false
                } catch (exception: IOException) {
                    Log.e(TAG, "Can not write SVG", exception)
                    false
                }
            }
            message(if (written) R.string.svg_exported else R.string.svg_export_error)
        }
    }

    private fun message(@StringRes text: Int) =
        Toast.makeText(activity, text, Toast.LENGTH_LONG).show()

    private fun isSvg(uri: Uri): Boolean {
        val resolver = activity.contentResolver
        if (resolver.getType(uri) == SVG || uri.path?.endsWith(".svg", ignoreCase = true) == true) {
            return true
        }
        if (uri.scheme != "content") {
            return false
        }
        return resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            it.moveToFirst() && it.getString(0)?.endsWith(".svg", ignoreCase = true) == true
        } ?: false
    }

    /** Opens SVG files as shapes, everything else like before. */
    private inner class SvgInteractor(private val interactor: MainActivityContracts.Interactor) :
        MainActivityContracts.Interactor by interactor {

        override fun loadFile(
            callback: LoadImage.LoadImageCallback,
            requestCode: Int,
            uri: Uri?,
            context: Context,
            scaling: Boolean,
            commandSerializer: CommandSerializer
        ) {
            if (uri == null || requestCode !in SVG_REQUESTS || !isSvg(uri)) {
                interactor.loadFile(callback, requestCode, uri, context, scaling, commandSerializer)
            } else if (requestCode == LOAD_IMAGE_IMPORT_PNG) {
                importSvg(uri)
            } else {
                readSvg(uri) {
                    callback.onLoadImagePostExecute(requestCode, null, asImage(it))
                    // An image with commands is a project of the editor, but this is a new image
                    FileIO.fileType = FileIO.FileType.PNG
                    FileIO.compressFormat = Bitmap.CompressFormat.PNG
                    if (!activity.model.isOpenedFromCatroid) {
                        activity.model.savedPictureUri = null
                    }
                }
            }
        }

        private fun asImage(image: SvgImage): BitmapReturnValue {
            val longSide = maxOf(image.width, image.height)
            val scale = longSide.coerceIn(MIN_IMAGE_SIDE, MAX_IMAGE_SIDE) / longSide
            val width = (image.width * scale).toInt().coerceAtLeast(1)
            val height = (image.height * scale).toInt().coerceAtLeast(1)
            val shapes = image.fitInto(width.toFloat(), height.toFloat(), 1, 1)
            val start = CompositeCommand()
            start.addCommand(SetDimensionCommand(width, height))
            start.addCommand(VectorCommand(VectorDrawing(shapes), true))
            return BitmapReturnValue(CommandManagerModel(start, ArrayList()), activity.model.colorHistory)
        }
    }

    private inner class NextToolFactory(private val factory: ToolFactory) : ToolFactory {
        override fun createTool(
            toolType: ToolType,
            toolOptionsViewController: ToolOptionsViewController,
            commandManager: CommandManager,
            workspace: Workspace,
            idlingResource: CountingIdlingResource,
            toolPaint: ToolPaint,
            contextCallback: ContextCallback,
            onColorPickedListener: OnColorPickedListener
        ): Tool = when (toolType) {
            ToolType.BRUSH -> NextBrushTool(
                DefaultBrushToolOptionsView(toolOptionsViewController.toolSpecificOptionsLayout),
                contextCallback, toolOptionsViewController, toolPaint, workspace, idlingResource,
                commandManager
            )
            ToolType.LAYER -> VectorTool(
                contextCallback, toolOptionsViewController, toolPaint, workspace, idlingResource,
                commandManager
            ).also {
                showVectorToolName()
                // After a rotation of the screen the library writes the name of the type there
                activity.window.decorView.post { if (vectorTool != null) showVectorToolName() }
            }
            else -> factory.createTool(
                toolType, toolOptionsViewController, commandManager, workspace, idlingResource,
                toolPaint, contextCallback, onColorPickedListener
            )
        }
    }

    companion object {
        private val TAG = NextPaint::class.java.simpleName
        private const val SVG = "image/svg+xml"
        private const val OPEN = "next_paint_open_svg"
        private const val CREATE = "next_paint_create_svg"
        private const val COLOR_DIALOG = "ColorPickerDialogTag"
        private const val RETRY_DELAY = 50L
        private const val MIN_IMAGE_SIDE = 512f
        private const val MAX_IMAGE_SIDE = 2048f
        private val SVG_REQUESTS = listOf(LOAD_IMAGE_DEFAULT, LOAD_IMAGE_IMPORT_PNG)

        /** Called when the parts of the editor are created, but before it has a tool. */
        fun install(context: Context): NextPaint? {
            val activity = editor(context) ?: return null
            return NextPaint(activity).also {
                activity.findViewById<ViewGroup>(android.R.id.content).setTag(R.id.next_paint, it)
            }
        }

        fun of(context: Context): NextPaint? = editor(context)
            ?.findViewById<ViewGroup>(android.R.id.content)?.getTag(R.id.next_paint) as? NextPaint

        private tailrec fun editor(context: Context): MainActivity? = when (context) {
            is MainActivity -> context
            is ContextWrapper -> editor(context.baseContext)
            else -> null
        }
    }
}
