package com.drtamphuc.aiteam.os
import com.drtamphuc.aiteam.os.ui.*
import org.junit.Assert.*
import org.junit.Test
class VoiceLoopTest {
 @Test fun suaThiKhongGui() {
  assertFalse(VoiceLoop.gui("a","b",false))
  assertFalse(VoiceLoop.gui("a","a",true))
  assertTrue(VoiceLoop.gui("a","a",false))
  assertEquals(1500L,VoiceLoop.CHO)
 }
 @Test fun chiDungNhapDungViec() {
  val list = org.json.JSONArray("""[{"id":"d","job":"1","status":"cho"},{"id":"e","job":"2","status":"cho"},{"id":"f","job":"1","status":"dang"}]""")
  assertEquals("d",nhapCuaViec(list,"1").single().getString("id"))
  assertTrue(nhapCuaViec(list,"").isEmpty())
 }
 @Test fun tienDo() {
  assertEquals("✕ Lỗi", buocJob(org.json.JSONObject("""{"tasks":[{"status":"failed","title":"Lỗi"}]}""")))
  assertEquals("✓ Xong", buocJob(org.json.JSONObject("""{"tasks":[{"status":"done","title":"Xong"}]}""")))
 }
}
