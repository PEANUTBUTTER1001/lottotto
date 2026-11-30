package kr.lottotto.app.domain

/** 등수 판정 결과. rank=0이면 당첨 없음. */
data class Judgement(
    val matchCount: Int,
    val bonusHit: Boolean,
    val rank: Int,
    val hits: Set<Int>,
)

/** 프로토타입 judge 1:1 이식. 6=1등, 5+보너스=2등, 5=3등, 4=4등, 3=5등. 저장 번호 비교와 복권 확인에 같은 규칙 사용. */
object TicketJudge {

    /** 게임당 고정 당첨금(4·5등). 1~3등은 공식 발표 확인 안내. */
    val FIXED_PRIZE: Map<Int, String> = mapOf(4 to "5만 원", 5 to "5천 원")

    fun judge(numbers: List<Int>, draw: Draw): Judgement {
        val win = draw.numbers.toSet()
        val hits = numbers.filter { it in win }.toSet()
        val m = hits.size
        val b = draw.bonus in numbers
        val rank = when {
            m == 6 -> 1
            m == 5 && b -> 2
            m == 5 -> 3
            m == 4 -> 4
            m == 3 -> 5
            else -> 0
        }
        return Judgement(m, b, rank, hits)
    }

    /**
     * 확정 회차만 판정한다 (DATA-001). [confirmed]에 회차가 없으면 null = `결과 확인 중`.
     */
    fun judgeOrNull(numbers: List<Int>, round: Int, confirmed: Map<Int, Draw>): Judgement? =
        confirmed[round]?.let { judge(numbers, it) }
}
