package ru.taurlom.tnote.presentation.components

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.taurlom.tnote.R
import ru.taurlom.tnote.data.local.DocumentFileSaver
import ru.taurlom.tnote.domain.model.DocumentAttachment
import ru.taurlom.tnote.presentation.lock.LocalDocumentExternalActivity

@Composable
fun DocumentFileList(files: List<DocumentAttachment>, onRemove: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val launchExternal = LocalDocumentExternalActivity.current
    var exportId by rememberSaveable { mutableStateOf<String?>(null) }
    var removeId by rememberSaveable { mutableStateOf<String?>(null) }
    var exporting by remember { mutableStateOf(false) }
    var pdfId by rememberSaveable { mutableStateOf<String?>(null) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val file = files.find { it.id == exportId }
        val uri = result.data?.data
        exportId = null
        if (result.resultCode == android.app.Activity.RESULT_OK && uri != null && file != null) {
            exporting = true
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        try {
                            val source = checkNotNull(DocumentFileSaver.resolve(context, file.relativePath))
                            source.inputStream().use { input ->
                                checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { output -> input.copyTo(output) }
                            }
                        } catch (e: Exception) {
                            runCatching { context.contentResolver.delete(uri, null, null) }
                            throw e
                        }
                    }
                    Toast.makeText(context, R.string.document_file_saved, Toast.LENGTH_SHORT).show()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    Toast.makeText(context, R.string.document_file_action_failed, Toast.LENGTH_LONG).show()
                } finally {
                    exporting = false
                }
            }
        }
    }

    fun launch(file: DocumentAttachment, share: Boolean) {
        try {
            val local = checkNotNull(DocumentFileSaver.resolve(context, file.relativePath))
            check(local.isFile)
            val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", local, file.displayName)
            val intent = Intent(if (share) Intent.ACTION_SEND else Intent.ACTION_VIEW).apply {
                if (share) {
                    type = file.mimeType
                    putExtra(Intent.EXTRA_STREAM, uri)
                } else {
                    setDataAndType(uri, file.mimeType)
                }
                clipData = ClipData.newRawUri(file.displayName, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(if (share) Intent.createChooser(intent, file.displayName) else intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, R.string.document_file_no_viewer, Toast.LENGTH_LONG).show()
        } catch (_: Exception) {
            Toast.makeText(context, R.string.document_file_action_failed, Toast.LENGTH_LONG).show()
        }
    }

    fun open(file: DocumentAttachment) {
        if (file.fileType().kind == DocumentFileKind.PDF) pdfId = file.id else launch(file, false)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.document_files), style = MaterialTheme.typography.titleMedium)
        if (exporting) LinearProgressIndicator(Modifier.fillMaxWidth())
        files.forEach { file ->
            val fileType = file.fileType()
            Row(
                Modifier.fillMaxWidth().listItemSurface().clickable { open(file) }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DocumentFileBadge(fileType)
                Column(Modifier.weight(1f)) {
                    Text(file.displayName, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${fileType.extension} · ${Formatter.formatFileSize(context, file.sizeBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                AppButtonMenu(
                    actions = listOf(
                        AppMenuAction(stringResource(R.string.document_open_file)) { open(file) },
                        AppMenuAction(stringResource(R.string.document_share_file)) { launch(file, true) },
                        AppMenuAction(stringResource(R.string.document_save_file), enabled = !exporting) {
                            exportId = file.id
                            launchExternal {
                                export.launch(
                                    Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                                        addCategory(Intent.CATEGORY_OPENABLE)
                                        type = file.mimeType
                                        putExtra(Intent.EXTRA_TITLE, file.displayName)
                                    },
                                )
                            }
                        },
                        AppMenuAction(stringResource(R.string.document_remove_file)) { removeId = file.id },
                    ),
                )
            }
        }
    }
    files.find { it.id == pdfId }?.let { file ->
        PdfViewerDialog(file, onDismiss = { pdfId = null }, onOpenExternal = { launch(file, false) })
    }
    files.find { it.id == removeId }?.let { file ->
        ConfirmDeleteDialog(
            title = stringResource(R.string.document_remove_file),
            text = stringResource(R.string.document_remove_file_confirm, file.displayName),
            onDismiss = { removeId = null },
            onConfirm = {
                removeId = null
                onRemove(file.id)
            },
        )
    }
}
