package com.lehd.app.ui

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Hd
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.lehd.app.ResultData
import com.lehd.app.engine.GalleryStore
import com.lehd.app.ui.theme.LehdAccent
import com.lehd.app.ui.theme.LehdError
import com.lehd.app.ui.theme.LehdOnAccent
import com.lehd.app.ui.theme.LehdTextMuted
import kotlin.math.roundToInt

@Composable
fun ResultScreen(
    data: ResultData,
    onAgain: () -> Unit
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp)
    ) {
        Row {
            Text(
                text = "Hasil",
                style = MaterialTheme.typography.headlineMedium
            )
            Text(
                text = ".",
                style = MaterialTheme.typography.headlineMedium,
                color = LehdAccent
            )
        }
        Text(
            text = "Geser garis di gambar untuk membandingkan sebelum dan sesudah.",
            style = MaterialTheme.typography.bodyMedium,
            color = LehdTextMuted
        )

        Spacer(modifier = Modifier.height(20.dp))

        CompareSlider(
            before = data.beforeBitmap,
            after = data.afterBitmap,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(24.dp))

        SectionHeader("Rincian")
        BigCard {
            SectionRow(
                icon = Icons.Filled.Image,
                title = "Sebelum",
                subtitle = "${data.beforeWidth} x ${data.beforeHeight} px · ${formatBytes(data.inputBytes)}"
            )
            SectionRow(
                icon = Icons.Filled.Hd,
                title = "Sesudah",
                subtitle = "${data.afterWidth} x ${data.afterHeight} px · ${formatBytes(data.outputBytes)}"
            )
            SectionRow(
                icon = Icons.Filled.AspectRatio,
                title = "Skala perbesaran",
                subtitle = "Gambar diperbesar dari ukuran asal",
                trailing = { AccentChip("${data.multiplier}x") }
            )
            if (data.savedUri != null) {
                SectionRow(
                    icon = Icons.Filled.CheckCircle,
                    title = "Tersimpan otomatis",
                    subtitle = "Pictures/LevHD · ${data.savedName}"
                )
            }
        }

        val saveErr = data.saveError
        if (saveErr != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = saveErr,
                style = MaterialTheme.typography.bodyMedium,
                color = LehdError
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        val uri = data.savedUri
        Button(
            onClick = {
                if (uri != null) {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = GalleryStore.mimeFromName(data.savedName)
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(
                        Intent.createChooser(intent, "Bagikan hasil")
                    )
                }
            },
            enabled = uri != null,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = LehdAccent,
                contentColor = LehdOnAccent
            )
        ) {
            Text("Bagikan", style = MaterialTheme.typography.labelLarge)
        }

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedButton(
            onClick = onAgain,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text("Upscale gambar lain", style = MaterialTheme.typography.labelLarge)
        }
    }
}

/**
 * Slider banding Before/After. Arah sama seperti web:
 * geser ke kanan memperbesar bagian After (After menutupi dari kiri).
 */
@Composable
fun CompareSlider(
    before: Bitmap,
    after: Bitmap,
    modifier: Modifier = Modifier
) {
    var fraction by remember { mutableFloatStateOf(0.5f) }
    val aspect = if (before.height > 0) {
        before.width.toFloat() / before.height.toFloat()
    } else {
        1f
    }

    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(aspect)
            .clip(RoundedCornerShape(24.dp))
            .pointerInput(Unit) {
                detectTapGestures { pos ->
                    fraction = (pos.x / size.width).coerceIn(0f, 1f)
                }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    fraction = (change.position.x / size.width).coerceIn(0f, 1f)
                    change.consume()
                }
            }
    ) {
        val fullW = maxWidth
        val fullH = maxHeight

        // Before: lapisan penuh di bawah.
        Image(
            bitmap = before.asImageBitmap(),
            contentDescription = "Sebelum",
            modifier = Modifier.size(fullW, fullH),
            contentScale = ContentScale.FillBounds
        )
        // After: menutupi dari kiri selebar fraction (geser kanan = After membesar).
        Box(
            modifier = Modifier
                .width(fullW * fraction)
                .height(fullH)
                .clipToBounds()
        ) {
            Image(
                bitmap = after.asImageBitmap(),
                contentDescription = "Sesudah",
                modifier = Modifier.size(fullW, fullH),
                contentScale = ContentScale.FillBounds
            )
        }
        // Garis pembatas + pegangan.
        Box(
            modifier = Modifier
                .offset { IntOffset((fullW.toPx() * fraction).roundToInt() - 1, 0) }
                .width(2.dp)
                .height(fullH)
                .background(LehdAccent)
        )
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        (fullW.toPx() * fraction).roundToInt() - 15.dp.toPx().roundToInt(),
                        (fullH.toPx() / 2 - 15.dp.toPx()).roundToInt()
                    )
                }
                .size(30.dp)
                .background(LehdAccent, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.SwapHoriz,
                contentDescription = "Geser untuk membandingkan",
                tint = LehdOnAccent,
                modifier = Modifier.size(18.dp)
            )
        }
        // Label Before / After.
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
                .background(
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    RoundedCornerShape(8.dp)
                )
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text("Before", style = MaterialTheme.typography.bodySmall)
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
                .background(
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    RoundedCornerShape(8.dp)
                )
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text("After", style = MaterialTheme.typography.bodySmall)
        }
    }
}
