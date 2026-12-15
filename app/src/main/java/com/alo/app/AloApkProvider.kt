package com.alo.app

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import java.io.File

/** Read-only, grantable content URI for the APK downloaded by ALO. */
class AloApkProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    private fun apkFile(uri: Uri): File {
        val base = context?.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: (context?.filesDir ?: throw IllegalStateException("App storage unavailable"))
        return when (uri.lastPathSegment) {
            "apk" -> File(base, "ALO-latest.apk")
            "project-apk" -> File(base, "PROJECT-latest.apk")
            else -> throw SecurityException("Unknown APK resource")
        }
    }

    override fun getType(uri: Uri): String = "application/vnd.android.package-archive"

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
        val file = apkFile(uri)
        val columns = projection ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        val cursor = MatrixCursor(columns)
        val row = Array<Any?>(columns.size) { index ->
            when (columns[index]) {
                OpenableColumns.DISPLAY_NAME -> file.name
                OpenableColumns.SIZE -> file.length()
                else -> null
            }
        }
        cursor.addRow(row)
        return cursor
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (mode != "r" || uri.lastPathSegment !in setOf("apk", "project-apk")) throw SecurityException("Read-only APK URI")
        val file = apkFile(uri)
        if (!file.exists()) throw java.io.FileNotFoundException(file.absolutePath)
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
}
