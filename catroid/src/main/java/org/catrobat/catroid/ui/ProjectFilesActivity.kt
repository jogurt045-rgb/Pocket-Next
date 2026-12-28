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

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.text.format.Formatter
import android.util.Log
import android.view.LayoutInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.PopupMenu
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.catrobat.catroid.ProjectManager
import org.catrobat.catroid.R
import org.catrobat.catroid.databinding.ActivityProjectFilesBinding
import org.catrobat.catroid.io.StorageOperations
import org.catrobat.catroid.projectfiles.ProjectFile
import org.catrobat.catroid.projectfiles.ProjectFiles
import org.catrobat.catroid.ui.recyclerview.dialog.TextInputDialog
import org.catrobat.catroid.ui.recyclerview.dialog.textwatcher.InputWatcher
import org.catrobat.catroid.utils.ToastUtil
import org.catrobat.catroid.utils.setVisibleOrGone
import org.koin.android.ext.android.inject
import java.io.FileNotFoundException
import java.io.IOException
import org.catrobat.catroid.three.model.ModelFormats

/** Shows the files of the open project and lets the user add files and choose their IDs. */
class ProjectFilesActivity : BaseActivity() {
    private val projectManager: ProjectManager by inject()
    private lateinit var binding: ActivityProjectFilesBinding
    private lateinit var projectFiles: ProjectFiles
    private val adapter = FilesAdapter(::showMenu)

    /** The ID of the file that the picked file replaces, if a file is replaced. */
    private var replacedId: String? = null
    private val picker = registerForActivityResult(OpenDocument()) { uri ->
        val id = replacedId
        replacedId = null
        when {
            uri == null || isFinishing -> Unit
            else -> store(uri, id ?: return@registerForActivityResult, nameOf(uri))
        }
    }

    /** A 3D model can have many files, so several can be added at once. */
    private val newFilesPicker = registerForActivityResult(OpenMultipleDocuments()) { uris ->
        when {
            uris.isEmpty() || isFinishing -> Unit
            uris.size == 1 -> askForNewId(uris.first())
            else -> storeAll(uris)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val directory = projectManager.currentProject?.directory
        if (isFinishing || directory == null) {
            finish()
            return
        }
        projectFiles = ProjectFiles(directory)
        binding = ActivityProjectFilesBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(findViewById(R.id.toolbar))
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.setTitle(R.string.project_files)
        binding.recyclerView.adapter = adapter
        binding.addFile.setOnClickListener { newFilesPicker.launch(arrayOf(ANY_TYPE)) }
        showFiles()
    }

    private fun showFiles() {
        val files = projectFiles.list()
        adapter.show(files)
        binding.projectFilesHint.setVisibleOrGone(files.isEmpty())
    }

    private fun pick(idToReplace: String) {
        replacedId = idToReplace
        picker.launch(arrayOf(ANY_TYPE))
    }

    private fun nameOf(uri: Uri): String = StorageOperations.resolveFileName(contentResolver, uri).orEmpty()

    private fun askForNewId(uri: Uri) {
        val name = nameOf(uri)
        askForId(R.string.project_files_add, projectFiles.suggestId(name), null) { id -> store(uri, id, name) }
    }

    private fun askForId(title: Int, suggestion: String, currentId: String?, onId: (String) -> Unit) {
        val otherIds = projectFiles.list().map { it.id }.filter { it != currentId }
        val watcher = object : InputWatcher.TextWatcher() {
            override fun isNameUnique(name: String) = otherIds.none { it.equals(name, ignoreCase = true) }
        }
        TextInputDialog.Builder(this)
            .setHint(getString(R.string.project_files_id))
            .setText(suggestion)
            .setTextWatcher(watcher)
            .setPositiveButton(getString(R.string.ok), TextInputDialog.OnClickListener { _, text -> onId(text.trim()) })
            .setTitle(title)
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun store(uri: Uri, id: String, name: String) = inBackground { tryToStore(uri, id, name) }

    /** Models come first, so that their IDs are like their names. */
    private fun storeAll(uris: List<Uri>) {
        val files = uris.map { it to nameOf(it) }.sortedByDescending { (_, name) -> ModelFormats.isModelName(name) }
        inBackground { files.map { (uri, name) -> tryToStore(uri, projectFiles.suggestId(name), name) }.all { it } }
    }

    private fun inBackground(store: () -> Boolean) {
        setBusy(true)
        lifecycleScope.launch {
            val isStored = withContext(Dispatchers.IO) { store() }
            setBusy(false)
            onChanged()
            if (!isStored) {
                ToastUtil.showError(this@ProjectFilesActivity, R.string.project_files_error)
            }
        }
    }

    private fun tryToStore(uri: Uri, id: String, name: String): Boolean = try {
        val content = contentResolver.openInputStream(uri) ?: throw FileNotFoundException(name)
        projectFiles.put(id, name, content)
        true
    } catch (exception: IOException) {
        Log.e(TAG, "Cannot store the file", exception)
        false
    } catch (exception: SecurityException) {
        Log.e(TAG, "The app may not read the file", exception)
        false
    }

    private fun setBusy(busy: Boolean) {
        binding.progress.visibility = if (busy) View.VISIBLE else View.INVISIBLE
        binding.addFile.isEnabled = !busy
        adapter.isEnabled = !busy
    }

    private fun onChanged() {
        projectManager.currentProject?.let { projectManager.changedProject(it.name) }
        showFiles()
    }

    private fun showMenu(anchor: View, file: ProjectFile) {
        PopupMenu(this, anchor).apply {
            inflate(R.menu.menu_project_file)
            setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    R.id.project_file_change_id -> changeId(file)
                    R.id.project_file_copy_id -> copyId(file)
                    R.id.project_file_replace -> pick(file.id)
                    R.id.project_file_delete -> askToDelete(file)
                }
                true
            }
        }.show()
    }

    private fun changeId(file: ProjectFile) =
        askForId(R.string.project_files_change_id, file.id, file.id) { id ->
            changeFiles { projectFiles.changeId(file.id, id) }
        }

    private fun copyId(file: ProjectFile) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.project_files_id), file.id))
    }

    private fun askToDelete(file: ProjectFile) {
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.project_files_delete, file.id))
            .setMessage(R.string.project_files_delete_message)
            .setPositiveButton(R.string.delete) { _, _ -> changeFiles { projectFiles.remove(file.id) } }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun changeFiles(change: () -> Unit) = try {
        change()
        onChanged()
    } catch (exception: IOException) {
        Log.e(TAG, "Cannot change the project files", exception)
        ToastUtil.showError(this, R.string.project_files_error)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            finish()
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    private class FileHolder(view: View) : RecyclerView.ViewHolder(view) {
        val icon: ImageView = view.findViewById(R.id.image_view)
        val id: TextView = view.findViewById(R.id.title_view)
        val details: TextView = view.findViewById(R.id.subtitle_view)
    }

    private class FilesAdapter(private val onClick: (View, ProjectFile) -> Unit) : RecyclerView.Adapter<FileHolder>() {
        private var files = emptyList<ProjectFile>()
        var isEnabled = true

        fun show(newFiles: List<ProjectFile>) {
            files = newFiles
            notifyDataSetChanged()
        }

        override fun getItemCount() = files.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = FileHolder(
            LayoutInflater.from(parent.context).inflate(R.layout.view_holder_project_file, parent, false)
        )

        override fun onBindViewHolder(holder: FileHolder, position: Int) {
            val file = files[position]
            holder.icon.setImageResource(
                when {
                    file.isVideo -> R.drawable.ic_video_pos
                    file.isModel -> R.drawable.ic_three_pos
                    else -> R.drawable.ic_file
                }
            )
            holder.id.text = file.id
            val size = Formatter.formatShortFileSize(holder.itemView.context, file.file.length())
            holder.details.text = "${file.name} · $size"
            holder.itemView.setOnClickListener { if (isEnabled) onClick(it, file) }
        }
    }

    private companion object {
        const val ANY_TYPE = "*/*"
        val TAG: String = ProjectFilesActivity::class.java.simpleName
    }
}
