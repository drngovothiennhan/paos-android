package com.drtamphuc.aiteam.os.ai

/** Lọc nội dung trùng: đủ ý nhưng không lặp. Chỉ bỏ phần giống hệt hoặc nằm trọn trong phần khác, không đoán "gần giống". */
object LocTrung {
    private val TEP = Regex("""\.(md|pdf|docx?|pptx?|txt|xlsx)$""", RegexOption.IGNORE_CASE)

    private fun khoa(s: String) = s.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }.joinToString(" ")

    /** Cùng một bài nạp nhiều lần chỉ giữ một: giữ bản dài nhất, nguồn ghi tên bài hơn tên tệp. Giữ thứ tự xếp hạng. */
    fun doan(ds: List<Passage>): List<Passage> {
        val ra = ArrayList<Pair<String, Passage>>()
        for (p in ds) {
            val k = " ${khoa(p.text)} "
            val trung = ra.indices.filter { ra[it].first.contains(k) || k.contains(ra[it].first) }
            if (trung.isEmpty()) { ra.add(k to p); continue }
            val nhom = trung.map { ra[it] } + (k to p)
            val dai = nhom.maxByOrNull { it.first.length }!!
            val nguon = nhom.firstOrNull { !TEP.containsMatchIn(it.second.src) }?.second?.src ?: nhom.first().second.src
            ra[trung.first()] = dai.first to Passage(nguon, dai.second.text)
            trung.drop(1).asReversed().forEach { ra.removeAt(it) }
        }
        return ra.map { it.second }
    }

    /** Câu trả lời bị lặp: bỏ đoạn dài đã xuất hiện, và dòng/câu lặp liền nhau. Dòng giống nhau ở hai mục khác nhau thì giữ. */
    fun chu(traLoi: String): String {
        val daCo = HashSet<String>()
        var truoc = ""
        return traLoi.split(Regex("\\n[ \\t]*\\n")).mapNotNull { doan ->
            val gon = lienTiep(doan.split('\n').map { dong -> lienTiep(dong.split(Regex("(?<=[.!?])\\s+"))).joinToString(" ") }).joinToString("\n")
            val k = khoa(gon)
            val lap = k.isNotEmpty() && (k == truoc || (k.length >= 80 && !daCo.add(k)))
            truoc = k
            if (lap) null else gon
        }.joinToString("\n\n")
    }

    /** Mô hình nhỏ mắc vòng: đuôi câu là cùng một đoạn (từ 12 chữ cái) nối nhau ít nhất 3 lần. Trả phần giữ lại, null khi chưa mắc. */
    fun catVong(s: String): String? {
        for (n in 12..minOf(160, s.length / 3)) {
            val doan = s.substring(s.length - n)
            if (doan.count { it.isLetter() } < 8) continue
            if (!s.regionMatches(s.length - 2 * n, doan, 0, n) || !s.regionMatches(s.length - 3 * n, doan, 0, n)) continue
            var dau = s.length - n
            while (dau >= n && s.regionMatches(dau - n, doan, 0, n)) dau -= n
            return s.substring(0, dau + n).trimEnd()
        }
        return null
    }

    private fun lienTiep(ds: List<String>) = ds.filterIndexed { i, s -> i == 0 || khoa(s).isEmpty() || khoa(s) != khoa(ds[i - 1]) }
}
