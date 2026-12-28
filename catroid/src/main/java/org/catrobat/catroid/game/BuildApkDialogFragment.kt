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
package org.catrobat.catroid.game

import android.app.Dialog
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.DialogInterface
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.widget.Button
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.content.FileProvider
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.ViewModelProvider
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import org.catrobat.catroid.ProjectManager
import org.catrobat.catroid.R
import org.catrobat.catroid.databinding.DialogBuildApkBinding
import org.catrobat.catroid.game.BuildApkViewModel.State
import org.catrobat.catroid.utils.ToastUtil
import org.koin.android.ext.android.inject
import java.io.File

/** Asks for name and icon of the app, builds the APK and offers to install, share or save it. */
class BuildApkDialogFragment : DialogFragment() {
    private val projectManager: ProjectManager by inject()
    private val viewModel by lazy { ViewModelProvider(this)[BuildApkViewModel::class.java] }
    private lateinit var binding: DialogBuildApkBinding

    private val pickIcon = registerForActivityResult(ActivityResultContracts.GetContent()) { picture ->
        picture?.let { viewModel.loadIcon(it) }
    }

    private val chooseTarget = registerForActivityResult(ActivityResultContracts.CreateDocument(APK_TYPE)) { target ->
        val apk = (viewModel.state.value as? State.Ready)?.apk
        if (target != null && apk != null) {
            val context = requireContext().applicationContext
            viewModel.save(apk, target) { saved ->
                if (saved) {
                    ToastUtil.showSuccess(context, apk.name)
                } else {
                    ToastUtil.showError(context, R.string.save_project_to_external_storage_io_exception_message)
                }
            }
        }
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        binding = DialogBuildApkBinding.inflate(layoutInflater)
        projectManager.currentProject?.let { project ->
            if (savedInstanceState == null) {
                binding.buildApkName.setText(project.name)
            }
            viewModel.loadIcon(project.directory)
        }
        binding.buildApkIcon.clipToOutline = true
        binding.buildApkIcon.setOnClickListener { pickIcon.launch("image/*") }
        return MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.build_apk)
            .setView(binding.root)
            .setPositiveButton(R.string.build_apk, null)
            .setNegativeButton(R.string.cancel, null)
            .setNeutralButton(R.string.save, null)
            .create()
    }

    override fun onStart() {
        super.onStart()
        dialog?.setCanceledOnTouchOutside(false)
        binding.buildApkName.doAfterTextChanged { updateButtons() }
        viewModel.icon.observe(this) { icon ->
            if (icon != null) {
                binding.buildApkIcon.setImageBitmap(BuildApkViewModel.visiblePart(icon))
            }
        }
        viewModel.state.observe(this) { show(it) }
    }

    private fun button(which: Int): Button = (dialog as AlertDialog).getButton(which)

    private fun show(state: State) {
        val isForm = state == State.Form || state == State.Failed
        binding.buildApkForm.isInvisible = !isForm
        binding.buildApkProgress.isVisible = state == State.Building
        binding.buildApkMessage.isVisible = state != State.Form
        isCancelable = state != State.Building
        when (state) {
            State.Form -> Unit
            State.Building -> binding.buildApkMessage.setText(R.string.build_apk_running)
            State.Failed -> binding.buildApkMessage.setText(R.string.build_apk_failed)
            is State.Ready -> {
                binding.buildApkMessage.setText(R.string.build_apk_ready)
                button(DialogInterface.BUTTON_POSITIVE).setText(R.string.build_apk_install)
                button(DialogInterface.BUTTON_POSITIVE).setOnClickListener { install(state.apk) }
                button(DialogInterface.BUTTON_NEGATIVE).setText(R.string.brick_share)
                button(DialogInterface.BUTTON_NEGATIVE).setOnClickListener { share(state.apk) }
                button(DialogInterface.BUTTON_NEUTRAL).setOnClickListener { chooseTarget.launch(state.apk.name) }
            }
        }
        if (isForm) {
            button(DialogInterface.BUTTON_POSITIVE).setOnClickListener { build() }
        }
        updateButtons()
    }

    private fun updateButtons() {
        val state = viewModel.state.value
        val isBuilding = state == State.Building
        button(DialogInterface.BUTTON_POSITIVE).isEnabled =
            !isBuilding && (state is State.Ready || !binding.buildApkName.text.isNullOrBlank())
        button(DialogInterface.BUTTON_NEGATIVE).isEnabled = !isBuilding
        button(DialogInterface.BUTTON_NEUTRAL).isVisible = state is State.Ready
    }

    private fun build() {
        val project = projectManager.currentProject ?: return
        viewModel.build(project, binding.buildApkName.text.toString().trim())
    }

    private fun uriOf(apk: File): Uri =
        FileProvider.getUriForFile(requireContext(), requireContext().packageName + ".fileProvider", apk)

    private fun install(apk: File) = open(
        Intent(Intent.ACTION_VIEW).setDataAndType(uriOf(apk), APK_TYPE)
    )

    private fun share(apk: File) {
        val uri = uriOf(apk)
        val intent = Intent(Intent.ACTION_SEND).setType(APK_TYPE).putExtra(Intent.EXTRA_STREAM, uri)
        intent.clipData = ClipData.newRawUri(apk.name, uri)
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        open(Intent.createChooser(intent, apk.name))
    }

    private fun open(intent: Intent) {
        try {
            startActivity(intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        } catch (exception: ActivityNotFoundException) {
            Log.e(TAG, "No app for the APK", exception)
        }
    }

    companion object {
        val TAG: String = BuildApkDialogFragment::class.java.simpleName
        private const val APK_TYPE = "application/vnd.android.package-archive"
    }
}
