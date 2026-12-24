package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.data.Note
import com.drtamphuc.aiteam.os.data.SyncRules
import com.drtamphuc.aiteam.os.device.PerfProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class OsRulesTest {
    private fun note(id: String, hash: String?, dirty: Boolean = false) = Note(id, "x", hash, dirty, false, 0)

    @Test
    fun `pulls new and changed notes only`() {
        val plan = SyncRules.plan(
            listOf(note("a", "1"), note("b", "1")),
            listOf(SyncRules.Remote("a", "1"), SyncRules.Remote("b", "2"), SyncRules.Remote("c", "3")),
        )
        assertEquals(listOf("b", "c"), plan.pull)
        assertTrue(plan.drop.isEmpty())
    }

    @Test
    fun `never overwrites or drops unsent work`() {
        val plan = SyncRules.plan(
            listOf(note("a", "1", dirty = true), note("gone", "1", dirty = true), note("local-1", null, dirty = true)),
            listOf(SyncRules.Remote("a", "2")),
        )
        assertTrue(plan.pull.isEmpty())
        assertTrue(plan.drop.isEmpty())
    }

    @Test
    fun `drops notes deleted elsewhere`() {
        assertEquals(listOf("a"), SyncRules.plan(listOf(note("a", "1")), emptyList()).drop)
    }

    @Test
    fun `due labels`() {
        val today = LocalDate.of(2026, 12, 11)
        assertEquals("Hôm nay", DueDates.label("2026-12-11 09:00", today))
        assertEquals("Ngày mai", DueDates.label("2026-12-12", today))
        assertEquals("Trễ 2 ngày", DueDates.label("2026-12-09", today))
        assertEquals("19/12 · còn 8 ngày", DueDates.label("2026-12-19", today))
        assertEquals("sai", DueDates.label("sai", today))
    }

    @Test
    fun `performance tier follows hardware, heat and battery saver`() {
        val gb = 1024L * 1024 * 1024
        assertEquals(PerfProfile.Tier.HIGH, PerfProfile.of(11 * gb, 8, 0, false).tier)
        assertEquals(PerfProfile.Tier.MEDIUM, PerfProfile.of(7 * gb, 8, 0, false).tier)
        assertEquals(PerfProfile.Tier.LOW, PerfProfile.of(3 * gb, 8, 0, false).tier)
        assertEquals(PerfProfile.Tier.LOW, PerfProfile.of(11 * gb, 8, 4, false).tier)
        assertEquals(PerfProfile.Tier.LOW, PerfProfile.of(11 * gb, 8, 0, true).tier)
    }
}

class PromptTest {
    private val memories = listOf(
        com.drtamphuc.aiteam.os.data.Memory("1", "Dùng mẫu ND30 cho công văn", "Công văn hành chính", "2026-12-01"),
        com.drtamphuc.aiteam.os.data.Memory("2", "Bài giảng châm cứu dùng ca lâm sàng", "Bài giảng", "2026-12-02"),
    )

    @Test
    fun `picks memories that share words with the question`() {
        assertEquals(listOf("1"), com.drtamphuc.aiteam.os.ai.Prompt.relevant(memories, "Soạn công văn mời họp").map { it.id })
        assertTrue(com.drtamphuc.aiteam.os.ai.Prompt.relevant(memories, "thời tiết").isEmpty())
    }

    @Test
    fun `system prompt carries memories and tasks`() {
        val s = com.drtamphuc.aiteam.os.ai.Prompt.system(
            memories,
            listOf(com.drtamphuc.aiteam.os.data.Task("t", "Nộp đề cương", "2026-12-12", false)),
            "công văn",
        )
        assertTrue(s.contains("ND30"))
        assertTrue(s.contains("Nộp đề cương"))
        assertTrue(!s.contains("châm cứu"))
    }

    @Test
    fun `skill pack adds only related passages within budget`() {
        val pack = com.drtamphuc.aiteam.os.ai.SkillPack(
            "v1", "Bạn là PAOS.",
            listOf(com.drtamphuc.aiteam.os.ai.Skill("nd30", "Công văn hành chính", "Dùng thể thức Nghị định 30 cho công văn.")),
            listOf(
                com.drtamphuc.aiteam.os.ai.Passage("Duoc-hoc", "Cam thảo vị ngọt tính bình, quy kinh tâm phế tỳ vị, điều hoà các vị thuốc."),
                com.drtamphuc.aiteam.os.ai.Passage("Cham-cuu", "Huyệt Hợp cốc nằm ở mu bàn tay giữa xương bàn tay một và hai."),
            ),
        )
        val q = com.drtamphuc.aiteam.os.ai.Prompt.withSources("Cam thảo quy kinh nào", pack, 2000)
        assertTrue(q.contains("[Duoc-hoc]"))
        assertTrue(!q.contains("Hợp cốc"))
        assertTrue(q.endsWith("Câu hỏi của sếp: Cam thảo quy kinh nào"))
        assertEquals("thời tiết", com.drtamphuc.aiteam.os.ai.Prompt.withSources("thời tiết", pack, 2000))
        // Gõ không dấu vẫn tìm đúng đoạn; gõ có dấu thì không lẫn sang từ khác dấu
        val kd = com.drtamphuc.aiteam.os.ai.Prompt.withSources("huyet hop coc nam o dau", pack, 2000)
        assertTrue(kd.contains("[Cham-cuu]"))
        assertTrue(!kd.contains("Cam thảo"))
        assertEquals("duong", com.drtamphuc.aiteam.os.ai.SkillPack.fold("đường"))
        assertEquals("huyet hop coc", com.drtamphuc.aiteam.os.ai.SkillPack.fold("huyệt hợp cốc"))
        assertTrue(pack.context("Cam thảo quy kinh", 60).length <= 60)
        assertTrue(com.drtamphuc.aiteam.os.ai.Prompt.system(memories, emptyList(), "x", guide = "Bạn là PAOS.").startsWith("Bạn là PAOS."))
    }
}

class AiGateTest {
    private val gb12 = 11_400_000_000L

    @Test
    fun `flagship chips with 12 GB pass`() {
        assertTrue(com.drtamphuc.aiteam.os.ai.AiGate.check("QTI", "SM8750", gb12).ok)   // Snapdragon 8 Elite (Mi Pad 8 Pro)
        assertTrue(com.drtamphuc.aiteam.os.ai.AiGate.check("QTI", "SM8850", gb12).ok)   // Snapdragon 8 Elite Gen 5
        assertTrue(com.drtamphuc.aiteam.os.ai.AiGate.check("Mediatek", "MT6993", gb12).ok) // Dimensity 9500 (Xiaomi 17T Pro)
    }

    @Test
    fun `older chips, low RAM or unknown chip fail`() {
        assertFalse(com.drtamphuc.aiteam.os.ai.AiGate.check("QTI", "SM8650", gb12).ok)  // 8 Gen 3
        assertFalse(com.drtamphuc.aiteam.os.ai.AiGate.check("Mediatek", "MT6991", gb12).ok) // Dimensity 9400
        assertFalse(com.drtamphuc.aiteam.os.ai.AiGate.check("QTI", "SM7675", gb12).ok)
        assertFalse(com.drtamphuc.aiteam.os.ai.AiGate.check("QTI", "SM8750", 7_600_000_000L).ok)
        assertFalse(com.drtamphuc.aiteam.os.ai.AiGate.check(null, null, gb12).ok)
    }
}

class PaosGateTest {
    @Test
    fun `PAOS Brain runs from 4 GB phones`() {
        assertTrue(com.drtamphuc.aiteam.os.ai.AiGate.checkPaos(3_700_000_000L).ok)
        assertFalse(com.drtamphuc.aiteam.os.ai.AiGate.checkPaos(2_900_000_000L).ok)
    }
}

class ModelPackTest {
    @Test
    fun `unzip keeps only the model and info files`() {
        val bytes = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(bytes).use { z ->
            for ((n, v) in listOf("model.litertlm" to "M", "info.json" to "{}", "../evil.sh" to "x")) {
                z.putNextEntry(java.util.zip.ZipEntry(n)); z.write(v.toByteArray()); z.closeEntry()
            }
        }
        val dir = kotlin.io.path.createTempDirectory().toFile()
        com.drtamphuc.aiteam.os.ai.ModelPack.unzip(bytes.toByteArray().inputStream(), dir)
        assertEquals(setOf("model.litertlm", "info.json"), dir.list()!!.toSet())
        assertFalse(java.io.File(dir.parentFile, "evil.sh").exists())
        assertEquals(64, com.drtamphuc.aiteam.os.ai.ModelPack.sha256(java.io.File(dir, "model.litertlm")).length)
    }

    @Test
    fun `thinking text is hidden from answers`() {
        assertEquals("Chào sếp", com.drtamphuc.aiteam.os.ai.Prompt.clean("<think>ừm</think>\nChào sếp"))
        assertEquals("", com.drtamphuc.aiteam.os.ai.Prompt.clean("<think>đang nghĩ"))
    }
}

class LunarTest {
    @Test
    fun `tet and known dates`() {
        assertEquals(com.drtamphuc.aiteam.os.Lunar.Day(1, 1, 2026, false), com.drtamphuc.aiteam.os.Lunar.of(17, 2, 2026)) // Tết Bính Ngọ
        assertEquals(com.drtamphuc.aiteam.os.Lunar.Day(1, 1, 2025, false), com.drtamphuc.aiteam.os.Lunar.of(29, 1, 2025)) // Tết Ất Tỵ
        assertEquals(com.drtamphuc.aiteam.os.Lunar.Day(1, 1, 2027, false), com.drtamphuc.aiteam.os.Lunar.of(6, 2, 2027))
        assertEquals("Bính Ngọ", com.drtamphuc.aiteam.os.Lunar.yearName(2026))
        assertEquals("Đại tuyết", com.drtamphuc.aiteam.os.Lunar.term(12, 12, 2026))
        assertEquals("Đông chí", com.drtamphuc.aiteam.os.Lunar.term(22, 12, 2026))
    }
}

class ChipNameTest {
    @Test
    fun `board codenames map to chip numbers`() {
        assertEquals("SM8750", com.drtamphuc.aiteam.os.ai.AiGate.normalize("sun"))
        assertEquals("MT6993", com.drtamphuc.aiteam.os.ai.AiGate.normalize("mt6993"))
        assertTrue(com.drtamphuc.aiteam.os.ai.AiGate.check(null, com.drtamphuc.aiteam.os.ai.AiGate.normalize("mt6993"), 11_400_000_000L).ok)
    }
}

/** Tải tiếp khi rớt mạng: máy chủ thử cắt kết nối giữa chừng ở lần đầu, lần sau phải tải tiếp đúng từ chỗ dở. */
class FetchTest {
    private val data = ByteArray(3_000_000) { (it * 31 % 251).toByte() }

    private fun server(cutFirst: Boolean, status: Int = 0): Pair<com.sun.net.httpserver.HttpServer, MutableList<String>> {
        val ranges = mutableListOf<String>()
        var first = cutFirst
        val s = com.sun.net.httpserver.HttpServer.create(java.net.InetSocketAddress("127.0.0.1", 0), 0)
        s.createContext("/f") { ex ->
            if (status != 0) { ex.sendResponseHeaders(status, -1); ex.close(); return@createContext }
            val r = ex.requestHeaders.getFirst("Range")
            ranges += r ?: "-"
            val start = r?.removePrefix("bytes=")?.substringBefore('-')?.toLong() ?: 0L
            if (start >= data.size) {
                ex.responseHeaders.add("Content-Range", "bytes */${data.size}")
                ex.sendResponseHeaders(416, -1); ex.close(); return@createContext
            }
            val len = data.size - start
            if (r != null) ex.responseHeaders.add("Content-Range", "bytes $start-${data.size - 1}/${data.size}")
            ex.sendResponseHeaders(if (r != null) 206 else 200, len)
            val out = ex.responseBody
            if (first) {
                first = false
                out.write(data, start.toInt(), 1_000_000)
                out.flush()
                ex.close() // cắt ngang: mới gửi 1 MB trong 3 MB
                return@createContext
            }
            out.write(data, start.toInt(), len.toInt())
            out.close()
        }
        s.start()
        return s to ranges
    }

    @Test
    fun `resumes after connection drop and file is identical`() {
        val (s, ranges) = server(cutFirst = true)
        val f = java.io.File.createTempFile("paos", ".bin").apply { delete() }
        val url = "http://127.0.0.1:${s.address.port}/f"
        try {
            val first = runCatching { com.drtamphuc.aiteam.os.data.Fetch.resumable(url, f) }
            assertTrue(first.exceptionOrNull() is com.drtamphuc.aiteam.os.data.Fetch.Incomplete)
            assertTrue(f.length() in 1..2_999_999)
            val total = com.drtamphuc.aiteam.os.data.Fetch.resumable(url, f)
            assertEquals(data.size.toLong(), total)
            assertTrue(data.contentEquals(f.readBytes()))
            assertEquals("-", ranges[0])
            assertTrue(ranges[1].startsWith("bytes=") && ranges[1] != "bytes=0-")
            // Gọi lại khi đã đủ: máy chủ trả 416, không tải lại
            assertEquals(data.size.toLong(), com.drtamphuc.aiteam.os.data.Fetch.resumable(url, f))
        } finally { s.stop(0); f.delete() }
    }

    @Test
    fun `login error is reported as http 401`() {
        val (s, _) = server(cutFirst = false, status = 401)
        val f = java.io.File.createTempFile("paos", ".bin").apply { delete() }
        try {
            val e = runCatching { com.drtamphuc.aiteam.os.data.Fetch.resumable("http://127.0.0.1:${s.address.port}/f", f) }.exceptionOrNull()
            assertEquals(401, (e as com.drtamphuc.aiteam.os.data.Fetch.HttpError).code)
        } finally { s.stop(0); f.delete() }
    }
}

class MarkdownTest {
    @Test
    fun `parses headings, lists, tables, and code blocks`() {
        val md = """
            ## Bài thuốc mẫu
            - **Hoàng kỳ**: 12g
            1. Sắc uống `2 lần/ngày`
            | Vị | Liều |
            | --- | --- |
            | Đương quy | 10g |
            ```
            ghi_chu()
            ```
        """.trimIndent()
        val blocks = com.drtamphuc.aiteam.os.ui.parseMarkdown(md)
        assertTrue(blocks[0] is com.drtamphuc.aiteam.os.ui.MdBlock.Heading)
        assertTrue(blocks[1] is com.drtamphuc.aiteam.os.ui.MdBlock.Bullet)
        assertTrue(blocks[2] is com.drtamphuc.aiteam.os.ui.MdBlock.Bullet)
        assertTrue(blocks.any { it is com.drtamphuc.aiteam.os.ui.MdBlock.Code })
        assertTrue(blocks.size >= 5)
    }

    @Test
    fun `strips markdown syntax for natural Vietnamese speech`() {
        val clean = com.drtamphuc.aiteam.os.ui.stripMarkdownForSpeech("### Chào sếp\n- Uống **đủ nước** và chạy `sync`")
        assertFalse(clean.contains("#"))
        assertFalse(clean.contains("**"))
        assertFalse(clean.contains("`"))
        assertTrue(clean.contains("Chào sếp"))
        assertTrue(clean.contains("đủ nước"))
    }

    @Test
    fun `bo dong lenh noi bo khoi cau tra loi AI tren may`() {
        val raw = "Em là trợ lý của sếp.\n@@HAN {\"viec\":\"Trả lời\",\"han\":\"2025-01-01 10:00\"}\nCòn gì nữa không ạ?\n@@HA"
        assertEquals("Em là trợ lý của sếp.\nCòn gì nữa không ạ?", com.drtamphuc.aiteam.os.ai.Prompt.clean(raw))
        assertEquals("Xin chào sếp", com.drtamphuc.aiteam.os.ai.Prompt.clean("Xin chào sếp @@YSEP {\"x\":1}"))
        assertEquals("Email a@b.vn vẫn giữ", com.drtamphuc.aiteam.os.ai.Prompt.clean("Email a@b.vn vẫn giữ"))
    }
}
