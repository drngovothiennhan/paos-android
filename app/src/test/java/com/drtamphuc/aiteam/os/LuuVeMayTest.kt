package com.drtamphuc.aiteam.os

import android.app.Application
import android.content.*
import android.database.Cursor
import android.net.Uri
import com.drtamphuc.aiteam.os.data.LuuVeMay
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config

/** Tệp văn phòng và ảnh PAOS làm ra tự lưu về máy, mỗi tệp một lần. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class LuuVeMayTest {
    class Kho : ContentProvider() {
        companion object { val da = mutableListOf<ContentValues>(); val tep = mutableMapOf<String, java.io.File>() }
        override fun onCreate() = true
        override fun insert(u: Uri, v: ContentValues?): Uri { da += v!!; return Uri.withAppendedPath(u, "${da.size}") }
        override fun openFile(u: Uri, mode: String): android.os.ParcelFileDescriptor { val f = tep.getOrPut(u.toString()) { java.io.File.createTempFile("kho", ".bin") }; return android.os.ParcelFileDescriptor.open(f, android.os.ParcelFileDescriptor.MODE_READ_WRITE) }
        override fun query(u: Uri, a: Array<String>?, b: String?, c: Array<String>?, d: String?): Cursor? = null
        override fun getType(u: Uri): String? = null
        override fun delete(u: Uri, a: String?, b: Array<String>?) = 1
        override fun update(u: Uri, v: ContentValues?, a: String?, b: Array<String>?) = 1
    }
    private val c get() = RuntimeEnvironment.getApplication()
    private fun viec(id: String, luc: Long, tep: List<String>, bao: String = "", tt: String = "done") = JSONObject().put("id", id).put("status", tt).put("finishedAt", luc).put("files", JSONArray(tep)).put("report", bao)

    @Test fun luuMotLanDungChoMatMangLamTiep() = runBlocking {
        Kho.da.clear(); Robolectric.buildContentProvider(Kho::class.java).create("media")
        val nay = System.currentTimeMillis()
        val ds = JSONArray(listOf(viec("3", nay + 30, listOf("ketqua/anh/tim.png")), viec("1", nay + 10, listOf("ketqua/bao-cao.docx", "uploads/goc.docx", "ketqua/ghi.md")),
            viec("2", nay + 20, emptyList(), "Xem [bảng](ketqua/diem.xlsx)"), viec("cu", nay - 90_000_000, listOf("ketqua/cu.docx")), viec("dang", 0, listOf("ketqua/do.docx"), tt = "running")))
        var matMang = true; val tai = mutableListOf<String>()
        val lay = { d: String -> if (matMang && d.endsWith("xlsx")) throw java.io.IOException("mất mạng"); tai += d; d.toByteArray() }
        assertTrue(runCatching { LuuVeMay.quet(c, { ds }, lay) }.isFailure)
        matMang = false; assertEquals(2, LuuVeMay.quet(c, { ds }, lay)); assertEquals(0, LuuVeMay.quet(c, { ds }, lay))
        assertEquals(listOf("ketqua/bao-cao.docx", "ketqua/diem.xlsx", "ketqua/anh/tim.png"), tai)
        assertEquals(listOf("Download/PAOS", "Download/PAOS", "Pictures/PAOS"), Kho.da.map { it.getAsString("relative_path") })
        assertTrue(LuuVeMay.daLuu(c, "ketqua/diem.xlsx")); assertFalse("bản y hệt không lưu lại", LuuVeMay.luu(c, "ketqua/diem.xlsx", "ketqua/diem.xlsx".toByteArray()))
        LuuVeMay.datBat(c, false); assertFalse(LuuVeMay.luu(c, "ketqua/moi.docx", byteArrayOf(1))); LuuVeMay.datBat(c, true)
    }
}
