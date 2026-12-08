package com.thayllon12.gravewave

import android.media.audiofx.*
import android.os.Bundle
import android.content.Intent
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlin.math.sin

private val Bg=Color(0xFF090910)
private val Panel=Color(0xFF151522)
private val Purple=Color(0xFFB66CFF)
private val Cyan=Color(0xFF63E6E2)
private val presets=linkedMapOf(
 "Flat" to listOf(0,0,0,0,0,0,0,0,0,0),
 "Phonk" to listOf(7,6,3,0,-2,1,4,6,7,5),
 "Funk" to listOf(6,5,2,0,-1,1,3,5,5,3),
 "Trap" to listOf(6,4,1,-2,-1,2,4,5,6,5),
 "Hip-Hop" to listOf(5,4,2,0,-1,1,3,4,4,3),
 "Rock" to listOf(4,3,1,-1,2,3,4,3,2,2)
)
class MainActivity:ComponentActivity(){
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);setContent{
  GraveWaveApp { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
 }}
}
@Composable fun GraveWaveApp(onSettings:()->Unit){
 var enabled by remember{mutableStateOf(false)}
 var bass by remember{mutableFloatStateOf(.55f)}
 var space by remember{mutableFloatStateOf(.25f)}
 var selected by remember{mutableStateOf("Phonk")}
 var levels by remember{mutableStateOf(presets.getValue("Phonk").map{it.toFloat()})}
 var status by remember{mutableStateOf("Pronto para configurar")}
 val engine=remember{AudioEngine()}
 DisposableEffect(Unit){onDispose{engine.release()}}
 fun apply(){status=if(engine.apply(enabled,levels,bass,space)) "Efeitos aplicados à sessão de áudio do sistema" else "Efeitos indisponíveis neste dispositivo"}
 MaterialTheme(colorScheme=darkColorScheme(background=Bg,surface=Panel,primary=Purple,secondary=Cyan,onBackground=Color.White,onSurface=Color.White)){
  Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF171125),Bg,Bg))).statusBarsPadding().navigationBarsPadding().padding(horizontal=20.dp)){
   Row(Modifier.fillMaxWidth().padding(top=16.dp),verticalAlignment=Alignment.CenterVertically){
    Box(Modifier.size(44.dp).clip(RoundedCornerShape(15.dp)).background(Brush.linearGradient(listOf(Purple,Color(0xFF5C42B8)))),contentAlignment=Alignment.Center){Icon(Icons.Default.GraphicEq,null,tint=Color.White)}
    Spacer(Modifier.width(12.dp));Column(Modifier.weight(1f)){Text("GRAVEWAVE",fontSize=19.sp,fontWeight=FontWeight.Black,letterSpacing=2.sp);Text("AUDIO CONTROL",fontSize=10.sp,color=Cyan,letterSpacing=2.sp)}
    Icon(Icons.Default.Settings,null,tint=Color.LightGray)
   }
   Spacer(Modifier.height(24.dp))
   Card(colors=CardDefaults.cardColors(containerColor=Panel),shape=RoundedCornerShape(24.dp)){Column(Modifier.fillMaxWidth().padding(18.dp)){
    Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("SOM DO SISTEMA",color=Color.Gray,fontSize=10.sp,letterSpacing=1.5.sp);Text(if(enabled)"GraveWave ativo" else "Seu áudio, do seu jeito",fontSize=19.sp,fontWeight=FontWeight.Bold)}
     Switch(checked=enabled,onCheckedChange={enabled=it;apply()})}
    Spacer(Modifier.height(12.dp));Spectrum();Text(status,color=if(status.startsWith("Efeitos aplicados"))Cyan else Color.Gray,fontSize=11.sp)
   }}
   Spacer(Modifier.height(22.dp));Text("PRESETS",fontWeight=FontWeight.Bold,letterSpacing=1.5.sp,color=Color.White)
   Spacer(Modifier.height(12.dp))
   LazyRow(horizontalArrangement=Arrangement.spacedBy(9.dp)){items(presets.keys.toList()){name->
    FilterChip(selected=selected==name,onClick={selected=name;levels=presets.getValue(name).map{it.toFloat()};apply()},label={Text(name)},colors=FilterChipDefaults.filterChipColors(selectedContainerColor=Purple.copy(alpha=.25f),selectedLabelColor=Color.White))
   }}
   Spacer(Modifier.height(18.dp))
   Card(colors=CardDefaults.cardColors(containerColor=Panel),shape=RoundedCornerShape(24.dp)){Column(Modifier.fillMaxWidth().padding(18.dp)){
    Row(verticalAlignment=Alignment.CenterVertically){Text("Equalizador",fontSize=18.sp,fontWeight=FontWeight.Bold);Spacer(Modifier.weight(1f));Text("10 BANDAS",color=Cyan,fontSize=10.sp,letterSpacing=1.sp)}
    Spacer(Modifier.height(12.dp));val labels=listOf("31","62","125","250","500","1k","2k","4k","8k","16k")
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(3.dp)){levels.forEachIndexed{i,v->
     Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally){
      Text(if(v>0)"+${v.toInt()}" else v.toInt().toString(),fontSize=9.sp,color=Cyan)
      Slider(value=v,onValueChange={n->levels=levels.toMutableList().also{it[i]=n};selected="Personalizado";apply()},valueRange=-12f..12f,modifier=Modifier.height(150.dp).width(32.dp),colors=SliderDefaults.colors(thumbColor=Purple,activeTrackColor=Purple,inactiveTrackColor=Color(0xFF454052)))
      Text(labels[i],fontSize=8.sp,color=Color.Gray)
     }
    }}
   }}
   Spacer(Modifier.height(14.dp))
   Card(colors=CardDefaults.cardColors(containerColor=Panel),shape=RoundedCornerShape(22.dp)){Column(Modifier.padding(horizontal=18.dp,vertical=14.dp)){
    ControlSlider("Bass Boost",bass,{bass=it;apply()},"Graves mais presentes")
    Spacer(Modifier.height(8.dp));ControlSlider("Virtualizer",space,{space=it;apply()},"Sensação de espaço estéreo")
   }}
   Spacer(Modifier.weight(1f))
   OutlinedButton(onClick=onSettings,modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.outlinedButtonColors(contentColor=Cyan),shape=RoundedCornerShape(14.dp)){Text("CONFIGURAR DETECÇÃO DE MÚSICA")}
   Text("A compatibilidade depende do Android e do fabricante. Alguns aparelhos bloqueiam efeitos globais.",color=Color.Gray,fontSize=10.sp,lineHeight=14.sp,modifier=Modifier.padding(top=9.dp,bottom=14.dp))
  }
 }
}
@Composable private fun ControlSlider(title:String,value:Float,onChange:(Float)->Unit,subtitle:String){
 Column{Row(verticalAlignment=Alignment.CenterVertically){Text(title,fontWeight=FontWeight.SemiBold,modifier=Modifier.weight(1f));Text("${(value*100).toInt()}%",color=Cyan,fontSize=12.sp)}
 Text(subtitle,color=Color.Gray,fontSize=10.sp);Slider(value=value,onValueChange=onChange,colors=SliderDefaults.colors(thumbColor=Purple,activeTrackColor=Purple))}
}
@Composable private fun Spectrum(){
 val t=rememberInfiniteTransition(label="spectrum")
 val phase by t.animateFloat(0f,6.28f,infiniteRepeatable(tween(1300,easing=LinearEasing)),label="phase")
 Canvas(Modifier.fillMaxWidth().height(54.dp)){val count=44;val gap=4.dp.toPx();val bar=(size.width-gap*(count-1))/count
  repeat(count){i->val wave=(sin(phase+i*.43f)+1f)/2f;val h=size.height*(.18f+wave*.78f)
   drawRoundRect(brush=Brush.verticalGradient(listOf(Cyan,Purple)),topLeft=androidx.compose.ui.geometry.Offset(i*(bar+gap),size.height-h),size=androidx.compose.ui.geometry.Size(bar,h),cornerRadius=androidx.compose.ui.geometry.CornerRadius(bar))
  }
 }
}
private class AudioEngine{
 private var eq:Equalizer?=null
 private var bass: BassBoost?=null
 private var virtualizer:Virtualizer?=null
 fun apply(on:Boolean,levels:List<Float>,bassValue:Float,space:Float):Boolean=try{
  if(eq==null)eq=Equalizer(0,0);if(bass==null)bass=BassBoost(0,0);if(virtualizer==null)virtualizer=Virtualizer(0,0)
  val e=eq!!;e.enabled=on
  if(e.numberOfBands>0){val range=e.bandLevelRange;for(i in 0 until minOf(e.numberOfBands.toInt(),levels.size)){
   val scaled=(levels[i]/12f*range[1]).toInt().coerceIn(range[0].toInt(),range[1].toInt());e.setBandLevel(i.toShort(),scaled.toShort())
  }}
  bass!!.setStrength((bassValue*1000).toInt().toShort());bass!!.enabled=on
  virtualizer!!.setStrength((space*1000).toInt().toShort());virtualizer!!.enabled=on
  true
 }catch(_:Exception){false}
 fun release(){try{eq?.release()}catch(_:Exception){};try{bass?.release()}catch(_:Exception){};try{virtualizer?.release()}catch(_:Exception){};eq=null;bass=null;virtualizer=null}
}