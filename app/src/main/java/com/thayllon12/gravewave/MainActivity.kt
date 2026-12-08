package com.thayllon12.gravewave

import android.app.Activity
import android.content.*
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.MediaMetadata
import android.media.session.MediaSessionManager
import android.media.audiofx.Equalizer
import android.media.session.PlaybackState
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.*
import kotlin.math.roundToInt

class MainActivity : Activity() {
    private val bg = Color.rgb(7,10,12)
    private val panel = Color.rgb(17,23,25)
    private val lime = Color.rgb(190,255,91)
    private val white = Color.rgb(242,247,242)
    private val muted = Color.rgb(132,148,148)
    private val handler = Handler(Looper.getMainLooper())
    private var equalizer: Equalizer? = null
    private var eqEnabled = false
    private var receiverOn = false
    private var lastTrackKey = ""
    private lateinit var title: TextView
    private lateinit var artist: TextView
    private lateinit var source: TextView
    private lateinit var status: TextView
    private lateinit var accessButton: TextView
    private lateinit var art: ImageView
    private lateinit var eqStatus: TextView
    private lateinit var power: TextView
    private lateinit var wave: WaveView
    private val sliders = mutableListOf<SeekBar>()

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) { refreshTrack() }
    }
    private val ticker = object : Runnable {
        override fun run() { refreshTrack(); handler.postDelayed(this, 1000) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        buildUi()
        initEqualizer()
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter(MediaListenerService.ACTION_MEDIA_CHANGED)
        if (android.os.Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        else @Suppress("DEPRECATION") registerReceiver(receiver, filter)
        receiverOn = true
        handler.post(ticker)
    }

    override fun onStop() {
        handler.removeCallbacks(ticker)
        if (receiverOn) { unregisterReceiver(receiver); receiverOn = false }
        super.onStop()
    }

    private fun buildUi() {
        val scroll = ScrollView(this).apply { setBackgroundColor(bg); isFillViewport = true }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(28))
        }
        scroll.addView(root)
        val header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        header.addView(ImageView(this).apply { setImageResource(R.drawable.ic_wave) }, LinearLayout.LayoutParams(dp(44), dp(44)))
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(10),0,0,0) }
        brand.addView(txt("GRAVEWAVE",15f,lime,true))
        brand.addView(txt("AUDIO EXPERIENCE",9f,muted,true))
        header.addView(brand, LinearLayout.LayoutParams(0,-2,1f))
        header.addView(pill("● LIVE",lime,Color.rgb(27,43,21)))
        root.addView(header)

        val hero = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0,dp(28),0,dp(18)) }
        hero.addView(txt("SINTA CADA",12f,muted,true))
        hero.addView(txt("BATIDA.",42f,white,true))
        hero.addView(txt("Seu áudio, sob seu controle.",14f,muted,false))
        root.addView(hero)

        val music = card()
        val line = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        line.addView(txt("TOCANDO AGORA",10f,lime,true), LinearLayout.LayoutParams(0,-2,1f))
        status = txt("PROCURANDO PLAYER",9f,muted,true)
        line.addView(status)
        music.addView(line)
        val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0,dp(15),0,dp(8)) }
        art = ImageView(this).apply {
            setImageResource(R.drawable.ic_music)
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = rounded(Color.rgb(26,35,37),16)
            clipToOutline = true
            setPadding(dp(12),dp(12),dp(12),dp(12))
        }
        row.addView(art,LinearLayout.LayoutParams(dp(68),dp(68)))
        val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(13),0,0,0) }
        title = txt("Nenhuma música detectada",16f,white,true)
        artist = txt("Abra Spotify, YouTube Music ou outro player",11f,muted,false)
        source = txt("AGUARDANDO SESSÃO DE MÍDIA",9f,muted,true)
        info.addView(title)
        info.addView(artist,LinearLayout.LayoutParams(-1,-2).apply { topMargin=dp(5) })
        info.addView(source,LinearLayout.LayoutParams(-1,-2).apply { topMargin=dp(8) })
        row.addView(info,LinearLayout.LayoutParams(0,-2,1f))
        music.addView(row)
        wave = WaveView(this)
        music.addView(wave,LinearLayout.LayoutParams(-1,dp(42)))
        accessButton = action("ATIVAR DETECÇÃO DE MÚSICA",true)
        accessButton.setOnClickListener { openAccessSettings() }
        music.addView(accessButton,LinearLayout.LayoutParams(-1,dp(46)).apply { topMargin=dp(13) })
        root.addView(music)

        val eqHead = LinearLayout(this).apply { gravity=Gravity.CENTER_VERTICAL; setPadding(0,dp(25),0,dp(12)) }
        val eqTitles = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        eqTitles.addView(txt("EQUALIZADOR",12f,lime,true))
        eqTitles.addView(txt("AJUSTE FINO DE FREQUÊNCIA",9f,muted,true))
        eqHead.addView(eqTitles,LinearLayout.LayoutParams(0,-2,1f))
        power = pill("OFF",muted,panel)
        power.setOnClickListener { toggleEqualizer() }
        eqHead.addView(power)
        root.addView(eqHead)

        val eqCard = card()
        eqStatus = txt("Verificando compatibilidade do dispositivo…",10f,muted,false)
        eqCard.addView(eqStatus)
        val names = listOf("SUB BASS","BASS","MID","PRESENCE","TREBLE")
        names.forEachIndexed { index, name ->
            val band = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(0,dp(12),0,dp(3)) }
            val labels = LinearLayout(this).apply { gravity=Gravity.CENTER_VERTICAL }
            labels.addView(txt(name,10f,white,true),LinearLayout.LayoutParams(0,-2,1f))
            val value = txt("0 dB",10f,lime,true).apply { gravity=Gravity.END }
            labels.addView(value,LinearLayout.LayoutParams(dp(52),-2))
            band.addView(labels)
            val seek = SeekBar(this).apply {
                max=100; progress=50
                progressTintList=android.content.res.ColorStateList.valueOf(lime)
                thumbTintList=android.content.res.ColorStateList.valueOf(lime)
                progressBackgroundTintList=android.content.res.ColorStateList.valueOf(Color.rgb(54,66,64))
            }
            seek.setOnSeekBarChangeListener(object: SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar?, p: Int, fromUser: Boolean) {
                    val db=((p-50)*0.24f).roundToInt()
                    value.text=(if(db>0) "+" else "")+"$db dB"
                    if(fromUser) setBand(index,p)
                }
                override fun onStartTrackingTouch(bar: SeekBar?) {}
                override fun onStopTrackingTouch(bar: SeekBar?) {}
            })
            sliders.add(seek); band.addView(seek); eqCard.addView(band)
        }
        root.addView(eqCard)
        root.addView(txt("PRESETS",10f,muted,true).apply { setPadding(dp(2),dp(22),0,dp(10)) })
        val presetRow = LinearLayout(this)
        listOf("FLAT","BASS+","VOCAL","BRIGHT").forEach { preset ->
            val b=action(preset,false)
            b.setOnClickListener { applyPreset(preset) }
            presetRow.addView(b,LinearLayout.LayoutParams(0,dp(44),1f).apply { marginEnd=dp(7) })
        }
        root.addView(presetRow)
        root.addView(txt("GRAVEWAVE  •  FEITO PARA OUVIR MAIS.",9f,muted,true).apply { gravity=Gravity.CENTER; setPadding(0,dp(25),0,0) })
        setContentView(scroll)
    }

    private fun refreshTrack() {
        if (!::title.isInitialized) return
        if (!hasAccess()) {
            status.text="ACESSO NECESSÁRIO"
            title.text="Ative a detecção de música"
            artist.text="Permita o acesso às sessões de mídia do Android."
            source.text="PROCESSAMENTO LOCAL NO APARELHO"
            accessButton.text="ATIVAR ACESSO DE MÍDIA  →"
            wave.setPlaying(false)
            return
        }
        try {
            val manager=getSystemService(MediaSessionManager::class.java)
            val controllers=manager.getActiveSessions(ComponentName(this,MediaListenerService::class.java))
            val player=controllers.firstOrNull { it.playbackState?.state==PlaybackState.STATE_PLAYING }
                ?: controllers.firstOrNull()
            if(player==null) {
                status.text="CONECTADO • SEM ÁUDIO"
                title.text="Nada tocando agora"
                artist.text="Quando uma música começar, ela aparece aqui."
                source.text="DETECÇÃO ATIVA"
                art.setImageResource(R.drawable.ic_music)
                wave.setPlaying(false)
                return
            }
            val metadata=player.metadata
            val song=metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() } ?: "Faixa sem título"
            val singer=metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_AUTHOR) ?: "Artista desconhecido"
            val playing=player.playbackState?.state==PlaybackState.STATE_PLAYING
            val appName=try {
                val app=packageManager.getApplicationInfo(player.packageName,0)
                packageManager.getApplicationLabel(app).toString()
            } catch(_:Exception) { player.packageName }
            title.text=song
            artist.text=singer
            source.text=appName.uppercase()
            status.text=if(playing) "● REPRODUZINDO" else "PAUSADO"
            status.setTextColor(if(playing) lime else muted)
            wave.setPlaying(playing)
            val key="$song|$singer|$appName"
            if(key!=lastTrackKey) {
                lastTrackKey=key
                val bitmap: Bitmap?=try {
                    metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                        ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
                        ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
                } catch(_:Exception) { null }
                if(bitmap!=null) { art.setPadding(0,0,0,0); art.setImageBitmap(bitmap) }
                else { art.setPadding(dp(12),dp(12),dp(12),dp(12)); art.setImageResource(R.drawable.ic_music) }
            }
        } catch(_:SecurityException) {
            status.text="ACESSO BLOQUEADO"
            title.text="Permissão de mídia necessária"
            artist.text="Ative o acesso especial nas configurações."
        } catch(_:Exception) { status.text="AGUARDANDO PLAYER" }
    }

    private fun hasAccess(): Boolean {
        val list=Settings.Secure.getString(contentResolver,"enabled_notification_listeners") ?: return false
        return list.split(':').any { it.contains(packageName) }
    }

    private fun openAccessSettings() {
        try { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        catch(_:Exception) { Toast.makeText(this,"Abra Configurações > Acesso às notificações.",Toast.LENGTH_LONG).show() }
    }

    private fun initEqualizer() {
        try {
            val eq=Equalizer(0,0)
            equalizer=eq
            eqEnabled=eq.enabled
            eqStatus.text="Efeito de áudio disponível • "+eq.numberOfBands+" bandas"
            eqStatus.setTextColor(lime)
            power.text=if(eqEnabled) "ON" else "OFF"
            power.setTextColor(if(eqEnabled) lime else muted)
            syncBands()
        } catch(_:Exception) {
            eqStatus.text="Este aparelho não disponibiliza equalizador global para apps externos. A detecção de música funciona normalmente."
            eqStatus.setTextColor(Color.rgb(255,190,112))
            power.text="INDISPONÍVEL"
            power.isEnabled=false
            sliders.forEach { it.isEnabled=false }
        }
    }

    private fun syncBands() {
        val eq=equalizer ?: return
        val range=eq.bandLevelRange
        sliders.forEachIndexed { i, seek ->
            if(i<eq.numberOfBands.toInt()) {
                val level=eq.getBandLevel(i.toShort()).toInt()
                seek.progress=(((level-range[0])*100f)/(range[1]-range[0])).roundToInt().coerceIn(0,100)
            } else seek.isEnabled=false
        }
    }

    private fun setBand(index:Int, progress:Int) {
        val eq=equalizer ?: return
        if(!eqEnabled || index>=eq.numberOfBands.toInt()) return
        try {
            val range=eq.bandLevelRange
            eq.setBandLevel(index.toShort(),(range[0]+(range[1]-range[0])*progress/100f).roundToInt().toShort())
        } catch(_:Exception) {}
    }

    private fun applyPreset(name:String) {
        val eq=equalizer ?: return
        val values=when(name) {
            "BASS+" -> listOf(900,650,180,-120,250)
            "VOCAL" -> listOf(-250,-100,550,650,220)
            "BRIGHT" -> listOf(-150,0,120,520,850)
            else -> listOf(0,0,0,0,0)
        }
        try {
            val range=eq.bandLevelRange
            for(i in 0 until eq.numberOfBands.toInt()) {
                val v=values.getOrElse(i){0}.coerceIn(range[0].toInt(),range[1].toInt())
                eq.setBandLevel(i.toShort(),v.toShort())
            }
            if(!eqEnabled) { eq.enabled=true; eqEnabled=true }
            power.text="ON"; power.setTextColor(lime); syncBands()
            Toast.makeText(this,"Perfil $name aplicado",Toast.LENGTH_SHORT).show()
        } catch(_:Exception) { Toast.makeText(this,"Não foi possível aplicar o perfil.",Toast.LENGTH_SHORT).show() }
    }

    private fun toggleEqualizer() {
        val eq=equalizer ?: return
        try {
            eqEnabled=!eqEnabled; eq.enabled=eqEnabled
            power.text=if(eqEnabled) "ON" else "OFF"
            power.setTextColor(if(eqEnabled) lime else muted)
        } catch(_:Exception) { Toast.makeText(this,"O sistema recusou a alteração.",Toast.LENGTH_SHORT).show() }
    }

    private fun card()=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(17),dp(17),dp(17),dp(17)); background=rounded(panel,22) }
    private fun txt(value:String,size:Float,color:Int,bold:Boolean)=TextView(this).apply {
        text=value; textSize=size; setTextColor(color)
        if(bold) typeface=Typeface.create("sans-serif",Typeface.BOLD)
        letterSpacing=if(bold) 0.045f else 0f
    }
    private fun pill(value:String,color:Int,fill:Int)=TextView(this).apply {
        text=value; textSize=9f; typeface=Typeface.DEFAULT_BOLD; setTextColor(color); gravity=Gravity.CENTER
        setPadding(dp(13),dp(8),dp(13),dp(8)); background=rounded(fill,50)
    }
    private fun action(value:String,primary:Boolean)=TextView(this).apply {
        text=value; textSize=10f; typeface=Typeface.DEFAULT_BOLD; gravity=Gravity.CENTER
        setTextColor(if(primary) bg else white); background=rounded(if(primary) lime else Color.rgb(23,31,33),13)
        setPadding(dp(5),0,dp(5),0)
    }
    private fun rounded(color:Int,radius:Int)=GradientDrawable().apply { setColor(color); cornerRadius=dp(radius).toFloat() }
    private fun dp(value:Int)=(value*resources.displayMetrics.density).roundToInt()

    override fun onDestroy() {
        try { equalizer?.release() } catch(_:Exception) {}
        equalizer=null
        super.onDestroy()
    }

    private inner class WaveView(context:Context): View(context) {
        private val paint=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color=lime; strokeWidth=dp(3).toFloat(); strokeCap=android.graphics.Paint.Cap.ROUND
        }
        private var active=false
        private var phase=0f
        fun setPlaying(value:Boolean) { active=value; invalidate() }
        override fun onDraw(canvas:android.graphics.Canvas) {
            super.onDraw(canvas)
            val count=42
            val step=width.toFloat()/(count+1)
            for(i in 0 until count) {
                val amplitude=if(active) kotlin.math.abs(kotlin.math.sin(i*0.55f+phase)) else 0.12f
                val h=height*(if(active) 0.25f+amplitude*0.75f else 0.18f)
                val x=step*(i+1)
                canvas.drawLine(x,(height-h)/2f,x,(height+h)/2f,paint)
            }
            if(active) { phase+=0.24f; postInvalidateDelayed(45) }
        }
    }
}
