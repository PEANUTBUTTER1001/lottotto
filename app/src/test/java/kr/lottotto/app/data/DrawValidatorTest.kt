package kr.lottotto.app.data

import kr.lottotto.app.TestDraws
import kr.lottotto.app.data.draw.DrawDto
import kr.lottotto.app.data.draw.DrawValidator
import kr.lottotto.app.domain.DrawSchedule
import org.junit.Assert.assertEquals
import org.junit.Test

/** TEST-DATA-001 (DATA-001). */
class DrawValidatorTest {
    private fun dto(round: Int, numbers: List<Int> = listOf(1, 2, 3, 4, 5, 6), bonus: Int = 7, date: String = DrawSchedule.drawDate(round).toString()) =
        DrawDto(round, date, numbers, bonus, "2026-11-21T12:05:00Z")

    @Test
    fun `정상 회차만 반영하고 규칙 위반은 모두 거부한다`() {
        val input = listOf(
            dto(1),
            dto(2, listOf(1, 2, 3, 4, 5, 46)),          // 범위 밖
            dto(3, listOf(1, 1, 3, 4, 5, 6)),           // 본번호 중복
            dto(4, bonus = 6),                           // 보너스 중복
            dto(5, listOf(1, 2, 3, 4, 5)),              // 6개 아님
            dto(6, date = "2002-12-08"),                 // 추첨일 불일치
            dto(0),                                      // 회차 범위
            dto(7),
        )
        val r = DrawValidator.validate(input)
        assertEquals(listOf(1, 7), r.accepted.map { it.round })
        assertEquals(listOf(0, 2, 3, 4, 5, 6), r.rejected.map { it.round })
    }

    @Test
    fun `같은 회차가 다른 번호로 중복되면 해당 회차를 거부하고 같은 내용이면 하나만 남긴다`() {
        val r = DrawValidator.validate(listOf(dto(1), dto(1, listOf(7, 8, 9, 10, 11, 12), bonus = 1), dto(2), dto(2)))
        assertEquals(listOf(2), r.accepted.map { it.round })
        assertEquals(listOf(1), r.rejected.map { it.round })
    }

    @Test
    fun `이미 반영한 회차와 내용이 다르면 거부한다`() {
        val existing = mapOf(1 to TestDraws.draw(1, listOf(10, 23, 29, 33, 37, 40), 16))
        val r = DrawValidator.validate(listOf(dto(1)), existing)
        assertEquals(emptyList<Int>(), r.accepted.map { it.round })
    }

    @Test
    fun `누락 회차를 찾는다`() {
        val draws = TestDraws.uniform(1, 10) - 4 - 7
        assertEquals(listOf(4, 7), DrawValidator.missingRounds(draws))
    }
}
