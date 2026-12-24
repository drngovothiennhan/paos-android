package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ai.DocTepCucBo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class DocTepCucBoTest {
    @Test fun doiCheDoTrongKhiChonKhongDuocTaiLen() {
        for ((picked,now) in listOf(true to true,true to false,false to true,false to false)) {
            var uploads = 0
            val result = com.drtamphuc.aiteam.os.ui.docTheoCheDo(picked,now,{"local"},{uploads++; "online"})
            assertEquals(if (picked || now) 0 else 1,uploads)
            assertEquals(if (picked || now) "local" else "online",result)
        }
    }
    @Test fun docVanBanGioiHanBonNghinKyTu() {
        val text = DocTepCucBo.docVanBan("a".repeat(5000).toByteArray())
        assertEquals(4000, text.length)
    }

    @Test fun docxLayChuVaGiuRanhGioiDoan() {
        val xml = """<?xml version="1.0"?><w:document xmlns:w="urn:w"><w:body><w:p><w:r><w:t>Chẩn đoán</w:t></w:r></w:p><w:p><w:r><w:t>Hợp cốc</w:t></w:r></w:p></w:body></w:document>"""
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z -> z.putNextEntry(ZipEntry("word/document.xml")); z.write(xml.toByteArray()); z.closeEntry() }
        val text = DocTepCucBo.docx(out.toByteArray())
        assertTrue(text.contains("Chẩn đoán\n"))
        assertTrue(text.contains("Hợp cốc"))
    }
}
