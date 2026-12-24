package com.drtamphuc.aiteam.os.data

/** Quy tắc gộp thuần (không đụng Android) để kiểm thử được: thay đổi chưa đẩy trên máy không bao giờ bị ghi đè. */
object SyncRules {
    data class Remote(val id: String, val hash: String)

    data class Plan(val pull: List<String>, val drop: List<String>)

    /**
     * @param local ghi chú đang có trên máy
     * @param remote danh sách trên máy chủ
     * @return mã cần tải về và mã cần xoá khỏi máy (đã bị xoá nơi khác)
     */
    fun plan(local: List<Note>, remote: List<Remote>): Plan {
        val byId = local.associateBy { it.id }
        val pull = remote.filter { r ->
            val l = byId[r.id]
            l == null || (!l.dirty && l.baseHash != r.hash)
        }.map { it.id }
        val remoteIds = remote.mapTo(HashSet()) { it.id }
        val drop = local.filter { !it.dirty && !it.isLocalOnly && it.id !in remoteIds }.map { it.id }
        return Plan(pull, drop)
    }
}
