package com.drtamphuc.aiteam.os

import android.app.Application
import com.drtamphuc.aiteam.WidgetApiClient
import com.drtamphuc.aiteam.os.data.OsDb
import com.drtamphuc.aiteam.os.data.Repository
import com.drtamphuc.aiteam.os.data.Task
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class DongBoHanViecTest {
    private val ctx get() = RuntimeEnvironment.getApplication()
    private val cu = Task("s1", "Giao ban", "2027-01-05 08:30", false)
    private val moi = "2027-01-06 08:30"
    private val posts = CopyOnWriteArrayList<JSONObject>()
    private val item = JSONObject().put("id", cu.id).put("viec", cu.title).put("han", cu.due).put("xong", false)
    @Volatile private var loi = ""
    @Volatile private var khiNhan: (JSONObject) -> Unit = {}

    @After fun dong() = OsDb.reset()

    private fun thu(block: suspend Repository.() -> Unit) = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { ex ->
            var status = 200
            val json = when {
                ex.requestURI.path != "/api/cam-ket" -> JSONObject().put("items", JSONArray())
                ex.requestMethod == "POST" -> {
                    val body = JSONObject(ex.requestBody.bufferedReader().use { it.readText() })
                    posts.add(body)
                    khiNhan(body)
                    val action = body.getString("action")
                    if (loi == action) {
                        status = 400
                        JSONObject().put("error", "Từ chối thử nghiệm")
                    } else {
                        when (action) {
                            "update" -> item.put("han", body.getString("han"))
                            "done" -> item.put("xong", body.getBoolean("xong"))
                            "add" -> item.put("han", body.getString("han")).put("viec", body.getString("viec"))
                        }
                        JSONObject().put("item", item)
                    }
                }
                else -> {
                    val ds = JSONArray()
                    if (!item.getBoolean("xong") || ex.requestURI.query == "tat=1") ds.put(item)
                    JSONObject().put("ds", ds)
                }
            }
            val bytes = json.toString().toByteArray()
            ex.sendResponseHeaders(status, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        server.start()
        try {
            val origin = "http://127.0.0.1:${server.address.port}"
            WidgetApiClient.savePair(ctx, "fake", origin)
            assertEquals(origin, WidgetApiClient.getOrigin(ctx))
            Repository(ctx).block()
        } finally { server.stop(0) }
    }

    @Test fun doiHanKhongMoLaiViecDaXongTrenMayChu() = thu {
        dao.put(cu)
        item.put("xong", true)
        doiHan(cu, moi)
        sync().getOrThrow()
        assertEquals(setOf("action", "id", "han"), posts.single().keys().asSequence().toSet())
        assertEquals("update", posts.single().getString("action"))
        assertEquals(cu.copy(due = moi, done = true), dao.allTasks().single())
    }

    @Test fun xongKhongGhiDeGioMoiCuaMayKhac() = thu {
        dao.put(cu)
        item.put("han", moi)
        completeTask(cu)
        sync().getOrThrow()
        assertEquals(setOf("action", "id", "xong"), posts.single().keys().asSequence().toSet())
        assertEquals(cu.copy(due = moi, done = true), dao.allTasks().single())
        reopenTask(cu)
        sync().getOrThrow()
        assertEquals(cu.copy(due = moi), dao.openTasksNow().single())
    }

    @Test fun doiHanRoiXongTuCungManHinh() = thu {
        dao.put(cu)
        doiHan(cu, moi)
        completeTask(cu)
        sync().getOrThrow()
        sync().getOrThrow()
        assertEquals(listOf("update", "done"), posts.map { it.getString("action") })
        assertEquals(cu.copy(due = moi, done = true), dao.allTasks().single())
    }

    @Test fun doiTrongLucDayVaKeoKhongMatHan() = thu {
        dao.put(cu)
        doiHan(cu, moi)
        val lanHai = "2027-01-07 19:20"
        khiNhan = { runBlocking { dao.setTaskDue(cu.id, lanHai) } }
        sync().getOrThrow()
        assertEquals(cu.copy(due = lanHai, dueDirty = true), dao.allTasks().single())
        khiNhan = {}
        sync().getOrThrow()
        assertEquals(listOf(moi, lanHai), posts.map { it.getString("han") })
        assertEquals(cu.copy(due = lanHai), dao.allTasks().single())
    }

    @Test fun biTuChoiVanGiuVaThuLai() = thu {
        dao.put(cu)
        doiHan(cu, moi)
        loi = "update"
        sync().getOrThrow() // máy chủ vẫn trả lời: không báo mất kết nối, việc phải còn chờ gửi
        assertEquals(cu.copy(due = moi, dueDirty = true), dao.allTasks().single())
        loi = ""
        sync().getOrThrow()
        assertEquals(cu.copy(due = moi), dao.allTasks().single())
    }

    @Test fun daDoiHanChiThuLaiTrangThai() = thu {
        dao.put(cu)
        completeTask(cu)
        doiHan(cu, moi)
        loi = "done"
        sync().getOrThrow() // máy chủ vẫn trả lời: không báo mất kết nối, việc phải còn chờ gửi
        assertEquals(cu.copy(due = moi, done = true, dirty = true), dao.allTasks().single())
        loi = ""
        sync().getOrThrow()
        assertEquals(listOf("update", "done", "done"), posts.map { it.getString("action") })
    }

    @Test fun hoanTacSauKhiCapIdKhongThemTrung() = thu {
        addTask(cu.title, cu.due)
        val local = dao.allTasks().single()
        completeTask(local)
        loi = "done"
        sync().getOrThrow() // máy chủ vẫn trả lời: không báo mất kết nối, việc phải còn chờ gửi
        assertTrue(dao.allTasks().single().run { done && dirty })
        loi = ""
        sync().getOrThrow()
        reopenTask(local)
        sync().getOrThrow()
        assertEquals(1, posts.count { it.getString("action") == "add" })
        assertEquals(cu.copy(localId = local.id), dao.allTasks().single())
    }

    @Test fun nangCapTuCsdlBan144GiuDuLieu() = runBlocking {
        ctx.openOrCreateDatabase("personalaios.db", 0, null).use { db ->
            db.execSQL("CREATE TABLE notes(id TEXT NOT NULL PRIMARY KEY,text TEXT NOT NULL,baseHash TEXT,dirty INTEGER NOT NULL,deleted INTEGER NOT NULL,updatedAt INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE tasks(id TEXT NOT NULL PRIMARY KEY,title TEXT NOT NULL,due TEXT NOT NULL,done INTEGER NOT NULL,dirty INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE recordings(file TEXT NOT NULL PRIMARY KEY,title TEXT NOT NULL,startedAt INTEGER NOT NULL,seconds INTEGER NOT NULL,marks TEXT NOT NULL,uploaded INTEGER NOT NULL,error TEXT)")
            db.execSQL("CREATE TABLE memories(id TEXT NOT NULL PRIMARY KEY,text TEXT NOT NULL,source TEXT NOT NULL,savedAt TEXT NOT NULL)")
            db.execSQL("INSERT INTO tasks VALUES ('s1','Giao ban','2027-01-05 08:30',0,1)")
            db.execSQL("INSERT INTO notes VALUES ('n1','Ghi chú',NULL,1,0,100)")
            db.execSQL("INSERT INTO recordings VALUES ('qa.m4a','Họp',100,120,'[]',0,NULL)")
            db.version = 1
        }
        val dao = OsDb.get(ctx).dao()
        assertEquals(cu.copy(dirty = true), dao.allTasks().single())
        assertEquals("Ghi chú", dao.allNotes().single().text)
        assertEquals("qa.m4a", dao.pendingRecordings().single().file)
    }
}
