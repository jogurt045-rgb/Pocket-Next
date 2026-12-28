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

@file:JvmName("ProjectArchiveNames")

package org.catrobat.catroid.io

import org.catrobat.catroid.common.Constants

private val PROJECT_EXTENSIONS = listOf(Constants.NEXTTROBAT_EXTENSION, Constants.CATROBAT_EXTENSION)

/** Returns the name of the file into which the project [projectName] is exported. */
fun exportFileName(projectName: String?): String = projectName + Constants.NEXTTROBAT_EXTENSION

/** Whether [fileName] ends like an exported project of this app or of Pocket Code. */
fun endsWithProjectExtension(fileName: String): Boolean = PROJECT_EXTENSIONS.any { fileName.endsWith(it) }

/**
 * Returns the name of the zip archive for the project file [fileName], or `null` if it is no project
 * file. A file manager may have added something after the extension, like a number.
 */
fun projectZipName(fileName: String): String? =
    PROJECT_EXTENSIONS.firstOrNull { fileName.contains(it) }
        ?.let { fileName.replace(it, Constants.ZIP_EXTENSION) }
