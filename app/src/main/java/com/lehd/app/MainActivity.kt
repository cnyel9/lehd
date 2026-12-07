package com.lehd.app

import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.lehd.app.ui.HistoryScreen
import com.lehd.app.ui.MainScreen
import com.lehd.app.ui.ResultScreen
import com.lehd.app.ui.theme.LeHDTheme

data class ResultData(
    val beforeBitmap: Bitmap,
    val afterBitmap: Bitmap,
    val beforeWidth: Int,
    val beforeHeight: Int,
    val afterWidth: Int,
    val afterHeight: Int,
    val inputBytes: Long,
    val outputBytes: Long,
    val multiplier: Int,
    val savedUri: Uri?,
    val savedName: String,
    val saveError: String?
)

private sealed interface Screen {
    data object Utama : Screen
    data class Hasil(val data: ResultData) : Screen
    data object Riwayat : Screen
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            LeHDTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AppRoot()
                }
            }
        }
    }
}

@Composable
private fun AppRoot() {
    var screen by remember { mutableStateOf<Screen>(Screen.Utama) }
    when (val s = screen) {
        is Screen.Utama -> MainScreen(
            onDone = { data -> screen = Screen.Hasil(data) },
            onOpenHistory = { screen = Screen.Riwayat }
        )
        is Screen.Hasil -> ResultScreen(
            data = s.data,
            onAgain = { screen = Screen.Utama }
        )
        is Screen.Riwayat -> HistoryScreen(
            onBack = { screen = Screen.Utama }
        )
    }
}
