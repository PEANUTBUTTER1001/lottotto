package kr.lottotto.app.domain

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * 회차 일정 계산 (G1). 1회 추첨 2002-12-07(토) 20:35 KST, 이후 매주 토요일.
 * 프로토타입의 상수(LATEST·NEXT·roundAt)를 실제 시계 기반으로 대체한다.
 */
object DrawSchedule {
    val ZONE: ZoneId = ZoneId.of("Asia/Seoul")
    private val ROUND1: ZonedDateTime = LocalDateTime.of(2002, 12, 7, 20, 35).atZone(ZONE)
    private val WEEK: Duration = Duration.ofDays(7)

    fun drawTime(round: Int): ZonedDateTime = ROUND1.plusWeeks((round - 1).toLong())

    /** 판매 마감: 추첨일 오후 8시. */
    fun saleClose(round: Int): ZonedDateTime = drawTime(round).withHour(20).withMinute(0)

    /** 다음 추첨 회차의 구매 마감까지 남은 시간. 마감 뒤 추첨 전(오후 8시~8시 35분)이면 null. */
    fun saleRemaining(now: Instant): Duration? =
        Duration.between(now, saleClose(nextRound(now)).toInstant()).takeIf { it > Duration.ZERO }

    fun drawDate(round: Int): LocalDate = drawTime(round).toLocalDate()

    /** 추첨 시각이 지난 가장 최근 회차. 1회 추첨 전이면 0. */
    fun scheduledRound(now: Instant): Int {
        val start = ROUND1.toInstant()
        if (now.isBefore(start)) return 0
        return (Duration.between(start, now).toMillis() / WEEK.toMillis()).toInt() + 1
    }

    /** 아직 추첨하지 않은 가장 가까운 회차 (홈 `다음 추첨`). */
    fun nextRound(now: Instant): Int = scheduledRound(now) + 1
}

/** 당첨번호 데이터 표시 상태. 우선순위: Initial > Error > Checking > Ok. */
sealed interface DrawStatus {
    data object Initial : DrawStatus
    data class Error(val message: String) : DrawStatus
    /** 추첨은 끝났지만 [round] 결과가 아직 검증·반영되지 않음. */
    data class Checking(val round: Int) : DrawStatus
    data object Ok : DrawStatus

    companion object {
        fun resolve(loaded: Boolean, latest: Int?, error: String?, now: Instant): DrawStatus {
            if (!loaded) return Initial
            if (latest == null) return Error(error ?: "당첨번호 데이터가 아직 없습니다.")
            if (error != null) return Error(error)
            val scheduled = DrawSchedule.scheduledRound(now)
            return if (scheduled > latest) Checking(latest + 1) else Ok
        }
    }
}
