package kr.lottotto.app.domain

/**
 * 빈도 집계 결과. counts는 인덱스 1~45 사용(0은 미사용).
 * held=true면 집계 구간에 누락 회차가 있어 빈도 뽑기를 보류한다 (DATA-001).
 */
data class FrequencyInfo(
    val from: Int,
    val to: Int,
    val missing: List<Int>,
    val counts: IntArray,
) {
    val held: Boolean get() = missing.isNotEmpty()

    override fun equals(other: Any?): Boolean =
        other is FrequencyInfo && from == other.from && to == other.to &&
            missing == other.missing && counts.contentEquals(other.counts)

    override fun hashCode(): Int = 31 * (31 * from + to) + counts.contentHashCode()
}

/** 프로토타입 frequencyInfo·candidatesFor 1:1 이식. */
object FrequencyCalculator {

    /** 최근 [window]회(마지막 반영 회차 기준) 본번호만 집계. 보너스는 제외한다. */
    fun compute(draws: Map<Int, Draw>, latest: Int, window: Int = FREQUENCY_WINDOW): FrequencyInfo {
        val from = maxOf(1, latest - window + 1)
        val counts = IntArray(46)
        val missing = mutableListOf<Int>()
        for (r in from..latest) {
            val d = draws[r]
            if (d == null) {
                missing += r
                continue
            }
            d.numbers.forEach { counts[it]++ }
        }
        return FrequencyInfo(from, latest, missing, counts)
    }

    /** 상위·하위 [size]개 + [size]번째와 출현 횟수가 같은 동점 번호까지 후보로 포함. 결과는 오름차순. */
    fun candidates(mode: PickMode, info: FrequencyInfo, size: Int = CANDIDATE_SIZE): List<Int> {
        if (mode == PickMode.RANDOM) return ALL_NUMBERS
        val sorted = ALL_NUMBERS.sortedWith(
            if (mode == PickMode.HOT) compareBy<Int>({ -info.counts[it] }, { it })
            else compareBy<Int>({ info.counts[it] }, { it }),
        )
        val threshold = info.counts[sorted[size - 1]]
        return ALL_NUMBERS.filter {
            if (mode == PickMode.HOT) info.counts[it] >= threshold else info.counts[it] <= threshold
        }
    }
}
