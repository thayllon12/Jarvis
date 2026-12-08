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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

private val AppBg = Color(0xFF101114)
private val SurfaceDark = Color(0xFF1B1D21)
private val SurfaceSoft = Color(0xFF24272C)
private val Accent = Color(0xFFFF3B45)
private val TextMain = Color(0xFFF4F4F5)
private val TextMuted = Color(0xFF9A9DA3)

class MainActivity : ComponentActivity() {
    private var includeMic by mutableStateOf(false)
    private var recording by mutableStateOf(false)
    private var showSettings by mutableStateOf(false)
    private var resolution by mutableStateOf("Tela inteira")
    private var frameRate by mutableStateOf("30 FPS")
    private var quality by mutableStateOf("Alta · 8 Mbps")

    private val projectionLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK && result.data != null) {
            val scale = when (resolution) { "75% da tela" -> 75; "50% da tela" -> 50; else -> 100 }
            val bitrate = when (quality) { "Máxima · 12 Mbps" -> 12_000_000; "Padrão · 4 Mbps" -> 4_000_000; else -> 8_000_000 }
            val fps = frameRate.substringBefore(" ").toIntOrNull() ?: 30
            val intent = Intent(this, ScreenRecordService::class.java).apply {
                action = ScreenRecordService.ACTION_START
                putExtra(ScreenRecordService.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(ScreenRecordService.EXTRA_DATA, result.data)
                putExtra(ScreenRecordService.EXTRA_MIC, includeMic)
                putExtra(ScreenRecordService.EXTRA_SCALE, scale)
                putExtra(ScreenRecordService.EXTRA_BITRATE, bitrate)
                putExtra(ScreenRecordService.EXTRA_FPS, fps)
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
        val prefs = getSharedPreferences("recorder", MODE_PRIVATE)
        includeMic = prefs.getBoolean("mic", false)
        resolution = prefs.getString("resolution", "Tela inteira") ?: "Tela inteira"
        frameRate = prefs.getString("fps", "30 FPS") ?: "30 FPS"
        quality = prefs.getString("quality", "Alta · 8 Mbps") ?: "Alta · 8 Mbps"
        window.statusBarColor = android.graphics.Color.rgb(16, 17, 20)
        window.navigationBarColor = android.graphics.Color.rgb(16, 17, 20)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Accent, background = AppBg, surface = SurfaceDark,
                onBackground = TextMain, onSurface = TextMain
            )) {
                if (showSettings) {
                    SettingsScreen(
                        resolution, frameRate, quality, includeMic,
                        onBack = { showSettings = false },
                        onResolution = { resolution = it; prefs.edit().putString("resolution", it).apply() },
                        onFps = { frameRate = it; prefs.edit().putString("fps", it).apply() },
                        onQuality = { quality = it; prefs.edit().putString("quality", it).apply() },
                        onMic = { includeMic = it; prefs.edit().putBoolean("mic", it).apply() }
                    )
                } else {
                    RecorderHome(
                        recording, includeMic, resolution, frameRate, quality,
                        onSettings = { showSettings = true },
                        onMic = { includeMic = it; prefs.edit().putBoolean("mic", it).apply() },
                        onStart = {
                            if (includeMic && ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            } else launchProjection()
                        },
                        onStop = {
                            startService(Intent(this, ScreenRecordService::class.java).setAction(ScreenRecordService.ACTION_STOP))
                            recording = false
                        },
                        onGallery = { openGallery() }
                    )
                }
            }
        }
    }

    private fun launchProjection() {
        val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projectionLauncher.launch(manager.createScreenCaptureIntent())
    }

    private fun openGallery() {
        val intent = Intent(Intent.ACTION_VIEW).apply { type = "video/*" }
        try { startActivity(intent) } catch (_: Exception) {
            startActivity(Intent(Intent.ACTION_GET_CONTENT).apply { type = "video/*" })
        }
    }
}

@Composable
private fun RecorderHome(
    recording: Boolean, mic: Boolean, resolution: String, fps: String, quality: String,
    onSettings: () -> Unit, onMic: (Boolean) -> Unit, onStart: () -> Unit,
    onStop: () -> Unit, onGallery: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().background(AppBg).statusBarsPadding().navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth().height(54.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Gravador de tela", fontSize = 21.sp, fontWeight = FontWeight.SemiBold, color = TextMain)
                Text("DEV SCREEN RECORDER", fontSize = 10.sp, letterSpacing = 1.5.sp, color = TextMuted)
            }
            IconButton(onClick = onSettings) {
                Icon(Icons.Default.Settings, contentDescription = "Configurações", tint = TextMain)
            }
        }
        Spacer(Modifier.height(26.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(9.dp).background(if (recording) Accent else Color(0xFF49C78A), CircleShape))
            Spacer(Modifier.width(9.dp))
            Text(if (recording) "Gravação em andamento" else "Pronto para gravar", color = TextMuted, fontSize = 13.sp)
        }
        Spacer(Modifier.height(24.dp))
        Box(
            Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(26.dp)).background(SurfaceDark),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.ScreenShare, contentDescription = null, tint = TextMuted, modifier = Modifier.size(42.dp))
                Spacer(Modifier.height(18.dp))
                Text(if (recording) "Sua tela está sendo gravada" else "Capture sua tela", color = TextMain, fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text(if (recording) "Toque em parar quando terminar." else "Vídeos salvos automaticamente na galeria.", color = TextMuted, fontSize = 13.sp)
                Spacer(Modifier.height(30.dp))
                Box(
                    Modifier.size(104.dp).clip(CircleShape).background(Accent).clickable { if (recording) onStop() else onStart() },
                    contentAlignment = Alignment.Center
                ) {
                    if (recording) {
                        Box(Modifier.size(31.dp).clip(RoundedCornerShape(6.dp)).background(Color.White))
                    } else {
                        Box(Modifier.size(34.dp).clip(CircleShape).background(Color.White))
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(if (recording) "PARAR GRAVAÇÃO" else "INICIAR GRAVAÇÃO", color = if (recording) Accent else TextMain, fontSize = 12.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SummaryCell("RESOLUÇÃO", resolution, Modifier.weight(1f))
            SummaryCell("FPS", fps, Modifier.weight(1f))
            SummaryCell("QUALIDADE", quality.substringBefore(" ·"), Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        Surface(Modifier.fillMaxWidth(), color = SurfaceDark, shape = RoundedCornerShape(16.dp)) {
            Row(Modifier.padding(horizontal = 15.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Mic, contentDescription = null, tint = TextMuted)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Microfone", color = TextMain, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text(if (mic) "Sua voz será incluída" else "Áudio do microfone desligado", color = TextMuted, fontSize = 11.sp)
                }
                Switch(checked = mic, onCheckedChange = onMic, enabled = !recording)
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onGallery, Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp)) {
            Icon(Icons.Default.FolderOpen, contentDescription = null)
            Spacer(Modifier.width(9.dp))
            Text("Minhas gravações")
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun SummaryCell(label: String, value: String, modifier: Modifier) {
    Surface(modifier, color = SurfaceDark, shape = RoundedCornerShape(13.dp)) {
        Column(Modifier.padding(horizontal = 11.dp, vertical = 12.dp)) {
            Text(label, color = TextMuted, fontSize = 9.sp, letterSpacing = .7.sp)
            Spacer(Modifier.height(5.dp))
            Text(value, color = TextMain, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
private fun SettingsScreen(
    resolution: String, fps: String, quality: String, mic: Boolean,
    onBack: () -> Unit, onResolution: (String) -> Unit, onFps: (String) -> Unit,
    onQuality: (String) -> Unit, onMic: (Boolean) -> Unit
) {
    Column(Modifier.fillMaxSize().background(AppBg).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Voltar") }
            Text("Configurações", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 10.dp)) {
            SettingSection("VÍDEO")
            ChoiceSetting("Resolução", resolution, listOf("Tela inteira", "75% da tela", "50% da tela"), onResolution)
            HorizontalDivider(color = SurfaceSoft)
            ChoiceSetting("Taxa de quadros", fps, listOf("24 FPS", "30 FPS", "60 FPS"), onFps)
            HorizontalDivider(color = SurfaceSoft)
            ChoiceSetting("Qualidade", quality, listOf("Padrão · 4 Mbps", "Alta · 8 Mbps", "Máxima · 12 Mbps"), onQuality)
            Spacer(Modifier.height(25.dp))
            SettingSection("ÁUDIO")
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Gravar microfone", color = TextMain, fontSize = 15.sp)
                    Text("Inclui sua voz no vídeo", color = TextMuted, fontSize = 12.sp)
                }
                Switch(checked = mic, onCheckedChange = onMic)
            }
            Spacer(Modifier.height(25.dp))
            SettingSection("ARMAZENAMENTO")
            Text("Os vídeos são salvos em Filmes / DevScreenRecorder e também aparecem na galeria do aparelho.", color = TextMuted, fontSize = 13.sp, lineHeight = 20.sp)
            Spacer(Modifier.height(25.dp))
            SettingSection("SOBRE")
            Text("Dev Screen Recorder 1.2", color = TextMain, fontSize = 14.sp)
            Text("Gravador de tela para Android", color = TextMuted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun SettingSection(title: String) {
    Text(title, color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun ChoiceSetting(title: String, selected: String, options: List<String>, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        Row(Modifier.fillMaxWidth().clickable { expanded = true }.padding(vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = TextMain, fontSize = 15.sp, modifier = Modifier.weight(1f))
            Text(selected, color = TextMuted, fontSize = 13.sp)
            Spacer(Modifier.width(8.dp))
            Text("›", color = TextMuted, fontSize = 22.sp)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(text = { Text(option) }, onClick = { onSelect(option); expanded = false })
            }
        }
    }
}
