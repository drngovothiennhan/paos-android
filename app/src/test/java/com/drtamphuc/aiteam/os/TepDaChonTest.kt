package com.drtamphuc.aiteam.os

import android.app.Application
import android.content.*
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.OpenableColumns
import com.drtamphuc.aiteam.os.ui.*
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver
import java.io.*
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class TepDaChonTest {
    private val ctx get() = RuntimeEnvironment.getApplication()
    private val dir get() = localDocs(ctx)
    private val source = Uri.parse("content://com.google.android.apps.docs.storage/document/g4-demo")
    private val dest = Uri.parse("content://com.google.android.apps.docs.storage/document/g4-out")
    private var ten = "Kế hoạch.docx"
    private var size: Long? = null
    private var destSize: Long? = 0
    private var type = mime("docx")
    private val written = ByteArrayOutputStream()

    @Before fun provider() {
        ShadowContentResolver.registerProviderInternal(source.authority!!, object : ContentProvider() {
            override fun onCreate() = true
            override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
                selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
                val columns = requireNotNull(projection).toList().toTypedArray()
                return MatrixCursor(columns).apply {
                    addRow(columns.map { if (it == OpenableColumns.DISPLAY_NAME) ten else if (uri == dest) destSize else size })
                }
            }
            override fun getType(uri: Uri) = type
            override fun insert(uri: Uri, values: ContentValues?): Uri? = null
            override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
            override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
        })
        shadowOf(ctx.contentResolver).registerOutputStream(dest, written)
    }

    private fun nhap(data: ByteArray): TepDaChon.BanNhap {
        shadowOf(ctx.contentResolver).registerInputStream(source, data.inputStream())
        return TepDaChon.nhap(ctx, source)
    }

    @Test fun docxTuDriveMoSuaVaXuatRieng() {
        val mau = OfficeSuite.taoTaiLieu(ctx.cacheDir, "qa-g4", "docx", "# Dự án\n\nBản thảo")
        val original = mau.readBytes()
        size = original.size.toLong()
        val f = nhap(original).file
        assertTrue(TepDaChon.nhan(ctx, f.name).contains("Google Drive"))
        val book = LocalOffice.open(f)
        val line = book.lines.first { it.text.contains("Bản thảo") }
        LocalOffice.save(f, book.stamp, mapOf(line.key to "Đã sửa trên máy"))
        assertTrue(LocalOffice.open(f).lines.any { it.text.contains("Đã sửa trên máy") })
        assertEquals(0, written.size())
        TepDaChon.xuat(ctx, f.name, dest, f.lastModified(), f.length())
        assertArrayEquals(f.readBytes(), written.toByteArray())
        assertArrayEquals(original, mau.readBytes())
        assertFalse(ctx.getSharedPreferences("paos_nguon_van_phong", 0).all.toString().contains("g4-demo"))
        TepDaChon.boNhan(ctx, f.name)
        assertEquals("Trên thiết bị", TepDaChon.nhan(ctx, f.name))
    }

    @Test fun doiTenNguonVanNhanRaVaGiuBanCu() {
        val old = nhap("bản A".toByteArray())
        assertFalse(old.daCoBan)
        ten = "Mới"
        val new = nhap("bản B".toByteArray())
        assertTrue(new.daCoBan)
        assertEquals("Mới.docx", new.file.name)
        assertEquals("bản A", old.file.readText())
        assertEquals("bản B", new.file.readText())
    }

    @Test fun chonLaiTepTrungTen() {
        val a = nhap(byteArrayOf(1)).file
        val b = nhap(byteArrayOf(2)).file
        assertEquals("Kế hoạch (1).docx", b.name)
        assertArrayEquals(byteArrayOf(1), a.readBytes())
        assertArrayEquals(byteArrayOf(2), b.readBytes())
    }

    @Test fun thieuByteKhongHienBanDo() {
        size = 32
        assertThrows(IllegalStateException::class.java) { nhap(byteArrayOf(1)) }
        assertTrue(dir.list()!!.isEmpty())
    }

    @Test fun matMangGiuaChungKhongDeLaiTep() {
        val stream = object : InputStream() {
            var n = 0
            override fun read() = if (n++ < 10000) 10 else throw IOException("Ngắt kết nối")
        }
        assertThrows(IOException::class.java) { LocalOffice.importCopy(dir, ten, null) { stream } }
        assertTrue(dir.list()!!.isEmpty())
    }

    @Test fun tenKhongHopLeBiChanTruocKhiMo() {
        listOf("", ".", "..", "../ngoai", "a/b", "a\\b", ".paos-1.tmp").forEach {
            assertThrows(IllegalArgumentException::class.java) { LocalOffice.importCopy(dir, it, null) { error("Đã mở") } }
        }
        assertThrows(IllegalArgumentException::class.java) { TepDaChon.nhap(ctx, Uri.parse("file:///tmp/demo")) }
    }

    @Test fun googleGocKhongGiaLamTepWord() {
        type = "application/vnd.google-apps.document"
        assertThrows(IllegalArgumentException::class.java) { nhap(byteArrayOf(1)) }
        assertTrue(dir.list()!!.isEmpty())
    }

    @Test fun haiLuotDongThoiKhongGhiDe() {
        val folder = dir
        val pool = Executors.newFixedThreadPool(2)
        try {
            val files = (1..2).map { i ->
                pool.submit<File> { LocalOffice.importCopy(folder, "README", 1) { i.toString().byteInputStream() } }
            }.map { it.get(5, TimeUnit.SECONDS) }
            assertEquals(setOf("README", "README (1)"), files.map { it.name }.toSet())
            assertEquals(setOf("1", "2"), files.map { it.readText() }.toSet())
        } finally { pool.shutdownNow() }
    }

    @Test fun chiChonTaoBanMoiKhongMoGhiTepGoc() {
        val intent = TepDaChon.chonNoiLuu("QA.xlsx")
        assertEquals(Intent.ACTION_CREATE_DOCUMENT, intent.action)
        assertEquals("QA.xlsx", intent.getStringExtra(Intent.EXTRA_TITLE))
        assertTrue(intent.type!!.endsWith("spreadsheetml.sheet"))
        assertTrue(intent.hasCategory(Intent.CATEGORY_OPENABLE))
        assertNull(intent.data)
        val file = nhap(byteArrayOf(1)).file
        assertThrows(IllegalStateException::class.java) {
            TepDaChon.xuat(ctx, file.name, source, file.lastModified(), file.length())
        }
    }

    @Test fun chanDichDaCoNoiDungVaNguonVuaDoi() {
        val f = nhap(byteArrayOf(1)).file
        destSize = 12
        assertThrows(IllegalStateException::class.java) { TepDaChon.xuat(ctx, f.name, dest, f.lastModified(), f.length()) }
        destSize = null
        assertThrows(IllegalStateException::class.java) { TepDaChon.xuat(ctx, f.name, dest, f.lastModified(), 2L) }
        assertEquals(0, written.size())
        assertArrayEquals(byteArrayOf(1), f.readBytes())
    }
}
