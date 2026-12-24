package com.drtamphuc.aiteam.os.nen

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.IBinder
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import com.drtamphuc.aiteam.NotifyPollService
import com.drtamphuc.aiteam.os.ThongBaoDedup
import androidx.core.app.ServiceCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.drtamphuc.aiteam.R
import com.drtamphuc.aiteam.os.OsActivity
import com.drtamphuc.aiteam.os.Screen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private const val KENH_CHAY = "paos_dang_tra_loi"
private const val KENH_XONG = "paos_tra_loi"

/**
 * Việc AI chạy nền: không gắn với màn hình nên rời màn hay thu nhỏ app vẫn trả lời tiếp.
 * Đang có việc thì giữ app sống bằng dịch vụ nền; xong mà người dùng không xem thì báo thông báo.
 */
object ViecNen {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val dangChay = mutableStateMapOf<String, Job>()
    private val dangXem = mutableSetOf<String>()

    /** Tăng mỗi khi có việc xong; màn đang mở dựa vào đây để đọc lại kết quả đã lưu. */
    var xong by mutableIntStateOf(0)
        private set

    fun dang(khoa: String): Boolean = khoa in dangChay

    fun xem(man: String) { dangXem += man }
    fun roi(man: String) { dangXem -= man }

    /**
     * Chạy [viec] ở nền dưới tên [khoa] (đang chạy rồi thì không gọi lần nữa). [viec] trả false khi AI không trả lời được,
     * null khi nơi khác đã lo báo (việc trên máy chủ có thông báo của máy chủ), tránh báo hai lần.
     * [man] là chỗ kết quả hiện ra; [noiDung] hiện trong thông báo; chạm thông báo mở [mo] (và đúng cuộc họp [buoi]).
     */
    fun chay(context: Context, khoa: String, man: String, noiDung: String, mo: Screen, buoi: String? = null, viec: suspend () -> Boolean?): Job {
        dangChay[khoa]?.let { return it }
        val app = context.applicationContext
        val job = scope.launch(start = CoroutineStart.LAZY) {
            var kq: Boolean? = null
            try {
                kq = try { viec() } catch (e: CancellationException) { throw e } catch (e: Throwable) { false }
            } finally {
                dangChay.remove(khoa)
                if (dangChay.isEmpty()) runCatching { app.stopService(Intent(app, NenService::class.java)) }
                xong++
                if (kq != null && man !in dangXem) bao(app, man, kq, noiDung, mo, buoi)
            }
        }
        dangChay[khoa] = job
        // Gọi lúc người dùng vừa bấm (app đang mở) nên được phép bật dịch vụ; không bật được thì việc vẫn chạy.
        runCatching { app.startService(Intent(app, NenService::class.java)) }
        job.start()
        return job
    }

    private fun bao(context: Context, man: String, ok: Boolean, noiDung: String, mo: Screen, buoi: String?) {
        // Đang mở PAOS thì câu trả lời đã hiện trên màn hình: không bắn thêm thông báo.
        val cach = ThongBaoDedup.chonCachBao(context, false)
        if (cach == ThongBaoDedup.KHONG_BAO) return
        runCatching {
            kenh(context, KENH_XONG, "PAOS đã trả lời", NotificationManager.IMPORTANCE_DEFAULT)
            val i = Intent(context, OsActivity::class.java)
                .setData(Uri.parse("paos://app/" + mo.route))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            buoi?.let { i.putExtra("buoiHoc", it) }
            val id = 5300 + (man.hashCode() and 0xff)
            NotifyPollService.phatNhom(
                context,
                id,
                NotificationCompat.Builder(context, KENH_XONG).setSmallIcon(R.drawable.lu_list_todo)
                    .setContentTitle(if (ok) "PAOS đã trả lời" else "AI chưa trả lời được")
                    .setContentText(noiDung.take(120))
                    // Câu hỏi không hiện trên màn khoá.
                    .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                    .setContentIntent(PendingIntent.getActivity(context, id, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
                    .setSilent(cach == ThongBaoDedup.IM_LANG)
                    .setAutoCancel(true),
            )
        }
    }

    internal fun kenh(context: Context, id: String, ten: String, muc: Int) {
        if (Build.VERSION.SDK_INT >= 26) context.getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(id, ten, muc))
    }
}

/** Giữ tiến trình sống trong lúc AI đang trả lời (máy hãng hay đóng băng app chạy nền). */
class NenService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        runCatching {
            ViecNen.kenh(this, KENH_CHAY, "PAOS đang trả lời", NotificationManager.IMPORTANCE_LOW)
            val n = NotificationCompat.Builder(this, KENH_CHAY).setSmallIcon(R.drawable.lu_list_todo)
                .setContentTitle("PAOS đang trả lời…").setOngoing(true).build()
            ServiceCompat.startForeground(this, 4299, n, if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0)
        }.onFailure { stopSelf() }
        return START_NOT_STICKY
    }

    // Android 15 giới hạn thời gian của dịch vụ đồng bộ: hết giờ thì dừng êm.
    override fun onTimeout(startId: Int, fgsType: Int) { stopSelf() }
}

/** Đánh dấu người dùng đang xem chỗ [man]: trả lời xong ở đó thì không cần thông báo. */
@Composable
fun DangXem(man: String) {
    val vong = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(man, vong) {
        val o = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_START) ViecNen.xem(man) else if (e == Lifecycle.Event.ON_STOP) ViecNen.roi(man)
        }
        vong.addObserver(o)
        onDispose { vong.removeObserver(o); ViecNen.roi(man) }
    }
}
