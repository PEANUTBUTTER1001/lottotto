package kr.lottotto.app.domain

import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate

/** 1~45 전체 번호. */
val ALL_NUMBERS: List<Int> = (1..45).toList()

const val FREQUENCY_WINDOW = 50
const val CANDIDATE_SIZE = 15
const val MAX_INCLUDE = 5
const val MAX_EXCLUDE = 39
const val MAX_GAMES = 5

/** 검증을 통과한 회차 결과 (DATA-001). numbers는 오름차순 6개. */
data class Draw(
    val round: Int,
    val drawDate: LocalDate,
    val numbers: List<Int>,
    val bonus: Int,
    val checkedAt: Instant,
    /** 등위별 당첨 결과. 공식 자료를 받지 못한 회차는 null. */
    val prize: Prize? = null,
)

/** 한 등위의 당첨 결과. 금액 0은 공식 자료에 값이 없음(초기 회차 총 당첨금 등). */
data class PrizeRank(val rank: Int, val winners: Long, val perGame: Long, val total: Long)

/** 회차 당첨 결과 (동행복권 공식 자료). [ranks]는 1~5등 순서. */
data class Prize(
    val ranks: List<PrizeRank>,
    val firstAuto: Int,
    val firstManual: Int,
    val firstSemi: Int,
) {
    /** 1등 자동·수동·반자동 구분이 공식 자료에 있는지 (262회 이전은 없음). */
    val firstByKnown: Boolean get() = ranks[0].winners > 0 && firstAuto + firstManual + firstSemi.toLong() == ranks[0].winners

    companion object {
        /** 등위별 당첨 기준 (공식 표기). */
        val CRITERIA = listOf("6개 번호 일치", "5개 번호 + 보너스 번호 일치", "5개 번호 일치", "4개 번호 일치", "3개 번호 일치")
    }
}

@Serializable
enum class PickMode { RANDOM, HOT, COLD }

/** 번호 뽑기 조건. include·exclude는 오름차순·서로 중복 없음. */
@Serializable
data class PickCondition(
    val mode: PickMode = PickMode.RANDOM,
    val include: List<Int> = emptyList(),
    val exclude: List<Int> = emptyList(),
    val oddEven: Boolean = false,
)

@Serializable
enum class TicketSource { QR, MANUAL }

/** 종이 복권 한 장. [serial]은 QR 끝 번호(같은 용지 중복 저장 방지용), 직접 입력이면 빈 값. */
data class Ticket(
    val round: Int,
    val source: TicketSource,
    val games: List<List<Int>>,
    val serial: String = "",
)
