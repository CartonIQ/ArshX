package com.arshx.assistant.engine

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager

sealed interface Verdict {
    data object Ok : Verdict
    data class Warn(val message: String) : Verdict
    data class Block(val message: String) : Verdict
}

/** Protects the phone: reads temperature and battery before and during generation. */
class Guard(private val ctx: Context) {
    private val pm = ctx.getSystemService(PowerManager::class.java)

    /** 0 normal, 1 light, 2 moderate, 3 severe, 4 critical, and so on. Always 0 below Android 10. */
    fun thermal(): Int = if (Build.VERSION.SDK_INT >= 29) pm?.currentThermalStatus ?: 0 else 0

    private fun battery(): Pair<Int, Boolean> {
        val i = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return -1 to true
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val charging = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        return (if (level < 0 || scale <= 0) -1 else level * 100 / scale) to charging
    }

    fun check(): Verdict {
        val t = thermal()
        val (level, charging) = battery()
        return when {
            t >= 3 -> Verdict.Block("Your phone is too hot. Let it cool down for a few minutes, then try again.")
            level in 0..5 && !charging -> Verdict.Block("Battery is almost empty. Plug in your phone to keep chatting.")
            t == 2 -> Verdict.Warn("Your phone is warm, so ArshX is running slower to protect it.")
            level in 0..15 && !charging -> Verdict.Warn("Battery is low. Replies use a lot of power.")
            else -> Verdict.Ok
        }
    }
}
