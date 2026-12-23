package kr.lottotto.app.data

import kr.lottotto.app.data.backup.Backup
import kr.lottotto.app.data.backup.BackupRead
import kr.lottotto.app.data.backup.VaultItems
import kr.lottotto.app.data.saved.BundleFile
import kr.lottotto.app.data.saved.SavedBundle
import kr.lottotto.app.data.saved.SavedBundleRepository
import kr.lottotto.app.data.saved.SavedFile
import kr.lottotto.app.data.saved.SavedPick
import kr.lottotto.app.data.saved.SavedPickRepository
import kr.lottotto.app.data.saved.SavedTicket
import kr.lottotto.app.data.settings.AppSettings
import kr.lottotto.app.domain.TicketSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** 보관함 저장·이전 버전 호환·백업 (R2·R5·R21·R25). */
class VaultTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val a = listOf(1, 2, 3, 4, 5, 6)
    private val b = listOf(7, 8, 9, 10, 11, 12)
    private fun picks(f: File) = SavedPickRepository(JsonFileStore(f, SavedFile.serializer()) { SavedFile() }).apply { load() }
    private fun bundles(f: File) = SavedBundleRepository(JsonFileStore(f, BundleFile.serializer()) { BundleFile() }).apply { load() }

    @Test
    fun `이전 버전에서 저장한 번호를 이름 없이 그대로 읽는다`() {
        val f = tmp.newFile("saved_picks.json")
        f.writeText("""{"items":[{"id":"u1","numbers":[1,2,3,4,5,6],"savedAtEpochMs":1000}]}""")
        val r = picks(f)
        assertEquals(1, r.items.value.size)
        assertNull(r.items.value[0].name)
        assertTrue(r.update("u1") { it.copy(name = "생일") })
        assertEquals("생일", picks(f).items.value[0].name)
    }

    @Test
    fun `이전 버전 설정은 알림이 꺼진 상태로 읽힌다`() {
        val s = JsonFileStore.JSON.decodeFromString(AppSettings.serializer(), """{"cameraAsked":true}""")
        assertTrue(s.cameraAsked)
        assertFalse(s.notify.buy || s.notify.result)
        assertEquals(listOf(6, 18, 0), listOf(s.notify.dayOfWeek, s.notify.hour, s.notify.minute))
    }

    @Test
    fun `삭제한 게임은 원래 자리로 되돌린다`() {
        val r = bundles(File(tmp.root, "g.json"))
        listOf("1", "2", "3").forEach { assertTrue(r.add(SavedBundle(it, listOf(a), 0))) }
        val (i, x) = r.remove("2")!!
        assertEquals(listOf("3", "1"), r.items.value.map { it.id })
        assertTrue(r.restore(i, x))
        assertEquals(listOf("3", "2", "1"), r.items.value.map { it.id })
    }

    private val mine = VaultItems(
        listOf(SavedPick("n1", a, 1, name = "생일")),
        listOf(SavedBundle("g1", listOf(a, b), 2)),
        listOf(SavedTicket("t1", 1200, listOf(a), TicketSource.QR, "99", 3)),
    )
    private val empty = VaultItems(emptyList(), emptyList(), emptyList())

    @Test
    fun `백업을 새 휴대폰에서 그대로 불러온다`() {
        val r = Backup.read(Backup.encode(mine, 5), empty) as BackupRead.Ready
        assertEquals(mine, r.add)
        assertEquals(5L, r.createdAtEpochMs)
    }

    @Test
    fun `이미 있는 것은 건너뛰고 없는 것만 더한다`() {
        assertEquals(BackupRead.Nothing, Backup.read(Backup.encode(mine, 5), mine))
        val r = Backup.read(Backup.encode(mine, 5), mine.copy(games = emptyList())) as BackupRead.Ready
        assertTrue(r.add.numbers.isEmpty() && r.add.tickets.isEmpty())
        assertEquals(1, r.add.games.size)
    }

    @Test
    fun `이름표가 겹치는 다른 번호는 새 이름표로 더한다`() {
        val have = empty.copy(numbers = listOf(SavedPick("n1", b, 1)))
        val r = Backup.read(Backup.encode(mine, 5), have) as BackupRead.Ready
        assertEquals(a, r.add.numbers.single().numbers)
        assertFalse(r.add.numbers.single().id == "n1")
    }

    @Test
    fun `다른 파일이나 손상된 파일은 거부한다`() {
        val good = Backup.encode(mine, 5)
        assertEquals(BackupRead.Invalid, Backup.read("hello", empty))
        assertEquals(BackupRead.Invalid, Backup.read("{}", empty))
        assertEquals(BackupRead.Invalid, Backup.read("[]", empty))
        assertEquals(BackupRead.Invalid, Backup.read(good.take(good.length / 2), empty))
        assertEquals(BackupRead.Invalid, Backup.read(good.replaceFirst("12", "99"), empty)) // 45보다 큰 번호
        assertEquals(BackupRead.Newer, Backup.read("""{"app":"로또또","version":2}""", empty))
    }
}
