package com.drtamphuc.aiteam.os.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.drtamphuc.aiteam.os.widget.OsWidget
import java.time.LocalDate
import java.time.ZonedDateTime
import kotlin.random.Random

enum class RobotMode(val id: String, val label: String) {
    FIXED("fixed", "Cố định"),
    WEEKDAY("weekday", "Theo thứ"),
    RANDOM("random", "Ngẫu nhiên");

    companion object {
        fun of(id: String?) = entries.firstOrNull { it.id == id } ?: FIXED
    }
}

data class RobotSelection(
    val mode: RobotMode = RobotMode.FIXED,
    val fixed: RobotFace = RobotFace.HAT,
    val seed: Long = 0L,
) {
    fun resolve(date: LocalDate): RobotFace {
        if (mode == RobotMode.FIXED) return fixed
        val day = date.dayOfWeek.value - 1
        val faces = RobotFace.TUAN
        val monday = date.minusDays(day.toLong()).toEpochDay()
        return if (mode == RobotMode.WEEKDAY) faces[day] else faces.shuffled(Random(seed xor monday))[day]
    }
}

/** Một lựa chọn cục bộ dùng chung trong app, bóng chat và widget. */
object RobotLook {
    var selection by mutableStateOf(RobotSelection())
        private set
    var face by mutableStateOf(selection.resolve(LocalDate.now()))
        private set

    private const val PREF = "robot_mat"
    private const val FACE = "mat"
    private const val MODE = "mode"
    private const val SEED = "seed"
    private var app: Context? = null
    private val listeners = mutableSetOf<Runnable>()
    private val handler by lazy { Handler(Looper.getMainLooper()) }
    private val refresh = Runnable { update() }
    private val changed = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> update() }
    private val clock = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) { update() }
    }

    private fun prefs(c: Context) = c.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    private fun read(c: Context): RobotSelection {
        val p = prefs(c)
        // Chưa chọn gì thì Hạt đại diện PAOS. Lựa chọn đã lưu của người dùng cũ giữ nguyên.
        if (!p.contains(MODE) && !p.contains(FACE)) return RobotSelection()
        val mode = RobotMode.of(p.getString(MODE, null))
        return RobotSelection(mode, RobotFace.of(p.getString(FACE, null)), p.getLong(SEED, 0L))
    }

    /** Dùng ngày hiện tại kể cả khi tiến trình ứng dụng chưa khởi động. */
    fun saved(c: Context): RobotFace = read(c).resolve(LocalDate.now())

    /** Gọi trên luồng chính từ Activity hoặc dịch vụ bóng chat. */
    fun load(c: Context) {
        if (app == null) {
            val application = c.applicationContext
            app = application
            prefs(application).registerOnSharedPreferenceChangeListener(changed)
            ContextCompat.registerReceiver(application, clock, IntentFilter().apply {
                addAction(Intent.ACTION_DATE_CHANGED)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
                addAction(Intent.ACTION_SCREEN_ON)
            }, ContextCompat.RECEIVER_NOT_EXPORTED)
        }
        update()
    }

    /** Trả về thao tác gỡ listener cho dịch vụ. Cả hai thao tác dùng luồng chính. */
    fun observe(c: Context, listener: Runnable): Runnable {
        load(c)
        listeners.add(listener)
        return Runnable { listeners.remove(listener) }
    }

    private fun update() {
        val context = app ?: return
        val now = ZonedDateTime.now()
        selection = read(context)
        val next = selection.resolve(now.toLocalDate())
        if (face != next) {
            face = next
            listeners.toList().forEach(Runnable::run)
            OsWidget.boQuaGioiHan()
            OsWidget.refresh(context)
        }
        handler.removeCallbacks(refresh)
        if (selection.mode != RobotMode.FIXED) {
            val midnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
            handler.postDelayed(refresh, (midnight.toInstant().toEpochMilli() - now.toInstant().toEpochMilli()).coerceAtLeast(1L))
        }
    }

    fun set(c: Context, f: RobotFace) {
        load(c)
        prefs(c).edit().putString(FACE, f.id).putString(MODE, RobotMode.FIXED.id).apply()
    }

    fun setMode(c: Context, mode: RobotMode) {
        load(c)
        val p = prefs(c)
        val edit = p.edit().putString(MODE, mode.id)
        if (mode == RobotMode.RANDOM && !p.contains(SEED)) edit.putLong(SEED, Random.nextLong())
        edit.apply()
    }
}
