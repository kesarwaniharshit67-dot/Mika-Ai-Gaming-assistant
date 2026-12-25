package com.mika.ai.os

import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mika.ai.core.uipcb.HapticPattern
import com.mika.ai.core.uipcb.SciFiSfx
import com.mika.ai.core.uipcb.SciFiSfxEngine
import kotlinx.coroutines.delay

/**
 * Mora-Inspired Energy Replenishment Charging Pod Screen.
 */
class EnergyChargingPodActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SciFiSfxEngine.play(this, SciFiSfx.CHARGE_CHIME, HapticPattern.DOUBLE_TAP)
        val userName = PrefsStore.getUserName(this)
        val aiName = PrefsStore.getAiName(this)

        setContent {
            var pct by remember { mutableIntStateOf(readBatteryPct()) }
            var tempC by remember { mutableFloatStateOf(readBatteryTemp()) }
            LaunchedEffect(Unit) {
                while (true) {
                    pct = readBatteryPct()
                    tempC = readBatteryTemp()
                    delay(3000L)
                }
            }
            val inf = rememberInfiniteTransition(label = "pod")
            val pulse by inf.animateFloat(0.88f, 1.06f, infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Reverse), label = "pulse")

            Box(
                modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF030712), Color(0xFF0A1936), Color(0xFF030712)))).padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("⚡ ENERGY REPLENISHMENT POD", color = Color(0xFF00F0FF), fontSize = 14.sp, fontWeight = FontWeight.Black, letterSpacing = 1.5.sp)
                    Box(modifier = Modifier.size(180.dp), contentAlignment = Alignment.Center) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawCircle(Color(0x3300F0FF), radius = size.minDimension * 0.44f * pulse, style = Stroke(width = 8f))
                            drawArc(Color(0xFF4ADE80), startAngle = -90f, sweepAngle = (pct / 100f) * 360f, useCenter = false, style = Stroke(width = 14f))
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("$pct%", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Black)
                            Text("${"%.1f".format(tempC)}°C • CHARGING", color = Color(0xFF4ADE80), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text("$aiName: $userName, reactor recharge ho raha hai! Full hone par alert kar dungi.", color = Color(0xFFCBD5E1), fontSize = 12.sp)
                    Button(
                        onClick = { finish() },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00F0FF), contentColor = Color(0xFF040814))
                    ) { Text("EXIT POD", fontWeight = FontWeight.Black) }
                }
            }
        }
    }

    private fun readBatteryPct(): Int {
        val i = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, 80) ?: 80
        val scale = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        return ((level * 100f) / scale.coerceAtLeast(1)).toInt()
    }

    private fun readBatteryTemp(): Float {
        val i = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        return (i?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 330) ?: 330) / 10f
    }
}

/**
 * Mika Awakening — Full-Screen 3D Interactive Alarm Clock.
 */
class MikaAwakeningAlarmActivity : ComponentActivity() {
    private var voice: MikaVoice? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val userName = PrefsStore.getUserName(this)
        val aiName = PrefsStore.getAiName(this)
        SciFiSfxEngine.play(this, SciFiSfx.IGNITION, HapticPattern.ALERT)
        voice = MikaVoice(this).apply {
            speak("Good morning $userName! Uth jao, $aiName tumhe jaga rahi hai! Aaj ka din awesome banate hain!")
        }

        setContent {
            Box(
                modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0B061E), Color(0xFF1A103D), Color(0xFF050814)))).padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier.clip(RoundedCornerShape(22.dp)).background(Color(0xCC0A1228)).border(1.5.dp, Color(0xFFF472B6), RoundedCornerShape(22.dp)).padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("⏰ MIKA AWAKENING ALARM", color = Color(0xFFF472B6), fontSize = 14.sp, fontWeight = FontWeight.Black, letterSpacing = 1.4.sp)
                    Text("Good Morning, $userName!", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black)
                    Text("$aiName is ready with your daily brief & focus schedule.", color = Color(0xFFCBD5E1), fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = { finish() },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00F0FF), contentColor = Color(0xFF040814))
                        ) { Text("I'M AWAKE!", fontWeight = FontWeight.Black) }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        voice?.shutdown()
        super.onDestroy()
    }
}
