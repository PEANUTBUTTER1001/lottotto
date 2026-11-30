package kr.lottotto.app

import kr.lottotto.app.domain.Draw
import kr.lottotto.app.domain.DrawSchedule
import java.time.Instant

/** 테스트용 고정 회차 데이터. */
object TestDraws {
    fun draw(round: Int, numbers: List<Int>, bonus: Int) =
        Draw(round, DrawSchedule.drawDate(round), numbers.sorted(), bonus, DrawSchedule.drawTime(round).toInstant().plusSeconds(1800))

    /** [from]~[to] 회차를 모두 같은 번호로 채운 맵. */
    fun uniform(from: Int, to: Int, numbers: List<Int> = listOf(1, 2, 3, 4, 5, 6), bonus: Int = 7): Map<Int, Draw> =
        (from..to).associateWith { draw(it, numbers, bonus) }

    val NOW: Instant = Instant.parse("2026-11-27T05:00:00Z") // 2026-11-27(금) 14:00 KST
}
