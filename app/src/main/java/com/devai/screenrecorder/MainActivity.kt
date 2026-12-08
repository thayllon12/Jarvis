package com.devai.screenrecorder

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

private val Ink = Color(0xFF08090F)
private val Panel = Color(0xFF151720)
private val Muted = Color(0xFF9297A7)
private val Red = Color(0xFFFF344D)
private val SoftRed = Color(0xFFFF7181)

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
        window.statusBarColor = android.graphics.Color.rgb(8, 9, 15)
        window.navigationBarColor = android.graphics.Color.rgb(8, 9, 15)
        setContent {
            RecorderTheme {
                RecorderScreen(
                    recording = recording,
                    includeMic = includeMic,
                    onMicChange = { includeMic = it },
                    onStart = {
                        if (includeMic && ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        } else launchProjection()
                    },
                    onStop = {
                        startService(Intent(this, ScreenRecordService::class.java).setAction(ScreenRecordService.ACTION_STOP))
                        recording = false
                    },
                    onGallery = {
                        val intent = Intent(Intent.ACTION_VIEW).apply { type = "video/*" }
                        try { startActivity(intent) } catch (_: Exception) {
                            startActivity(Intent(Intent.ACTION_GET_CONTENT).apply { type = "video/*" })
                        }
                    }
                )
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
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Red,
            secondary = SoftRed,
            background = Ink,
            surface = Panel,
            onBackground = Color.White,
            onSurface = Color.White
        ),
        content = content
    )
}

@Composable
private fun RecorderScreen(
    recording: Boolean,
    includeMic: Boolean,
    onMicChange: (Boolean) -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onGallery: () -> Unit
) {
    val background = Brush.verticalGradient(
        listOf(Color(0xFF151019), Ink, Color(0xFF090B12))
    )
    Box(Modifier.fillMaxSize().background(background)) {
        Box(
            Modifier.align(Alignment.TopEnd).offset(x = 80.dp, y = (-70).dp)
                .size(230.dp).blur(85.dp).background(Color(0x44FF2948), CircleShape)
        )
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(43.dp).clip(RoundedCornerShape(14.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF40202B), Color(0xFF171923))))
                        .border(1.dp, Color(0x55FF6377), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    RecordGlyph(Modifier.size(21.dp), recording)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("DEV", color = SoftRed, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold)
                    Text("Screen Recorder", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Box(
                    Modifier.clip(CircleShape).background(Color(0xFF1C202B))
                        .border(1.dp, Color(0xFF303442), CircleShape).padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(6.dp).background(if (recording) Red else Color(0xFF53D6A1), CircleShape))
                        Spacer(Modifier.width(7.dp))
                        Text(if (recording) "REC" else "READY", color = Color(0xFFDDE0EA), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(Modifier.height(42.dp))
            Text("CAPTURA DE TELA", color = Muted, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, letterSpacing = androidx.compose.ui.unit.sp(2))
            Spacer(Modifier.height(8.dp))
            Text(
                if (recording) "Você está gravando." else "Tudo pronto\npara capturar.",
                color = Color.White,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                lineHeight = androidx.compose.ui.unit.sp(34)
            )
            Spacer(Modifier.height(7.dp))
            Text(
                if (recording) "Sua tela está sendo salva em vídeo." else "Grave seus melhores momentos em alta qualidade.",
                color = Muted,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(26.dp))
            Box(Modifier.size(228.dp), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(218.dp).background(
                        Brush.radialGradient(listOf(Color(0x44FF344D), Color(0x13FF344D), Color.Transparent)),
                        CircleShape
                    )
                )
                Box(Modifier.size(184.dp).border(1.dp, Color(0x22FF7181), CircleShape))
                Box(Modifier.size(158.dp).border(1.dp, Color(0x334B5263), CircleShape))
                Box(
                    Modifier.size(126.dp).clip(CircleShape)
                        .background(Brush.linearGradient(listOf(Color(0xFF3A1B28), Color(0xFF171923))))
                        .border(1.dp, Color(0x99FF5368), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier.size(91.dp).clip(CircleShape)
                            .background(Brush.linearGradient(listOf(Color(0xFFFF5368), Color(0xFFD71937))))
                            .border(1.dp, Color(0xFFFFA0AA), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        RecordGlyph(Modifier.size(34.dp), recording, Color.White)
                    }
                }
            }
            Text(
                if (recording) "GRAVAÇÃO ATIVA" else "TOQUE PARA COMEÇAR",
                color = if (recording) SoftRed else Color(0xFFD8DAE3),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                letterSpacing = androidx.compose.ui.unit.sp(1.4)
            )

            Spacer(Modifier.height(27.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                InfoTile(Modifier.weight(1f), "FORMATO", "MP4", "Compatível")
                InfoTile(Modifier.weight(1f), "QUALIDADE", "1080p*", "Até a tela")
            }
            Spacer(Modifier.height(13.dp))
            Card(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xCC171A24)),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF292D3A))
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 17.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF29202A)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("MIC", color = SoftRed, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Áudio do microfone", color = Color.White, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text("Inclui sua voz na gravação", color = Muted, style = MaterialTheme.typography.labelSmall)
                    }
                    Switch(
                        checked = includeMic,
                        onCheckedChange = onMicChange,
                        enabled = !recording,
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Red)
                    )
                }
            }

            Spacer(Modifier.weight(1f))
            Button(
                onClick = if (recording) onStop else onStart,
                Modifier.fillMaxWidth().height(59.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (recording) Color(0xFFB5223A) else Red,
                    contentColor = Color.White
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 8.dp, pressedElevation = 1.dp)
            ) {
                RecordGlyph(Modifier.size(17.dp), recording, Color.White)
                Spacer(Modifier.width(11.dp))
                Text(if (recording) "Finalizar gravação" else "Iniciar gravação", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onGallery,
                Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(17.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF353947)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFE5E6EC))
            ) {
                Text("Abrir vídeos da galeria", fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(12.dp))
            Text("SALVO EM  •  FILMES / DEV SCREEN RECORDER", color = Color(0xFF777D8D), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun InfoTile(modifier: Modifier, label: String, value: String, detail: String) {
    Card(
        modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xAA171A24)),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF292D3A))
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Text(label, color = Muted, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(value, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(detail, color = Color(0xFF777D8D), style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun RecordGlyph(modifier: Modifier, recording: Boolean, tint: Color = Red) {
    Canvas(modifier) {
        if (recording) {
            drawRoundRect(tint, topLeft = androidx.compose.ui.geometry.Offset(size.width * .23f, size.height * .23f), size = androidx.compose.ui.geometry.Size(size.width * .54f, size.height * .54f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.width * .08f))
        } else {
            drawCircle(tint, radius = size.minDimension * .34f)
        }
    }
}
