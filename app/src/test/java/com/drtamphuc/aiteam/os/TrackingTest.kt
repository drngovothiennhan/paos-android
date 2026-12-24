package com.drtamphuc.aiteam.os

import com.drtamphuc.aiteam.os.ui.Brain
import org.json.JSONObject
import com.drtamphuc.aiteam.os.ui.LocalTracking
import com.drtamphuc.aiteam.os.data.Task
import com.drtamphuc.aiteam.os.data.Note
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class TrackingTest {
    @Test fun readsLegacyAndTrackedTasks() {
        assertTrue(Brain.parse(JSONObject("{}")).tracking.isEmpty())
        val state = Brain.parse(JSONObject("""{"tracking":[{},{"id":"task:1","paused":true,"step":"Xem lịch","title":"Dạy học","reason":"Hạn mai","prompt":"Chuẩn bị"}]}"""))
        val task = state.tracking.single()
        assertTrue(task.paused)
        assertEquals("Xem lịch", task.step)
        assertEquals("Chuẩn bị", task.prompt)
    }

    @Test fun localWorkStaysSeparate() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val local = Task(Note.LOCAL_PREFIX + "example", "Ôn bài", "2026-12-19", false)
        val tasks = listOf(local, local.copy(id = "server"), local.copy(done = true))
        fun read() = LocalTracking.rows(context, tasks, java.time.LocalDate.of(2026, 12, 20)).single()
        assertTrue(read().reason.contains("Quá hạn"))
        LocalTracking.update(context, read(), "step", "Xem bài trước")
        LocalTracking.update(context, read(), "pause", "")
        assertTrue(read().paused)
        assertTrue(read().prompt.contains("Xem bài trước"))
        LocalTracking.update(context, read(), "resume", "")
        LocalTracking.update(context, read(), "step", "")
        assertFalse(read().paused)
        assertEquals("", read().step)
    }
}
