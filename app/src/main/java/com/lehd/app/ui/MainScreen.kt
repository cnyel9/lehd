package com.lehd.app.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lehd.app.ResultData
import com.lehd.app.engine.GalleryStore
import com.lehd.app.engine.ILoveImgEngine
import com.lehd.app.engine.ImagePreparer
import com.lehd.app.engine.PrepareResult
import com.lehd.app.engine.PreparedImage
import com.lehd.app.ui.theme.LehdAccent
import com.lehd.app.ui.theme.LehdError
import com.lehd.app.ui.theme.LehdOnAccent
import com.lehd.app.ui.theme.LehdTextMuted
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun MainScreen(
    onDone: (ResultData) -> Unit,
    onOpenHistory: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var prepared by remember { mutableStateOf<PreparedImage?>(null) }
    var beforeBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var multiplier by remember { mutableIntStateOf(2) }
    var processing by remember { mutableStateOf(false) }
    var elapsed by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(processing) {
        if (processing) {
            elapsed = 0
            while (processing) {
                delay(1000)
                elapsed++
            }
        }
    }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        error = null
        scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val resolver = context.contentResolver
                    val raw = resolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("Gambar tidak bisa dibaca")
                    var displayName = "gambar"
                    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                        ?.use { c ->
                            if (c.moveToFirst()) {
                                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                                if (idx >= 0) displayName = c.getString(idx) ?: displayName
                            }
                        }
                    val mime = resolver.getType(uri)
                    Triple(raw, displayName, mime)
                }
            }
            loaded.onSuccess { (raw, displayName, mime) ->
                when (val result = ImagePreparer.prepare(raw, displayName, mime)) {
                    is PrepareResult.Ok -> {
                        prepared = result.image
                        beforeBitmap = withContext(Dispatchers.Default) {
                            runCatching {
                                BitmapFactory.decodeByteArray(
                                    result.image.bytes, 0, result.image.bytes.size
                                )
                            }.getOrNull()
                        }
                    }
                    is PrepareResult.Rejected -> {
                        prepared = null
                        beforeBitmap = null
                        error = result.message
                    }
                }
            }.onFailure {
                prepared = null
                beforeBitmap = null
                error = it.message ?: "Gambar tidak bisa dibaca"
            }
        }
    }

    fun pickImage() {
        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    fun startUpscale() {
        val file = prepared ?: return
        if (processing) return
        processing = true
        error = null
        scope.launch {
            try {
                val output = ILoveImgEngine.upscale(
                    file.bytes, file.filename, file.mime, multiplier
                )
                val afterBmp = withContext(Dispatchers.Default) {
                    BitmapFactory.decodeByteArray(output.bytes, 0, output.bytes.size)
                } ?: throw IllegalStateException("Hasil upscale tidak bisa dibaca")
                var savedUri: Uri? = null
                var saveError: String? = null
                try {
                    savedUri = withContext(Dispatchers.IO) {
                        GalleryStore.save(context, output.bytes, output.filename)
                    }
                } catch (e: Exception) {
                    saveError = "Hasil jadi tapi gagal menyimpan otomatis: ${e.message}"
                }
                val before = beforeBitmap
                onDone(
                    ResultData(
                        beforeBitmap = before ?: afterBmp,
                        afterBitmap = afterBmp,
                        beforeWidth = before?.width ?: 0,
                        beforeHeight = before?.height ?: 0,
                        afterWidth = afterBmp.width,
                        afterHeight = afterBmp.height,
                        inputBytes = file.bytes.size.toLong(),
                        outputBytes = output.bytes.size.toLong(),
                        multiplier = multiplier,
                        savedUri = savedUri,
                        savedName = output.filename,
                        saveError = saveError
                    )
                )
            } catch (e: Exception) {
                error = e.message ?: "Upscale gagal, coba lagi"
            } finally {
                processing = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp)
    ) {
        // Kepala halaman
        Row {
            Text(
                text = "LeHD",
                style = MaterialTheme.typography.headlineMedium
            )
            Text(
                text = ".",
                style = MaterialTheme.typography.headlineMedium,
                color = LehdAccent
            )
        }
        Text(
            text = "Perbesar resolusi gambar 2x atau 4x.",
            style = MaterialTheme.typography.bodyMedium,
            color = LehdTextMuted
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Seksi gambar
        SectionHeader("Gambar")
        BigCard {
            val bmp = beforeBitmap
            val file = prepared
            if (bmp != null && file != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Gambar dipilih",
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .clip(RoundedCornerShape(16.dp)),
                    contentScale = ContentScale.Fit
                )
                Spacer(modifier = Modifier.height(14.dp))
                SectionRow(
                    icon = Icons.Filled.Image,
                    title = file.filename,
                    subtitle = "${bmp.width} x ${bmp.height} px · ${formatBytes(file.bytes.size.toLong())}"
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { pickImage() },
                    enabled = !processing,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Ganti gambar")
                }
            } else {
                SectionRow(
                    icon = Icons.Filled.PhotoLibrary,
                    title = "Pilih gambar",
                    subtitle = "Ambil dari galeri perangkat"
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "JPG atau PNG, maksimal 6 MB, format lain otomatis dikonversi ke JPG. GIF dan SVG tidak didukung.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LehdTextMuted
                )
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = { pickImage() },
                    enabled = !processing,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LehdAccent,
                        contentColor = LehdOnAccent
                    )
                ) {
                    Text("Pilih dari galeri", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Seksi skala
        SectionHeader("Skala perbesaran")
        BigCard {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = multiplier == 2,
                    onClick = { multiplier = 2 },
                    enabled = !processing,
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                ) { Text("2x", fontWeight = FontWeight.Bold) }
                SegmentedButton(
                    selected = multiplier == 4,
                    onClick = { multiplier = 4 },
                    enabled = !processing,
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                ) { Text("4x", fontWeight = FontWeight.Bold) }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Hasil otomatis tersimpan ke galeri di folder Pictures/LevHD.",
                style = MaterialTheme.typography.bodySmall,
                color = LehdTextMuted
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = { startUpscale() },
            enabled = prepared != null && !processing,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = LehdAccent,
                contentColor = LehdOnAccent
            )
        ) {
            Text(
                text = if (processing) "Sedang memproses..." else "Upscale sekarang",
                style = MaterialTheme.typography.labelLarge
            )
        }

        if (processing) {
            Spacer(modifier = Modifier.height(16.dp))
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = LehdAccent
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Sedang memproses di server pemroses, biasanya 1 sampai 2 menit... $elapsed dtk",
                style = MaterialTheme.typography.bodySmall,
                color = LehdTextMuted
            )
        }

        val err = error
        if (err != null) {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = err,
                style = MaterialTheme.typography.bodyMedium,
                color = LehdError
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Seksi lainnya
        SectionHeader("Lainnya")
        BigCard {
            SectionRow(
                icon = Icons.Filled.History,
                title = "Riwayat hasil",
                subtitle = "Lihat hasil upscale yang tersimpan",
                onClick = if (processing) null else onOpenHistory,
                trailing = {
                    Icon(
                        imageVector = Icons.Filled.ChevronRight,
                        contentDescription = null,
                        tint = LehdTextMuted
                    )
                }
            )
        }
    }
}
