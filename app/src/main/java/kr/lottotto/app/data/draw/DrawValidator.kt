package kr.lottotto.app.data.draw

import kotlinx.serialization.Serializable
import kr.lottotto.app.domain.Draw
import kr.lottotto.app.domain.Prize
import kr.lottotto.app.domain.PrizeRank
import kr.lottotto.app.domain.DrawSchedule
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeParseException

/** 회차 데이터 원본 형식 (번들 시드·운영자 JSON 공통). */
@Serializable
data class DrawDto(
    val round: Int,
    val date: String,
    val numbers: List<Int>,
    val bonus: Int,
    val checkedAt: String,
    val prize: PrizeDto? = null,
)

/** 등위별 당첨 결과 원본. 배열은 1~5등 순서, firstBy는 1등 [자동, 수동, 반자동]. */
@Serializable
data class PrizeDto(
    val winners: List<Long>,
    val perGame: List<Long>,
    val total: List<Long>,
    val firstBy: List<Int>,
)

@Serializable
data class DrawFile(
    val version: Int = 1,
    val draws: List<DrawDto> = emptyList(),
    /** 캐시 파일 전용: 마지막으로 공식 결과를 확인한 시각(ISO-8601). */
    val lastChecked: String? = null,
)

data class Rejection(val round: Int, val reason: String)

data class ValidationResult(
    val accepted: List<Draw>,
    val rejected: List<Rejection>,
)

/**
 * 회차 검증 (DATA-001). 통과분만 반영한다.
 * 검사: 회차 범위, 추첨일 일치, 본번호 6개·1~45·중복 없음, 보너스 1~45·본번호와 중복 없음,
 * 같은 회차 중복(내용이 다르면 해당 회차 거부), 이미 반영된 회차와 내용 불일치 거부.
 * 누락 회차는 거부 사유가 아니며 [missingRounds]로 별도 산출한다.
 */
object DrawValidator {

    fun validate(input: List<DrawDto>, existing: Map<Int, Draw> = emptyMap()): ValidationResult {
        val accepted = mutableMapOf<Int, Draw>()
        val rejected = mutableListOf<Rejection>()
        val conflicted = mutableSetOf<Int>()
        for (dto in input) {
            val draw = toDraw(dto)
            if (draw == null) {
                rejected += Rejection(dto.round, reasonOf(dto))
                continue
            }
            val prev = accepted[draw.round]
            if (prev != null) {
                if (!sameResult(prev, draw)) conflicted += draw.round
                continue
            }
            val old = existing[draw.round]
            if (old != null && !sameResult(old, draw)) {
                rejected += Rejection(draw.round, "이미 반영된 결과와 다름")
                continue
            }
            // 새 자료에 당첨금이 없으면 이미 가진 당첨금을 유지한다
            accepted[draw.round] = if (draw.prize == null && old?.prize != null) draw.copy(prize = old.prize) else draw
        }
        conflicted.forEach {
            accepted.remove(it)
            rejected += Rejection(it, "같은 회차가 서로 다른 번호로 중복됨")
        }
        return ValidationResult(accepted.values.sortedBy { it.round }, rejected.sortedBy { it.round })
    }

    /** [min]~[max] 사이에서 데이터가 없는 회차. */
    fun missingRounds(draws: Map<Int, Draw>): List<Int> {
        if (draws.isEmpty()) return emptyList()
        val min = draws.keys.min()
        val max = draws.keys.max()
        return (min..max).filter { it !in draws }
    }

    private fun toDraw(d: DrawDto): Draw? {
        if (reasonOf(d).isNotEmpty()) return null
        return Draw(d.round, LocalDate.parse(d.date), d.numbers.sorted(), d.bonus, Instant.parse(d.checkedAt), d.prize?.let(::toPrize))
    }

    /** 당첨금 형식이 어긋나면 번호는 살리고 당첨금만 버린다. */
    fun toPrize(p: PrizeDto): Prize? {
        val sizes = p.winners.size == 5 && p.perGame.size == 5 && p.total.size == 5 && p.firstBy.size == 3
        if (!sizes) return null
        if ((p.winners + p.perGame + p.total).any { it < 0 } || p.firstBy.any { it < 0 }) return null
        if (p.firstBy.sumOf { it.toLong() } > p.winners[0]) return null
        // 5등은 매회 나온다. 0명이면 집계 전 자료이므로 버리고 다음에 다시 받는다
        if (p.winners[4] == 0L) return null
        return Prize(
            ranks = (0 until 5).map { PrizeRank(it + 1, p.winners[it], p.perGame[it], p.total[it]) },
            firstAuto = p.firstBy[0],
            firstManual = p.firstBy[1],
            firstSemi = p.firstBy[2],
        )
    }

    fun toPrizeDto(p: Prize) = PrizeDto(
        winners = p.ranks.map { it.winners },
        perGame = p.ranks.map { it.perGame },
        total = p.ranks.map { it.total },
        firstBy = listOf(p.firstAuto, p.firstManual, p.firstSemi),
    )

    private fun reasonOf(d: DrawDto): String {
        if (d.round < 1) return "회차 번호가 올바르지 않음"
        val date = try {
            LocalDate.parse(d.date)
        } catch (e: DateTimeParseException) {
            return "추첨일 형식 오류"
        }
        if (date != DrawSchedule.drawDate(d.round)) return "추첨일이 회차 일정과 다름"
        try {
            Instant.parse(d.checkedAt)
        } catch (e: DateTimeParseException) {
            return "확인 시각 형식 오류"
        }
        if (d.numbers.size != 6) return "본번호가 6개가 아님"
        if (d.numbers.any { it !in 1..45 }) return "본번호가 1~45 범위를 벗어남"
        if (d.numbers.toSet().size != 6) return "본번호 중복"
        if (d.bonus !in 1..45) return "보너스 번호가 1~45 범위를 벗어남"
        if (d.bonus in d.numbers) return "보너스 번호가 본번호와 중복"
        return ""
    }

    private fun sameResult(a: Draw, b: Draw) = a.numbers == b.numbers && a.bonus == b.bonus && a.drawDate == b.drawDate

    fun toDto(d: Draw) = DrawDto(d.round, d.drawDate.toString(), d.numbers, d.bonus, d.checkedAt.toString(), d.prize?.let(::toPrizeDto))
}
