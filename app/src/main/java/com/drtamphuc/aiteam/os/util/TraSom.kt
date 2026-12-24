package com.drtamphuc.aiteam.os.util

import android.content.BroadcastReceiver
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Trả lượt nhận tin cho Android đúng hạn, dù việc nền còn dở. Quá 10 giây là máy báo "PAOS không phản hồi".
 * Không dùng withTimeout cho việc này: lệnh mạng đang chờ không ngắt được nên hạn giờ của coroutine cũng phải chờ theo.
 */
object TraSom {
    private val dongHo by lazy { Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "paos-tra-som").apply { isDaemon = true } } }

    /** Gọi [Runnable] trả về khi việc xong. Chưa xong sau [ms] thì tự trả lượt; mỗi lượt chỉ trả một lần. */
    @JvmStatic @JvmOverloads fun hen(luot: BroadcastReceiver.PendingResult?, ms: Long = 5_000): Runnable = motLan(ms) { luot?.finish() }

    internal fun motLan(ms: Long, tra: () -> Unit): Runnable {
        val roi = AtomicBoolean(false)
        val xong = Runnable { if (roi.compareAndSet(false, true)) runCatching(tra) }
        val h = dongHo.schedule(xong, ms, TimeUnit.MILLISECONDS)
        return Runnable { h.cancel(false); xong.run() }
    }
}
