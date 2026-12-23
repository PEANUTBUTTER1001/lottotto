package kr.lottotto.app.data

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kr.lottotto.app.data.draw.DrawDto
import kr.lottotto.app.data.draw.DrawFile
import kr.lottotto.app.data.draw.DrawRepository
import kr.lottotto.app.data.draw.DrawSource
import kr.lottotto.app.data.draw.DrawValidator
import kr.lottotto.app.data.draw.OfficialDrawSource
import kr.lottotto.app.data.draw.PrizeDto
import kr.lottotto.app.data.saved.SavedFile
import kr.lottotto.app.data.saved.SavedPick
import kr.lottotto.app.data.saved.SavedPickRepository
import kr.lottotto.app.data.settings.AppSettings
import kr.lottotto.app.data.settings.FontSetting
import kr.lottotto.app.data.settings.SettingsRepository
import kr.lottotto.app.data.settings.ThemeSetting
import kr.lottotto.app.domain.DrawSchedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.Instant

/** TEST-006 (FR-004), TEST-012 (FR-009 저장 유지), TEST-009 (FR-007 갱신 상태). */
class RepositoryTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun savedRepo(dir: File) = SavedPickRepository(JsonFileStore(File(dir, "saved.json"), SavedFile.serializer()) { SavedFile() })
    private fun pick(id: String) = SavedPick(id, listOf(1, 2, 3, 4, 5, 6), 0L)

    @Test
    fun `저장 후 재실행해도 유지되고 삭제 되돌리기는 원래 위치로 복원한다`() {
        val dir = tmp.newFolder()
        savedRepo(dir).apply { load(); add(pick("a")); add(pick("b")); add(pick("c")) }
        val repo = savedRepo(dir).apply { load() }
        assertEquals(listOf("c", "b", "a"), repo.items.value.map { it.id })
        val (idx, item) = repo.remove("b")!!
        assertEquals(listOf("c", "a"), repo.items.value.map { it.id })
        repo.restore(idx, item)
        assertEquals(listOf("c", "b", "a"), savedRepo(dir).apply { load() }.items.value.map { it.id })
        repo.clearAll()
        assertTrue(savedRepo(dir).apply { load() }.items.value.isEmpty())
    }

    @Test
    fun `손상된 저장 파일은 백업하고 빈 목록으로 시작한다`() {
        val dir = tmp.newFolder()
        File(dir, "saved.json").writeText("{ broken")
        val repo = savedRepo(dir).apply { load() }
        assertTrue(repo.items.value.isEmpty())
        assertTrue(File(dir, "saved.json.bak").exists())
    }

    @Test
    fun `테마와 글씨 크기는 재실행 후에도 유지된다`() {
        val f = File(tmp.newFolder(), "settings.json")
        SettingsRepository(JsonFileStore(f, AppSettings.serializer()) { AppSettings() }).apply {
            load(); update { it.copy(theme = ThemeSetting.DARK, font = FontSetting.XLARGE) }
        }
        val s = SettingsRepository(JsonFileStore(f, AppSettings.serializer()) { AppSettings() }).apply { load() }.settings.value
        assertEquals(ThemeSetting.DARK, s.theme)
        assertEquals(FontSetting.XLARGE, s.font)
    }

    private fun dto(r: Int) = DrawDto(r, DrawSchedule.drawDate(r).toString(), listOf(1, 2, 3, 4, 5, 6), 7, "2026-11-21T12:05:00Z")

    private class FakeSource(
        var result: Result<List<DrawDto>>,
        override val available: Boolean = true,
        override val providesPrize: Boolean = true,
    ) : DrawSource {
        var lastRange: IntRange? = null
        override suspend fun fetch(from: Int, to: Int): Result<List<DrawDto>> {
            lastRange = from..to
            return result
        }
    }

    @Test
    fun `갱신 실패 시 마지막 데이터를 유지하고 성공 시 검증 통과분만 더한다`() = runTest {
        val dir = tmp.newFolder()
        val seed = JsonFileStore.JSON.encodeToString(DrawFile.serializer(), DrawFile(draws = listOf(dto(1), dto(2))))
        val source = FakeSource(Result.failure(Exception("x")))
        var online = true
        val repo = DrawRepository({ seed }, JsonFileStore(File(dir, "draws.json"), DrawFile.serializer()) { DrawFile() }, source, { online })
        repo.load()
        assertEquals(2, repo.state.value.latest)

        repo.refresh()
        assertEquals("결과를 받는 중 문제가 생겼습니다.", repo.state.value.error)
        assertEquals(2, repo.state.value.latest)

        online = false
        repo.refresh()
        assertEquals("인터넷에 연결되어 있지 않습니다.", repo.state.value.error)

        online = true
        source.result = Result.success(listOf(dto(3), dto(4).copy(bonus = 1, numbers = listOf(1, 1, 2, 3, 4, 5))))
        repo.refresh()
        assertNull(repo.state.value.error)
        assertEquals(3, repo.state.value.latest)

        // 캐시에 저장돼 재실행 후에도 3회까지 유지
        val again = DrawRepository({ seed }, JsonFileStore(File(dir, "draws.json"), DrawFile.serializer()) { DrawFile() }, source, { online })
        again.load()
        assertEquals(3, again.state.value.latest)
    }

    private val prize = PrizeDto(listOf(1, 2, 3, 4, 5), listOf(10, 9, 8, 7, 6), listOf(10, 18, 24, 28, 30), listOf(1, 0, 0))

    @Test
    fun `확인 범위는 없는 회차와 당첨금이 빠진 최근 회차부터 추첨이 끝난 회차까지다`() = runTest {
        val dir = tmp.newFolder()
        // 1~3회 보유(3회만 당첨금 있음), 시계는 5회 추첨 1시간 뒤
        val seed = JsonFileStore.JSON.encodeToString(DrawFile.serializer(), DrawFile(draws = listOf(dto(1), dto(2), dto(3).copy(prize = prize))))
        val now = DrawSchedule.drawTime(5).toInstant().plusSeconds(3600)
        val source = FakeSource(Result.success(listOf(dto(3), dto(4).copy(prize = prize))))
        val repo = DrawRepository({ seed }, JsonFileStore(File(dir, "draws.json"), DrawFile.serializer()) { DrawFile() }, source, { true }, clock = { now })
        repo.load()
        assertTrue(repo.needsRefresh())
        repo.refresh()
        assertEquals(4..5, source.lastRange) // 3회는 당첨금이 있어 제외, 없는 4회부터 추첨이 끝난 5회까지
        val s = repo.state.value
        assertEquals(4, s.latest)
        assertNotNull(s.draws[3]!!.prize) // 새 자료에 당첨금이 없어도 기존 당첨금 유지
        assertEquals(4L, s.draws[4]!!.prize!!.ranks[3].winners)

        // 3회 당첨금이 빠져 있으면 3회부터 다시 확인
        val seed2 = JsonFileStore.JSON.encodeToString(DrawFile.serializer(), DrawFile(draws = listOf(dto(1), dto(2), dto(3))))
        val r2 = DrawRepository({ seed2 }, JsonFileStore(File(tmp.newFolder(), "d.json"), DrawFile.serializer()) { DrawFile() }, source, { true }, clock = { now })
        r2.load()
        r2.refresh()
        assertEquals(3..5, source.lastRange)
    }

    @Test
    fun `확인 도중 취소돼도 다음 확인이 막히지 않는다`() = runTest {
        val started = CompletableDeferred<Unit>()
        var calls = 0
        val source = object : DrawSource {
            override val available = true
            override val providesPrize = false
            override suspend fun fetch(from: Int, to: Int): Result<List<DrawDto>> {
                if (++calls == 1) {
                    started.complete(Unit)
                    CompletableDeferred<Unit>().await() // 응답이 오지 않음
                }
                return Result.success(listOf(dto(2)))
            }
        }
        val seed = JsonFileStore.JSON.encodeToString(DrawFile.serializer(), DrawFile(draws = listOf(dto(1))))
        val repo = DrawRepository({ seed }, JsonFileStore(File(tmp.newFolder(), "d.json"), DrawFile.serializer()) { DrawFile() }, source, { true })
        repo.load()
        val job = launch { repo.refresh() }
        started.await()
        job.cancel()
        job.join()
        assertFalse(repo.state.value.refreshing)
        repo.refresh()
        assertEquals(2, repo.state.value.latest)
    }

    @Test
    fun `집계 전이라 모두 0인 당첨금은 버려 다시 받게 한다`() {
        val zero = List(5) { 0L }
        assertNull(DrawValidator.toPrize(PrizeDto(zero, zero, zero, listOf(0, 0, 0))))
        assertNotNull(DrawValidator.toPrize(prize))
    }

    @Test
    fun `여러 곳에서 동시에 설정을 바꿔도 서로 지우지 않는다`() {
        val f = File(tmp.newFolder(), "s.json")
        val s = SettingsRepository(JsonFileStore(f, AppSettings.serializer()) { AppSettings() })
        val ts = List(4) { Thread { repeat(50) { s.update { it.copy(seenRound = (it.seenRound ?: 0) + 1) } } } }
        ts.forEach(Thread::start)
        ts.forEach(Thread::join)
        assertEquals(200, s.settings.value.seenRound)
    }

    @Test
    fun `당첨금을 주지 않는 운영자 공급원은 당첨금이 없다는 이유로 다시 조회하지 않는다`() = runTest {
        // 1~3회 보유(당첨금 없음), 시계는 3회 추첨 1시간 뒤 → 새 회차 없음
        val seed = JsonFileStore.JSON.encodeToString(DrawFile.serializer(), DrawFile(draws = listOf(dto(1), dto(2), dto(3))))
        val now = DrawSchedule.drawTime(3).toInstant().plusSeconds(3600)
        val store = { JsonFileStore(File(tmp.newFolder(), "d.json"), DrawFile.serializer()) { DrawFile() } }
        val operator = DrawRepository({ seed }, store(), FakeSource(Result.success(emptyList()), providesPrize = false), { true }, clock = { now })
        operator.load()
        assertFalse(operator.needsRefresh())
        val official = DrawRepository({ seed }, store(), FakeSource(Result.success(emptyList()), providesPrize = true), { true }, clock = { now })
        official.load()
        assertTrue(official.needsRefresh())
    }

    @Test
    fun `공식 당첨결과 응답을 회차와 당첨금으로 바꾼다`() {
        val body = """{"resultCode":null,"data":{"list":[{"winType0":0,"winType1":7,"winType2":8,"winType3":1,"ltEpsd":1252,
            "tm1WnNo":9,"tm2WnNo":19,"tm3WnNo":23,"tm4WnNo":28,"tm5WnNo":33,"tm6WnNo":44,"bnsWnNo":43,"ltRflYmd":"20261128",
            "rnk1WnNope":16,"rnk1WnAmt":1759099758,"rnk1SumWnAmt":28145596128,"rnk2WnNope":84,"rnk2WnAmt":55844437,"rnk2SumWnAmt":4690932708,
            "rnk3WnNope":3704,"rnk3WnAmt":1266451,"rnk3SumWnAmt":4690934504,"rnk4WnNope":166907,"rnk4WnAmt":50000,"rnk4SumWnAmt":8345350000,
            "rnk5WnNope":2692452,"rnk5WnAmt":5000,"rnk5SumWnAmt":13462260000,"excelRnk":"1등"}]}}"""
        val dto = OfficialDrawSource.parse(body, Instant.parse("2026-11-28T12:00:00Z")).single()
        val ok = DrawValidator.validate(listOf(dto))
        val d = ok.accepted.single()
        assertEquals(listOf(9, 19, 23, 28, 33, 44), d.numbers)
        assertEquals("2026-11-28", d.drawDate.toString())
        val p = d.prize!!
        assertEquals(1_759_099_758L, p.ranks[0].perGame)
        assertEquals(28_145_596_128L, p.ranks[0].total)
        assertEquals(2_692_452L, p.ranks[4].winners)
        assertEquals(Triple(7, 8, 1), Triple(p.firstAuto, p.firstManual, p.firstSemi))
        assertTrue(p.firstByKnown)
        // 추첨 전 회차는 빈 목록, 형식이 바뀌면 실패
        assertTrue(OfficialDrawSource.parse("""{"data":{"list":[]}}""", Instant.EPOCH).isEmpty())
        assertTrue(runCatching { OfficialDrawSource.parse("""{"result":"x"}""", Instant.EPOCH) }.isFailure)
    }

    @Test
    fun `당첨금 형식이 어긋나면 번호만 반영한다`() {
        val bad = dto(1).copy(prize = prize.copy(firstBy = listOf(5, 0, 0))) // 1등 1게임보다 많음
        val d = DrawValidator.validate(listOf(bad)).accepted.single()
        assertNull(d.prize)
        assertNull(DrawValidator.toPrize(prize.copy(total = listOf(1, 2))))
    }
}
