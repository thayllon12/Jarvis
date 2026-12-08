package com.thayllon12.gravewave

import android.app.Activity
import android.media.audiofx.Equalizer
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import kotlin.math.roundToInt

class MainActivity : Activity() {
    private var equalizer: Equalizer? = null
    private var enabled = true
    private val accent = Color.rgb(185, 243, 107)
    private val background = Color.rgb(9, 11, 13)
    private val panel = Color.rgb(19, 23, 26)
    private val muted = Color.rgb(139, 149, 153)
    private val bandRows = mutableListOf<SeekBar>()
    private lateinit var powerButton: Button
    private lateinit var stateLabel: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = background
        window.navigationBarColor = background
        buildInterface()
        connectEqualizer()
    }

    private fun buildInterface() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(24), dp(22), dp(18))
            setBackgroundColor(background)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brand = TextView(this).apply {
            text = "GRAVEWAVE"
            textSize = 13f
            letterSpacing = 0.22f
            setTextColor(accent)
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
        }
        header.addView(brand, LinearLayout.LayoutParams(0, dp(34), 1f))
        powerButton = Button(this).apply {
            text = "ON"
            textSize = 11f
            isAllCaps = false
            setTextColor(background)
            background = rounded(accent, 100)
            setPadding(dp(18), 0, dp(18), 0)
            setOnClickListener { togglePower() }
        }
        header.addView(powerButton, LinearLayout.LayoutParams(dp(68), dp(38)))
        root.addView(header)

        val title = TextView(this).apply {
            text = "Seu som.\nDo seu jeito."
            textSize = 34f
            setLineSpacing(dp(1).toFloat(), 1f)
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            setPadding(0, dp(28), 0, dp(5))
        }
        root.addView(title)

        stateLabel = TextView(this).apply {
            text = "PREPARANDO MOTOR DE ÁUDIO"
            textSize = 10f
            letterSpacing = 0.12f
            setTextColor(muted)
        }
        root.addView(stateLabel)

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(18))
            background = rounded(panel, 24)
        }
        val cardHeader = TextView(this).apply {
            text = "EQUALIZADOR"
            textSize = 11f
            letterSpacing = 0.16f
            setTextColor(accent)
            typeface = Typeface.DEFAULT_BOLD
        }
        card.addView(cardHeader)
        val bands = listOf("SUB", "GRAVES", "MÉDIOS", "PRESENÇA", "AGUDOS")
        bands.forEachIndexed { index, name ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, dp(15), 0, dp(3))
            }
            val labels = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val label = TextView(this).apply {
                text = name
                textSize = 10f
                letterSpacing = 0.08f
                setTextColor(Color.WHITE)
                typeface = Typeface.DEFAULT_BOLD
            }
            val value = TextView(this).apply {
                text = "0 dB"
                textSize = 10f
                setTextColor(accent)
                gravity = Gravity.END
            }
            labels.addView(label, LinearLayout.LayoutParams(0, dp(20), 1f))
            labels.addView(value, LinearLayout.LayoutParams(dp(54), dp(20)))
            row.addView(labels)
            val seek = SeekBar(this).apply {
                max = 100
                progress = 50
                progressTintList = android.content.res.ColorStateList.valueOf(accent)
                thumbTintList = android.content.res.ColorStateList.valueOf(accent)
                progressBackgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(57, 65, 66))
            }
            seek.tag = value
            seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val db = ((progress - 50) * 0.3f).roundToInt()
                    value.text = if (db > 0) "+$db dB" else "$db dB"
                    if (fromUser) setBandFromSlider(index, progress)
                }
                override fun onStartTrackingTouch(bar: SeekBar?) {}
                override fun onStopTrackingTouch(bar: SeekBar?) {}
            })
            bandRows.add(seek)
            row.addView(seek)
            card.addView(row)
        }
        root.addView(card, LinearLayout.LayoutParams(-1, 0, 1f).apply {
            topMargin = dp(22)
        })

        val presetsTitle = TextView(this).apply {
            text = "PERFIS RÁPIDOS"
            textSize = 10f
            letterSpacing = 0.15f
            setTextColor(muted)
            setPadding(dp(2), dp(20), 0, dp(10))
        }
        root.addView(presetsTitle)

        val presetRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        listOf("FLAT", "BASS", "VOCAL", "TREBLE").forEach { preset ->
            val button = Button(this).apply {
                text = preset
                textSize = 9f
                isAllCaps = false
                setTextColor(Color.WHITE)
                background = rounded(Color.rgb(30, 36, 38), 14)
                setPadding(dp(4), 0, dp(4), 0)
                setOnClickListener { applyProfile(preset) }
            }
            presetRow.addView(button, LinearLayout.LayoutParams(0, dp(44), 1f).apply {
                marginEnd = dp(6)
            })
        }
        root.addView(presetRow)

        val footer = TextView(this).apply {
            text = "GRAVEWAVE  •  AUDIO ENGINE"
            textSize = 9f
            letterSpacing = 0.12f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(86, 96, 99))
            setPadding(0, dp(18), 0, 0)
        }
        root.addView(footer)
        setContentView(root)
    }

    private fun connectEqualizer() {
        try {
            equalizer = Equalizer(0, 0).also {
                it.enabled = true
                enabled = true
            }
            stateLabel.text = "MOTOR DE ÁUDIO CONECTADO"
            stateLabel.setTextColor(accent)
            syncBands()
        } catch (error: Exception) {
            stateLabel.text = "EFEITO GLOBAL NÃO DISPONÍVEL NESTE DISPOSITIVO"
            stateLabel.setTextColor(Color.rgb(255, 174, 94))
            Toast.makeText(this, "O Android ou fabricante não liberou o equalizador global.", Toast.LENGTH_LONG).show()
            powerButton.isEnabled = false
            bandRows.forEach { it.isEnabled = false }
        }
    }

    private fun syncBands() {
        val eq = equalizer ?: return
        val range = eq.bandLevelRange
        bandRows.forEachIndexed { index, seek ->
            if (index < eq.numberOfBands.toInt()) {
                val level = eq.getBandLevel(index.toShort()).toInt()
                val progress = (((level - range[0]) * 100f) / (range[1] - range[0])).roundToInt()
                seek.progress = progress.coerceIn(0, 100)
            }
        }
    }

    private fun setBandFromSlider(index: Int, progress: Int) {
        val eq = equalizer ?: return
        if (!enabled || index >= eq.numberOfBands) return
        try {
            val range = eq.bandLevelRange
            val level = (range[0] + (range[1] - range[0]) * progress / 100f).roundToInt()
            eq.setBandLevel(index.toShort(), level.toShort())
        } catch (_: Exception) {
        }
    }

    private fun applyProfile(profile: String) {
        val eq = equalizer ?: return
        if (!enabled) togglePower()
        val values = when (profile) {
            "BASS" -> listOf(900, 650, 150, -100, 250)
            "VOCAL" -> listOf(-250, -100, 550, 650, 200)
            "TREBLE" -> listOf(-150, 0, 100, 500, 850)
            else -> listOf(0, 0, 0, 0, 0)
        }
        val range = eq.bandLevelRange
        for (i in 0 until eq.numberOfBands.toInt()) {
            val value = values.getOrElse(i) { 0 }.coerceIn(range[0].toInt(), range[1].toInt())
            try {
                eq.setBandLevel(i.toShort(), value.toShort())
            } catch (_: Exception) {
            }
        }
        syncBands()
        Toast.makeText(this, "Perfil $profile aplicado", Toast.LENGTH_SHORT).show()
    }

    private fun togglePower() {
        val eq = equalizer ?: return
        enabled = !enabled
        try {
            eq.enabled = enabled
            powerButton.text = if (enabled) "ON" else "OFF"
            powerButton.setTextColor(if (enabled) background else Color.WHITE)
            powerButton.background = rounded(if (enabled) accent else Color.rgb(58, 65, 68), 100)
            stateLabel.text = if (enabled) "MOTOR DE ÁUDIO ATIVO" else "EQUALIZADOR DESATIVADO"
            stateLabel.setTextColor(if (enabled) accent else muted)
        } catch (_: Exception) {
        }
    }

    private fun rounded(color: Int, radius: Int): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()

    override fun onDestroy() {
        try {
            equalizer?.release()
        } catch (_: Exception) {
        }
        equalizer = null
        super.onDestroy()
    }
}
