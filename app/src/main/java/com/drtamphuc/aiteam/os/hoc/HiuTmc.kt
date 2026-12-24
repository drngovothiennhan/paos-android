package com.drtamphuc.aiteam.os.hoc

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import com.drtamphuc.aiteam.os.ai.SkillPack
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Cổng học tập hiutmc.com trong PAOS: mở đúng dịch vụ, tìm bài, và hiểu lệnh "mở atlas", "tra huyệt hợp cốc trên hiutmc". */
object HiuTmc {
    const val GOC = "https://hiutmc.com"
    data class DichVu(val ten: String, val moTa: String, val duong: String, val goi: List<String>)

    val DS = listOf(
        DichVu("Study OS", "Bài học, thẻ học, trắc nghiệm", "/apps/study/", listOf("study os", "study")),
        DichVu("Atlas 3D", "Huyệt vị, đường kinh trên mô hình", "/apps/atlas/", listOf("atlas 3d", "3d atlas", "atlas")),
        DichVu("Viện Thực Hành", "Ca lâm sàng mô phỏng, trực ca", "/apps/vienthuchanh/", listOf("vien thuc hanh", "ca lam sang mo phong")),
        DichVu("A.I Thiệt Chẩn", "Học quan sát lưỡi", "/apps/thietchan/", listOf("ai thiet chan", "a i thiet chan", "thiet chan")),
        DichVu("Trung Y Văn", "Đọc và tra Trung văn y học", "/apps/trungyvan/", listOf("trung y van")),
        DichVu("Game Hub", "Vừa chơi vừa ôn", "/apps/game-hub/", listOf("game hub")),
        DichVu("Học liệu", "Tài liệu và lộ trình", "/learn/", listOf("hoc lieu hiu", "hoc lieu tren hiutmc")),
        DichVu("Cộng đồng", "Phòng học thuật, nghiên cứu", "/community/", listOf("cong dong hiu", "cong dong tmc")),
    )

    data class Dich(val ten: String, val url: String)

    private fun f(s: String) = SkillPack.fold(s.lowercase()).replace(Regex("[^a-z0-9 ]"), " ").replace(Regex("\\s+"), " ").trim()
    fun timUrl(q: String) = "$GOC/search/?q=" + java.net.URLEncoder.encode(q.trim(), "UTF-8").replace("+", "%20")

    private val TRANG = Regex("""\s*(?:trên|trong|ở|tren|trong|o)\s+(?:trang\s+)?(?:hiu\s*tmc(?:\.com)?)[\s.!?]*$""", RegexOption.IGNORE_CASE)
    private val TIM = Regex("""^(?:tra cứu|tra cuu|tra|tìm kiếm|tim kiem|tìm|tim|học|hoc|ôn|on)\s+(.{2,80})$""", RegexOption.IGNORE_CASE)

    /** "bài về châm cứu" → "châm cứu": trang tìm đúng chuỗi, thêm chữ thừa là ra 0 kết quả. */
    private val THUA = Regex("""^(?:(?:giúp|giup|cho) (?:em|tôi|toi|mình|minh) )?(?:(?:các|cac|những|nhung|mấy|may) )?(?:bài giảng|bai giang|bài học|bai hoc|bài viết|bai viet|(?:bài|bai)(?! *(?:thuốc|thuoc|tập|tap))|tài liệu|tai lieu|học liệu|hoc lieu|thông tin|thong tin)?\s*(?:(?:về|ve|nói về|noi ve|liên quan đến|lien quan den)\s+)?""", RegexOption.IGNORE_CASE)
    fun chuDe(s: String): String = s.trim().let { g -> g.replaceFirst(THUA, "").trim().ifBlank { g } }

    /** Chỉ nhận lệnh rõ ràng; câu hỏi kiến thức ("thiệt chẩn là gì") trả null để AI trả lời. */
    fun lenh(cau: String): Dich? {
        val q = java.text.Normalizer.normalize(cau.trim(), java.text.Normalizer.Form.NFC)
        TRANG.find(q)?.let { m -> TIM.find(q.removeRange(m.range).trim())?.let { val tu = chuDe(it.groupValues[1]); return Dich("kết quả \"$tu\" trên HIU TMC", timUrl(tu)) } }
        val t = f(q)
        val sau = Regex("^(?:mo|vao|di toi|chuyen sang|bat) (?:trang |app |ung dung )?(.+?)(?: (?:giup|cho) (?:em|toi|minh|anh)| di| nhe| voi)?$").find(t)?.groupValues?.get(1)?.removeSuffix(" hiutmc")?.removeSuffix(" hiu tmc")?.removeSuffix(" tren")?.trim() ?: return null
        if (sau in listOf("", "hiutmc com", "hiutmc", "hiu tmc", "hiu tmc com") || (sau.isEmpty())) return Dich("HIU TMC", "$GOC/")
        return DS.firstOrNull { d -> sau in d.goi }?.let { Dich(it.ten, GOC + it.duong) }
    }

    /** Mở dạng thẻ trình duyệt gắn trong PAOS (giữ đăng nhập HIU TMC của trình duyệt); máy không hỗ trợ thì tự thành trình duyệt thường. */
    fun mo(c: Context, url: String): Boolean = runCatching {
        c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtras(Bundle().apply { putBinder("android.support.customtabs.extra.SESSION", null) }))
    }.isSuccess

    data class Tin(val ten: String, val phu: String, val url: String)

    /** Sự kiện, thông báo, tài liệu công khai do Ban quản trị đăng. Lỗi mạng thì trả rỗng, màn vẫn dùng được. */
    fun tin(): List<Tin> = listOf("events", "banners", "documents").flatMap { loai ->
        runCatching {
            val k = (URL("$GOC/api/site-$loai").openConnection() as HttpURLConnection).apply { connectTimeout = 6000; readTimeout = 6000 }
            try { tach(loai, k.inputStream.bufferedReader().readText()) } finally { k.disconnect() }
        }.getOrDefault(emptyList())
    }

    fun tach(loai: String, chu: String): List<Tin> {
        val a = JSONObject(chu).optJSONArray(loai) ?: return emptyList()
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }.mapNotNull { o ->
            fun s(vararg k: String) = k.firstNotNullOfOrNull { x -> o.optString(x).takeIf { it.isNotBlank() && it != "null" } }.orEmpty()
            val ten = s("title", "name", "message").ifBlank { return@mapNotNull null }
            val url = s("url", "href", "link_url", "link").let { if (it.startsWith("/") && !it.startsWith("//")) GOC + it else it }
            Tin(ten.take(140), s("starts_at", "date", "location", "description").take(140), if (url.startsWith("https://")) url else GOC)
        }.take(6)
    }
}
