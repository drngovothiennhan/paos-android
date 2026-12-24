package com.drtamphuc.aiteam.os

import android.content.Intent
import android.net.Uri
import android.os.Looper
import com.drtamphuc.aiteam.PairActivity
import com.drtamphuc.aiteam.WidgetApiClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class GhepDoiTest {
    private fun mo(origin: String) = Robolectric.buildActivity(PairActivity::class.java,
        Intent(Intent.ACTION_VIEW, Uri.parse("aiteam://pair?token=t1&origin=" + Uri.encode(origin)))).create()

    @Test fun mayChuLaBiChan() {
        val ctx = RuntimeEnvironment.getApplication()
        val truoc = WidgetApiClient.getOrigin(ctx)
        mo("https://evil.com")
        assertNull(ShadowAlertDialog.getLatestAlertDialog())
        assertEquals(truoc, WidgetApiClient.getOrigin(ctx))
    }

    @Test fun mayChuThatPhaiBamDongY() {
        val ctx = RuntimeEnvironment.getApplication()
        val truoc = WidgetApiClient.getOrigin(ctx)
        mo("https://thu.drtamphuc.com")
        val hop = ShadowAlertDialog.getLatestAlertDialog()
        assertNotNull(hop)
        assertEquals(truoc, WidgetApiClient.getOrigin(ctx))
        hop.getButton(android.content.DialogInterface.BUTTON_POSITIVE).performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals("https://thu.drtamphuc.com", WidgetApiClient.getOrigin(ctx))
    }
}
