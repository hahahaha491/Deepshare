package com.deepshare.app.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.deepshare.app.data.PostType

@Composable
fun UploadScreen(vm: AppViewModel, onDone: () -> Unit) {
    val context = LocalContext.current
    var type by rememberSaveable { mutableStateOf(PostType.TEXT) }
    var title by rememberSaveable { mutableStateOf("") }
    var text by rememberSaveable { mutableStateOf("") }
    var mediaUri by rememberSaveable { mutableStateOf<Uri?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        mediaUri = uri
    }

    Column(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Buat Post", style = MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = type == PostType.TEXT, onClick = { type = PostType.TEXT; mediaUri = null },
                label = { Text("Teks") })
            FilterChip(selected = type == PostType.IMAGE, onClick = { type = PostType.IMAGE },
                label = { Text("Gambar") })
            FilterChip(selected = type == PostType.VIDEO, onClick = { type = PostType.VIDEO },
                label = { Text("Video") })
        }
        OutlinedTextField(
            value = title, onValueChange = { title = it },
            label = { Text("Judul") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = text, onValueChange = { text = it },
            label = { Text(if (type == PostType.TEXT) "Isi teks" else "Deskripsi (teks disimpan di aplikasi)") },
            modifier = Modifier.fillMaxWidth().height(120.dp),
        )
        if (type != PostType.TEXT) {
            OutlinedButton(onClick = {
                picker.launch(if (type == PostType.IMAGE) "image/*" else "video/*")
            }) {
                Text(
                    when {
                        mediaUri != null -> "Terpilih ✓ (ketuk untuk ganti)"
                        type == PostType.IMAGE -> "Pilih gambar dari galeri"
                        else -> "Pilih video dari galeri"
                    },
                )
            }
        }
        vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Spacer(Modifier.height(4.dp))
        if (vm.loading) {
            CircularProgressIndicator()
            Text("Mengupload ke EUDataVault…")
        } else {
            Button(
                modifier = Modifier.fillMaxWidth(),
                enabled = title.isNotBlank() && (type == PostType.TEXT || mediaUri != null),
                onClick = {
                    when (type) {
                        PostType.TEXT -> vm.postText(title, text, onDone)
                        PostType.IMAGE -> {
                            val uri = mediaUri ?: return@Button
                            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                                ?: return@Button
                            val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                            val ext = if (mime.contains("png")) "png" else "jpg"
                            vm.postImage(title, text, bytes, ext, onDone)
                        }
                        PostType.VIDEO -> {
                            val uri = mediaUri ?: return@Button
                            val length = context.contentResolver.openAssetFileDescriptor(uri, "r")
                                ?.use { it.length } ?: -1L
                            val stream = context.contentResolver.openInputStream(uri) ?: return@Button
                            val mime = context.contentResolver.getType(uri) ?: "video/mp4"
                            val ext = mime.substringAfter("/").ifBlank { "mp4" }
                            vm.postVideo(title, text, stream, length, ext, onDone)
                        }
                    }
                },
            ) {
                Text("Upload")
            }
        }
    }
}
