package com.example.generator

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.model.WebProject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object ProjectZipExporter {

    suspend fun writeZipToUri(
        context: Context,
        uri: Uri,
        project: WebProject,
    ): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val files = ProjectCodeGenerator.generateProjectFiles(project)
            val outputStream = context.contentResolver.openOutputStream(uri)
                ?: return@withContext Result.failure(IllegalStateException("Unable to open destination file."))
            outputStream.use { stream ->
                writeZipStream(stream, files)
            }
            Result.success(files.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createShareableZipUri(
        context: Context,
        project: WebProject,
    ): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            val files = ProjectCodeGenerator.generateProjectFiles(project)
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val fileName = "${ProjectCodeGenerator.appSlug(project)}-android-project.zip"
            val zipFile = File(exportDir, fileName)
            FileOutputStream(zipFile).use { stream ->
                writeZipStream(stream, files)
            }
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                zipFile,
            )
            Result.success(contentUri)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun writeZipStream(outputStream: OutputStream, files: List<GeneratedSourceFile>) {
        ZipOutputStream(outputStream).use { zip ->
            for (file in files) {
                val entry = ZipEntry(file.relativePath)
                zip.putNextEntry(entry)
                zip.write(file.content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
    }
}
