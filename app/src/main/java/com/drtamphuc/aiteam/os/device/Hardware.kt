package com.drtamphuc.aiteam.os.device

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES20
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.io.File

data class Snapshot(
    val totalRam: Long,
    val freeRam: Long,
    val totalStorage: Long,
    val freeStorage: Long,
    val batteryPercent: Int,
    val charging: Boolean,
    val batteryTemp: Float,
    val thermal: Int,
    val powerSave: Boolean,
    val coreMhz: List<Int>,
) {
    val batteryText: String get() = if (batteryPercent < 0) "—" else "$batteryPercent%"
    val profile: PerfProfile get() = PerfProfile.of(totalRam, Runtime.getRuntime().availableProcessors(), thermal, powerSave)
}

object Hardware {
    val cores: Int = Runtime.getRuntime().availableProcessors()
    val abi: String = Build.SUPPORTED_ABIS.firstOrNull().orEmpty()
    fun paosGate(context: Context): com.drtamphuc.aiteam.os.ai.AiGate.Result =
        com.drtamphuc.aiteam.os.ai.AiGate.checkPaos(
            android.app.ActivityManager.MemoryInfo().also { (context.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager).getMemoryInfo(it) }.totalMem,
        )

    fun liteGate(context: Context): com.drtamphuc.aiteam.os.ai.AiGate.Result =
        com.drtamphuc.aiteam.os.ai.AiGate.checkLite(com.drtamphuc.aiteam.os.ai.GiuMoHinh.boNho(context).totalMem)

    /** Cổng phần cứng cho mô hình riêng của app (xem [com.drtamphuc.aiteam.os.ai.AiGate]). */
    fun aiGate(context: Context): com.drtamphuc.aiteam.os.ai.AiGate.Result {
        val ram = (context.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager)
            .let { am -> android.app.ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }.totalMem }
        // Hãng có thể để trống SOC_MODEL: thử thêm mã phần cứng / bo mạch (vd. "mt6993", "sun" của Snapdragon 8 Elite).
        val candidates = buildList {
            if (Build.VERSION.SDK_INT >= 31) add(Build.SOC_MODEL)
            add(Build.HARDWARE)
            add(Build.BOARD)
        }.map { com.drtamphuc.aiteam.os.ai.AiGate.normalize(it) }
        val model = candidates.firstOrNull { com.drtamphuc.aiteam.os.ai.AiGate.chipOk(null, it) != null }
            ?: candidates.firstOrNull { it.isNotBlank() && it != "UNKNOWN" }
        return com.drtamphuc.aiteam.os.ai.AiGate.check(null, model, ram)
    }

    val chip: String = if (Build.VERSION.SDK_INT >= 31) "${Build.SOC_MANUFACTURER} ${Build.SOC_MODEL}" else Build.HARDWARE

    fun snapshot(context: Context): Snapshot {
        val memory = ActivityManager.MemoryInfo().also { context.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }
        val disk = StatFs(Environment.getDataDirectory().path)
        val battery: Intent? = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, 100)?.coerceAtLeast(1) ?: 100
        val power = context.getSystemService(PowerManager::class.java)
        return Snapshot(
            totalRam = memory.totalMem,
            freeRam = memory.availMem,
            totalStorage = disk.totalBytes,
            freeStorage = disk.availableBytes,
            batteryPercent = if (level < 0) -1 else level * 100 / scale,
            charging = (battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0,
            batteryTemp = (battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f,
            thermal = if (Build.VERSION.SDK_INT >= 29) power.currentThermalStatus else 0,
            powerSave = power.isPowerSaveMode,
            // Một số máy chặn đọc xung nhịp; khi đó danh sách rỗng và giao diện không hiện dòng này.
            coreMhz = (0 until cores).mapNotNull {
                runCatching { File("/sys/devices/system/cpu/cpu$it/cpufreq/scaling_cur_freq").readText().trim().toInt() / 1000 }.getOrNull()
            },
        )
    }

    /** Hỏi trình điều khiển GPU qua một bề mặt EGL 1×1 tạm. Gọi ở luồng nền. */
    fun gpu(): String = runCatching {
        val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        val version = IntArray(2)
        check(EGL14.eglInitialize(display, version, 0, version, 1))
        val configs = arrayOfNulls<EGLConfig>(1)
        EGL14.eglChooseConfig(
            display, intArrayOf(EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGL14.EGL_NONE), 0,
            configs, 0, 1, IntArray(1), 0,
        )
        val context = EGL14.eglCreateContext(
            display, configs[0], EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0,
        )
        val surface = EGL14.eglCreatePbufferSurface(
            display, configs[0], intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0,
        )
        EGL14.eglMakeCurrent(display, surface, surface, context)
        val name = listOfNotNull(GLES20.glGetString(GLES20.GL_RENDERER), GLES20.glGetString(GLES20.GL_VERSION))
            .joinToString(" · ").ifBlank { "Không đọc được" }
        EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        EGL14.eglDestroySurface(display, surface)
        EGL14.eglDestroyContext(display, context)
        name
    }.getOrDefault("Không đọc được")

    fun sensors(context: Context): List<Sensor> =
        context.getSystemService(SensorManager::class.java).getSensorList(Sensor.TYPE_ALL)

    /** Số đo trực tiếp; tự ngắt cảm biến khi màn hình rời đi. */
    fun readings(context: Context, sensor: Sensor): Flow<String> = callbackFlow {
        val manager = context.getSystemService(SensorManager::class.java)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                trySend(event.values.take(3).joinToString("  ") { "%.2f".format(it) })
            }

            override fun onAccuracyChanged(s: Sensor, accuracy: Int) = Unit
        }
        manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        awaitClose { manager.unregisterListener(listener) }
    }
}
