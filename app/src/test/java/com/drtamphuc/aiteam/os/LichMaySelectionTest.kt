package com.drtamphuc.aiteam.os

import android.Manifest
import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.drtamphuc.aiteam.os.device.LichMay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class LichMaySelectionTest {
    @Test fun homNayChiDocLichNguoiDungChon() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.READ_CALENDAR)
        val docCalendars = arrayListOf<List<String>>()
        ShadowContentResolver.registerProviderInternal("com.android.calendar", object : ContentProvider() {
            override fun onCreate() = true
            override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
                selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
                val columns = requireNotNull(projection).map { it }.toTypedArray()
                return MatrixCursor(columns).apply {
                    if (uri.pathSegments.first() == "calendars") {
                        assertEquals(listOf("1"), selectionArgs?.toList())
                        addRow(arrayOf<Any?>(7L, "Lịch học", "Tài khoản thử"))
                        addRow(arrayOf<Any?>(8L, "Lịch cá nhân", "Tài khoản thử"))
                    } else {
                        docCalendars += selectionArgs.orEmpty().toList()
                        addRow(arrayOf<Any?>(1000L, 2000L, "Buổi học", 0, "Phòng B2", "Link: https://meet.google.com/abc-defg-hij"))
                    }
                }
            }
            override fun getType(uri: Uri): String? = null
            override fun insert(uri: Uri, values: ContentValues?): Uri? = null
            override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
            override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
        })
        assertEquals(listOf(7L, 8L), LichMay.danhSachLich(app)?.map { it.id })
        LichMay.chonLich(app, 7)
        val suKien = LichMay.trongNgay(app).single()
        assertEquals("Buổi học", suKien.tieu)
        assertTrue(suKien.moTa.contains("meet.google.com"))
        LichMay.chonLich(app, 99)
        assertTrue(LichMay.trongNgay(app).isEmpty())
        LichMay.chonLich(app, null)
        LichMay.trongNgay(app)
        assertEquals(listOf(listOf("7"), listOf("7", "8")), docCalendars)
    }
}
