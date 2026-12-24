package com.drtamphuc.aiteam.os.brain

import com.drtamphuc.aiteam.os.ai.SkillPack

/** Chào hỏi, cảm ơn, hỏi "em làm được gì": trả lời ngay trên máy, không đánh thức mô hình (22/12: AI lite lặp chữ đến hết 60 giây chỉ vì một câu chào). */
object ChaoHoi {
    private val CHAO = Regex("(xin )?chao( (em|paos|ban|buoi (sang|trua|chieu|toi)))?( nha| nhe| a)?|(hello|hi|hey|alo)( (em|paos|ban))?")
    private val CAM_ON = Regex("(rat )?(cam on|cam on em|cam on ban|cam on paos|thank you|thanks)( em| ban| paos)?( nhieu)?( nha| nhe| a)?")
    private val TAM_BIET = Regex("(tam biet|bye|bye bye|chuc ngu ngon)( em| ban| paos)?( nha| nhe)?")
    private val LAM_GI = Regex("(em|ban|paos)( co the| co)? (lam|giup)( toi| minh| sep)? duoc (nhung )?(gi|viec gi)( cho (toi|minh|sep))?|(em|ban) la ai|paos la gi|paos la ai")

    fun dap(cau: String, xung: String, net: Boolean): String? {
        val t = SkillPack.fold(cau.lowercase()).replace(Regex("[^a-z0-9 ]"), " ").replace(Regex("\\s+"), " ").trim()
        if (Regex("\\b(khong muon song|muon chet|tu tu|tu sat|ket thuc cuoc doi)\\b").containsMatchIn(t))
            return "Em lo cho $xung lắm. Lúc này $xung đừng ở một mình, gọi ngay cho người thân hay bạn mà $xung tin. Nếu thấy mình có thể làm điều nguy hiểm thì gọi 115 hoặc tới bệnh viện gần nhất. ${xung.replaceFirstChar { it.uppercase() }} kể em nghe chuyện gì đang xảy ra được không?"
        if (ViecNhe.laTamSu(cau) && t.length <= 60) return tamSu(t, xung)
        return when {
            t.isEmpty() || t.length > 60 -> null
            CHAO.matches(t) -> "Dạ em chào $xung. Hôm nay $xung cần em làm gì ạ?"
            CAM_ON.matches(t) -> "Dạ, có gì $xung cứ nhắn em."
            TAM_BIET.matches(t) -> "Dạ em chào $xung, hẹn gặp lại."
            LAM_GI.matches(t) -> "Em là PAOS, trợ lý trên điện thoại này. Em ghi chú, thêm việc, xem lịch học, ghi âm buổi học, quét chữ, tính nhanh và mở ứng dụng giúp $xung" +
                (if (net) ". Việc cần suy nghĩ nhiều, em nhờ AI đã nối." else ", kể cả khi mất mạng. Việc cần suy nghĩ nhiều thì đợi có mạng, em nhờ AI làm.")
            else -> null
        }
    }

    /** Than mệt, lo, buồn: nghe trước, một lời ngắn và một việc nhỏ làm được ngay. Không khuyên dài, không trả bảng việc. */
    private fun tamSu(t: String, xung: String): String {
        fun co(r: String) = Regex("\\b($r)\\b").containsMatchIn(t)
        val x = xung.replaceFirstChar { it.uppercase() }
        return when {
            co("mat ngu|kho ngu") -> "Khó ngủ thì mệt lắm. $x thử tắt bớt đèn, úp điện thoại xuống, thở chậm vài phút. Việc gì còn vướng trong đầu, nhắn em một câu, em giữ tới sáng mai."
            co("nhieu viec|qua tai|khong biet bat dau|ap luc|stress|cang thang") -> "Dồn một lúc thì ai cũng ngợp. Mình làm từng việc thôi. $x kể em nghe các việc đang có, em xếp giúp việc nào làm trước."
            co("lo|bat luc") -> "Lo như vậy là vì $xung coi trọng chuyện này. Điều gì làm $xung lo nhất? Kể em nghe, mình gỡ từng chút."
            co("buon|tui than|co don|that vong|kiet suc") -> "Em nghe đây. $x muốn kể thêm không, hay để yên một lúc cũng được. Việc hôm nay em giữ giúp."
            co("dau dau") -> "$x nghỉ mắt, uống nước và nằm một lúc nhé. Đau dữ dội, đột ngột hoặc kèm sốt, nôn, yếu tay chân thì đi khám ngay."
            co("buc") -> "Bực thật. $x xả với em cũng được. Xong rồi mình tính tiếp nên làm gì."
            co("chan") -> "Chán thì đổi không khí chút đi, đứng dậy đi vài vòng hay nghe một bài. Có chuyện gì làm $xung chán, hay chỉ là hết pin thôi?"
            co("hoc") -> "Học cả buổi mệt thật. $x uống nước, nghỉ mười phút đã. Bài hôm nay để em nhắc ôn lại sau, được không?"
            else -> "$x vất vả rồi. Nghỉ một chút đi, việc em giữ đây. Có gì gấp trong tối nay thì nói em nhắc."
        }
    }
}
