package kr.lottotto.app.data

import kr.lottotto.app.data.draw.DrawFile
import kr.lottotto.app.data.draw.DrawValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * TEST-017: release 시드(`app/src/main/assets/draws_seed.json`) 무결성.
 * 운영자 스크립트(tools/draws/convert_draws.py)가 만든 파일을 앱의 DrawValidator로 최종 판정한다.
 */
class SeedDataTest {
    private val seed: DrawFile by lazy {
        // 단위 테스트 작업 폴더는 app 모듈
        val f = listOf(File("src/main/assets/draws_seed.json"), File("app/src/main/assets/draws_seed.json")).first { it.exists() }
        JsonFileStore.JSON.decodeFromString(DrawFile.serializer(), f.readText(Charsets.UTF_8))
    }

    @Test
    fun `시드는 1회부터 빠짐없이 모두 검증을 통과한다`() {
        assertTrue("release 시드가 비어 있습니다. tools/draws/convert_draws.py --write-seed로 채워 주세요.", seed.draws.isNotEmpty())
        val r = DrawValidator.validate(seed.draws)
        assertEquals("거부된 회차: ${r.rejected.take(10)}", 0, r.rejected.size)
        val map = r.accepted.associateBy { it.round }
        assertEquals(1, map.keys.min())
        assertEquals(emptyList<Int>(), DrawValidator.missingRounds(map))
        assertEquals(seed.draws.size, map.size)
    }

    @Test
    fun `1회 당첨번호는 공식 결과와 같다`() {
        val first = seed.draws.first { it.round == 1 }
        assertEquals(listOf(10, 23, 29, 33, 37, 40), first.numbers.sorted())
        assertEquals(16, first.bonus)
        assertEquals("2002-12-07", first.date)
    }

    @Test
    fun `모든 회차에 형식이 맞는 당첨금 정보가 있다`() {
        val r = DrawValidator.validate(seed.draws)
        val noPrize = r.accepted.filter { it.prize == null }.map { it.round }
        assertEquals("당첨금 정보가 없는 회차: ${noPrize.take(10)}", emptyList<Int>(), noPrize)
        val p1252 = r.accepted.first { it.round == 1252 }.prize!!
        assertEquals(16L, p1252.ranks[0].winners)
        assertEquals(1_759_099_758L, p1252.ranks[0].perGame)
    }
}
