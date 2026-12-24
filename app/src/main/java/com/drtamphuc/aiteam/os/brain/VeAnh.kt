package com.drtamphuc.aiteam.os.brain

import com.drtamphuc.aiteam.os.ai.SkillPack

/** Nhờ vẽ, tạo ảnh ở bản chưa có máy chủ: khoá AI miễn phí không vẽ được, nói thẳng chứ không trả lời lạc đề. */
object VeAnh {
    private val NHO = Regex("^(?:(?:hay|em|paos|giup|toi|anh|minh|ban|cho|nho|lam on) )*(?:ve|tao|lam)(?: (?:giup|cho|toi|anh|em|minh|mot|1))* (?:anh|hinh|hinh anh|buc anh|buc tranh|tranh|tam hinh|tam anh|logo|poster)\\b")
    private val KHAC = Regex("\\b(album|thu muc|so do|bieu do|anh huong)\\b")
    fun la(q: String): Boolean = SkillPack.fold(q.lowercase()).replace(Regex("[^a-z0-9 ]"), " ").replace(Regex("\\s+"), " ").trim().let { NHO.containsMatchIn(it) && !KHAC.containsMatchIn(it) }
    const val LOI = "Em chưa vẽ được ảnh: khoá AI miễn phí không kèm phần tạo ảnh. Em vẽ được sơ đồ từ lời bạn nói, sửa ảnh có sẵn trong Ký Ức, hoặc viết sẵn lời mô tả để bạn dán vào ứng dụng tạo ảnh. Bạn muốn cách nào?"
}
