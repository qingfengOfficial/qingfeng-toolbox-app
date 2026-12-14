package com.toolbox.allinone.clock

import android.app.Activity
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.toolbox.allinone.data.repository.AlarmRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancel
import java.util.Locale
import com.toolbox.allinone.ui.theme.QfButton as Button

class AlarmAlertActivity : Activity() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var alarmId: Long = -1L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        alarmId = intent.getLongExtra("alarm_id", -1L)
        window.addFlags(
            android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
        )
        buildUi()
        vibrate()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(36, 48, 36, 48)
            setBackgroundColor(Color.rgb(14, 18, 24))
        }
        val title = TextView(this).apply {
            text = "闹钟提醒"
            textSize = 28f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        val time = TextView(this).apply {
            text = String.format(Locale.getDefault(), "%02d:%02d", java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY), java.util.Calendar.getInstance().get(java.util.Calendar.MINUTE))
            textSize = 64f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        val dismiss = Button(this).apply { text = "关闭"; setOnClickListener { finishAlarm("dismiss") } }
        val snooze = Button(this).apply { text = "贪睡 5 分钟"; setOnClickListener { snooze() } }
        root.addView(title, LinearLayout.LayoutParams(-1, -2))
        root.addView(time, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 16 })
        root.addView(snooze, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 32 })
        root.addView(dismiss, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 12 })
        setContentView(root)
    }

    private fun snooze() {
        scope.launch {
            val alarm = AlarmRepository(this@AlarmAlertActivity).load().firstOrNull { it.id == alarmId }
            val minutes = alarm?.snoozeMinutes?.coerceIn(1, 60) ?: 5
            val target = java.util.Calendar.getInstance().apply { add(java.util.Calendar.MINUTE, minutes) }
            if (alarm != null) {
                AlarmScheduler.scheduleTemporary(this@AlarmAlertActivity, alarmId, target.timeInMillis)
                AlarmRepository(this@AlarmAlertActivity).record(alarmId, "snooze")
            }
            runOnUiThread { finish() }
        }
    }

    private fun finishAlarm(action: String) {
        scope.launch { AlarmRepository(this@AlarmAlertActivity).record(alarmId, action) }
        finish()
    }

    private fun vibrate() {
        runCatching {
            val vibrator = if (android.os.Build.VERSION.SDK_INT >= 31) {
                (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            } else getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 500, 250, 500), 0))
        }
    }

    override fun onDestroy() {
        runCatching {
            val vibrator = if (android.os.Build.VERSION.SDK_INT >= 31) (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator else getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            vibrator.cancel()
        }
        scope.cancel()
        super.onDestroy()
    }
}
