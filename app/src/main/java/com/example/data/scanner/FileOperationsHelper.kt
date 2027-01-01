package com.example.data.scanner

import android.app.PendingIntent
import android.app.RecoverableSecurityException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.Settings
import com.example.data.model.MediaItemModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface FileOpResult {
    data class Success(val message: String) : FileOpResult
    data class NeedsIntentApproval(val pendingIntent: PendingIntent) : FileOpResult
    data class Error(val message: String) : FileOpResult
}

object FileOperationsHelper {

    fun openAppSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun shareMedia(context: Context, items: List<MediaItemModel>): Boolean {
        if (items.isEmpty()) return false
        return try {
            val safeItems = items.filter { it.uri != Uri.EMPTY }
            if (safeItems.isEmpty()) return false
            val intent = if (safeItems.size == 1) {
                val item = safeItems.first()
                val mime = item.mimeType.ifBlank {
                    context.contentResolver.getType(item.uri) ?: if (item.type.name == "VIDEO") "video/*" else "audio/*"
                }
                Intent(Intent.ACTION_SEND).apply {
                    type = mime
                    putExtra(Intent.EXTRA_STREAM, item.uri)
                    putExtra(Intent.EXTRA_TITLE, item.title)
                    clipData = android.content.ClipData.newRawUri(item.title, item.uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            } else {
                val uris = ArrayList(safeItems.map { it.uri })
                val allVideo = safeItems.all { it.mimeType.startsWith("video/") || it.type.name == "VIDEO" }
                val allAudio = safeItems.all { it.mimeType.startsWith("audio/") || it.type.name == "AUDIO" }
                Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = when {
                        allVideo -> "video/*"
                        allAudio -> "audio/*"
                        else -> "*/*"
                    }
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                    val first = uris.first()
                    val clip = android.content.ClipData.newRawUri(safeItems.first().title, first)
                    for (i in 1 until uris.size) {
                        clip.addItem(android.content.ClipData.Item(uris[i]))
                    }
                    clipData = clip
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            val title = if (safeItems.size == 1) "Share ${safeItems.first().title}" else "Share ${safeItems.size} items"
            val chooser = Intent.createChooser(intent, title).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun deleteItems(context: Context, items: List<MediaItemModel>): FileOpResult {
        if (items.isEmpty()) return FileOpResult.Error("No items selected")
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val pending = MediaStore.createDeleteRequest(
                    context.contentResolver,
                    items.map { it.uri },
                )
                FileOpResult.NeedsIntentApproval(pending)
            } else {
                var deleted = 0
                items.forEach { item ->
                    deleted += context.contentResolver.delete(item.uri, null, null)
                }
                if (deleted > 0) {
                    FileOpResult.Success("Deleted $deleted item(s)")
                } else {
                    FileOpResult.Error("Android blocked deletion for selected file(s)")
                }
            }
        } catch (e: SecurityException) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && e is RecoverableSecurityException) {
                FileOpResult.NeedsIntentApproval(e.userAction.actionIntent)
            } else {
                FileOpResult.Error("Permission denied to delete file(s)")
            }
        } catch (e: Exception) {
            FileOpResult.Error(e.message ?: "Could not delete selected file(s)")
        }
    }

    fun requestRenamePermissionOrRename(
        context: Context,
        item: MediaItemModel,
        newBaseName: String,
    ): FileOpResult {
        val clean = newBaseName.trim().replace(Regex("[\\\\/:*?\"<>|]"), "")
        if (clean.isEmpty()) return FileOpResult.Error("Enter a valid file name")
        val ext = item.displayName.substringAfterLast('.', "")
        val newDisplayName = if (ext.isNotEmpty() && !clean.endsWith(".$ext", ignoreCase = true)) {
            "$clean.$ext"
        } else {
            clean
        }
        return try {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, newDisplayName)
            }
            val updated = context.contentResolver.update(item.uri, values, null, null)
            if (updated > 0) {
                FileOpResult.Success("Renamed to $newDisplayName")
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val pending = MediaStore.createWriteRequest(context.contentResolver, listOf(item.uri))
                    FileOpResult.NeedsIntentApproval(pending)
                } else {
                    FileOpResult.Error("File system did not apply rename")
                }
            }
        } catch (e: SecurityException) {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                    val pending = MediaStore.createWriteRequest(context.contentResolver, listOf(item.uri))
                    FileOpResult.NeedsIntentApproval(pending)
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && e is RecoverableSecurityException -> {
                    FileOpResult.NeedsIntentApproval(e.userAction.actionIntent)
                }
                else -> FileOpResult.Error("Permission required to rename file")
            }
        } catch (e: Exception) {
            FileOpResult.Error(e.message ?: "Rename failed")
        }
    }

    suspend fun copyItemsToTree(
        context: Context,
        items: List<MediaItemModel>,
        targetTreeUri: Uri,
    ): FileOpResult = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext FileOpResult.Error("No files selected")
        try {
            val resolver = context.contentResolver
            val treeDocId = DocumentsContract.getTreeDocumentId(targetTreeUri)
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(targetTreeUri, treeDocId)
            var copied = 0
            for (item in items) {
                val createdUri = DocumentsContract.createDocument(
                    resolver,
                    parentDocUri,
                    item.mimeType.ifBlank { "application/octet-stream" },
                    item.displayName,
                ) ?: continue
                resolver.openInputStream(item.uri)?.use { input ->
                    resolver.openOutputStream(createdUri)?.use { output ->
                        input.copyTo(output, bufferSize = 64 * 1024)
                        copied++
                    }
                }
            }
            if (copied > 0) {
                FileOpResult.Success("Copied $copied file(s) to selected folder")
            } else {
                FileOpResult.Error("Could not write files to the selected folder")
            }
        } catch (e: Exception) {
            FileOpResult.Error(e.message ?: "Copy failed")
        }
    }

    suspend fun createSubfolderInTree(
        context: Context,
        targetTreeUri: Uri,
        folderName: String,
    ): FileOpResult = withContext(Dispatchers.IO) {
        val clean = folderName.trim().replace(Regex("[\\\\/:*?\"<>|]"), "")
        if (clean.isEmpty()) return@withContext FileOpResult.Error("Enter a valid folder name")
        try {
            val treeDocId = DocumentsContract.getTreeDocumentId(targetTreeUri)
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(targetTreeUri, treeDocId)
            val created = DocumentsContract.createDocument(
                context.contentResolver,
                parentDocUri,
                DocumentsContract.Document.MIME_TYPE_DIR,
                clean,
            )
            if (created != null) {
                FileOpResult.Success("Created folder \"$clean\"")
            } else {
                FileOpResult.Error("Folder creation was denied by storage provider")
            }
        } catch (e: Exception) {
            FileOpResult.Error(e.message ?: "Failed to create folder")
        }
    }
}
