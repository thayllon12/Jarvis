package com.devai.screenrecorder

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {
    private var includeMic by mutableStateOf(false)
    private var recording by mutableStateOf(false)

    private val projectionLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK && result.data != null) {
            val intent = Intent(this, ScreenRecordService::class.java).apply {
                action = ScreenRecordService.ACTION_START
                putExtra(ScreenRecordService.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(ScreenRecordService.EXTRA_DATA, result.data)
                putExtra(ScreenRecordService.EXTRA_MIC, includeMic)
            }
            ContextCompat.startForegroundService(this, intent)
            recording = true
        }
    }

    private val audioPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        launchProjection()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            RecorderTheme {
                RecorderScreen(recording, includeMic, { includeMic = it }, {
                    if (includeMic && ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                        audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    } else launchProjection()
                }, {
                    startService(Intent(this, ScreenRecordService::class.java).setAction(ScreenRecordService.ACTION_STOP))
                    recording = false
                })
            }
        }
    }

    private fun launchProjection() {
        val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projectionLauncher.launch(manager.createScreenCaptureIntent())
    }
}

@Composable
private fun RecorderTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme(
        primary = Color(0xFF8B7CFF), secondary = Color(0xFF55D6C2),
        background = Color(0xFF080B14), surface = Color(0xFF151A29)
    ), content = content)
}

@Composable
private fun RecorderScreen(recording: Boolean, includeMic: Boolean, onMicChange: (Boolean) -> Unit, onStart: () -> Unit, onStop: () -> Unit) {
    val bg = Brush.linearGradient(listOf(Color(0xFF090D19), Color(0xFF17132C), Color(0xFF080B14)))
    Surface(modifier = Modifier.fillMaxSize(), color = Color.Transparent) {
        Column(Modifier.fillMaxSize().background(bg).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(34.dp))
            Text("DEV", color = Color(0xFF9B91FF), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Text("Screen Recorder", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Captura simples. Qualidade nítida.", color = Color(0xFF9AA3B8), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(52.dp))
            Box(Modifier.size(220.dp).background(Brush.radialGradient(listOf(Color(0x443F36A8), Color(0x111B2338), Color.Transparent)), CircleShape), contentAlignment = Alignment.Center) {
                Box(Modifier.size(148.dp).background(Color(0xFF1A2033), CircleShape), contentAlignment = Alignment.Center) {
                    Icon(if (recording) Icons.Default.Stop else Icons.Default.FiberManualRecord, null, tint = if (recording) Color(0xFFFF6B78) else Color(0xFF9B91FF), modifier = Modifier.size(58.dp))
                }
            }
            Text(if (recording) "Gravação em andamento" else "Pronto para gravar", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(if (recording) "A captura está ativa em segundo plano." else "O Android pedirá autorização antes de iniciar.", color = Color(0xFF9AA3B8), style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(32.dp))
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color(0xCC171D2D))) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Áudio do microfone", color = Color.White, fontWeight = FontWeight.Medium)
                        Text("Grava sua voz junto com a tela", color = Color(0xFF9AA3B8), style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(checked = includeMic, onCheckedChange = onMicChange, enabled = !recording)
                }
            }
            Spacer(Modifier.weight(1f))
            Button(onClick = if (recording) onStop else onStart, modifier = Modifier.fillMaxWidth().height(58.dp), shape = RoundedCornerShape(18.dp), colors = ButtonDefaults.buttonColors(containerColor = if (recording) Color(0xFFB94154) else Color(0xFF7568E8))) {
                Icon(if (recording) Icons.Default.Stop else Icons.Default.FiberManualRecord, null)
                Spacer(Modifier.width(10.dp))
                Text(if (recording) "Finalizar gravação" else "Iniciar gravação", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(14.dp))
            Text("Os vídeos são salvos em Movies/DevScreenRecorder", color = Color(0xFF778198), style = MaterialTheme.typography.labelSmall)
            Spacer(Modifier.height(12.dp))
        }
    }
}
