package kr.lottotto.app.data.draw

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kr.lottotto.app.data.JsonFileStore
import kr.lottotto.app.domain.Draw
import kr.lottotto.app.domain.DrawSchedule
import java.io.IOException
import java.time.Instant

/** 검증 통과 회차 데이터와 갱신 상태. 당첨번호 화면·저장 비교·QR 대조·빈도 집계가 같은 데이터를 쓴다 (AC-013). */
data class DrawData(
    val loaded: Boolean = false,
    val draws: Map<Int, Draw> = emptyMap(),
    val error: String? = null,
    val refreshing: Boolean = false,
    val lastChecked: Instant? = null,
) {
    val latest: Int? get() = draws.keys.maxOrNull()
    val minRound: Int? get() = draws.keys.minOrNull()
    val missing: List<Int> get() = DrawValidator.missingRounds(draws)
    fun has(round: Int) = round in draws
}

class DrawRepository(
    private val seedJson: () -> String?,
    private val cache: JsonFileStore<DrawFile>,
    private val source: DrawSource,
    private val isOnline: () -> Boolean,
    private val clock: () -> Instant = Instant::now,
) {
    private val _state = MutableStateFlow(DrawData())
    val state: StateFlow<DrawData> = _state.asStateFlow()

    val canRefresh: Boolean get() = source.available

    private val loadLock = Mutex()

    /** 화면·알림·위젯 중 먼저 필요한 쪽이 한 번만 적재한다. */
    suspend fun ensureLoaded() = loadLock.withLock { if (!_state.value.loaded) load() }

    /** 번들 시드 + 캐시를 검증해 적재. */
    suspend fun load() = withContext(Dispatchers.IO) {
        val seed = seedJson()?.let { runCatching { JsonFileStore.JSON.decodeFromString(DrawFile.serializer(), it) }.getOrNull() }
        val cached = cache.read()
        val seedOk = DrawValidator.validate(seed?.draws.orEmpty())
        val merged = seedOk.accepted.associateBy { it.round }.toMutableMap()
        val cacheOk = DrawValidator.validate(cached.draws, merged)
        cacheOk.accepted.forEach { merged[it.round] = it }
        val lastChecked = cached.lastChecked?.let { runCatching { Instant.parse(it) }.getOrNull() }
            ?: merged.values.maxByOrNull { it.round }?.checkedAt
        _state.value = DrawData(loaded = true, draws = merged, lastChecked = lastChecked)
    }

    /** 원격 갱신. 실패해도 마지막 검증 데이터는 유지한다. */
    suspend fun refresh() {
        if (_state.value.refreshing) return
        _state.update { it.copy(refreshing = true) }
        try {
            val error = fetchPending()
            _state.update { it.copy(error = error) }
        } finally {
            // 확인 도중 작업이 취소돼도 다음 확인이 막히지 않게 한다
            _state.update { it.copy(refreshing = false) }
        }
    }

    /** 필요한 회차를 받아 반영한다. 실패하면 안내 문구, 성공하면 null. */
    private suspend fun fetchPending(): String? =
        when {
            !isOnline() -> "인터넷에 연결되어 있지 않습니다."
            !source.available -> "새 결과를 받을 주소가 아직 설정되지 않았습니다."
            else -> {
                val range = pendingRange() ?: DrawSchedule.scheduledRound(clock()).coerceAtLeast(1).let { it..it }
                val res = source.fetch(range.first, range.last)
                if (res.isFailure) {
                    "결과를 받는 중 문제가 생겼습니다."
                } else {
                    val current = _state.value.draws
                    val ok = DrawValidator.validate(res.getOrThrow(), current)
                    val merged = current + ok.accepted.associateBy { it.round }
                    val now = clock()
                    _state.update { it.copy(draws = merged, lastChecked = now) }
                    persist(merged, now)
                    null
                }
            }
        }

    /** 새 회차·누락 회차·당첨금이 빠진 최근 회차가 있어 원격 확인이 필요한지. */
    fun needsRefresh(): Boolean = source.available && pendingRange() != null

    /**
     * 확인이 필요한 회차 범위 (한 번의 요청으로 받는다).
     * 추첨이 끝난 회차 중 없는 회차, 그리고 (당첨금 제공 공급원이면) 최근 3회 중 당첨금이 빠진 회차를 포함한다.
     */
    private fun pendingRange(): IntRange? {
        val to = DrawSchedule.scheduledRound(clock())
        if (to < 1) return null
        val draws = _state.value.draws
        val latest = draws.keys.maxOrNull() ?: 0
        val from = buildList {
            if (latest < to) add(latest + 1)
            DrawValidator.missingRounds(draws).firstOrNull()?.let(::add)
            // 당첨금을 주는 공급원일 때만 당첨금이 빠진 최근 회차를 다시 받는다 (운영자 JSON 무한 재조회 방지)
            if (source.providesPrize) ((to - 2).coerceAtLeast(1)..minOf(to, latest)).firstOrNull { draws[it]?.prize == null }?.let(::add)
        }.minOrNull() ?: return null
        return from..to
    }

    private suspend fun persist(draws: Map<Int, Draw>, checked: Instant) = withContext(Dispatchers.IO) {
        try {
            cache.write(DrawFile(draws = draws.values.sortedBy { it.round }.map(DrawValidator::toDto), lastChecked = checked.toString()))
        } catch (e: IOException) {
            // 캐시 저장 실패는 화면 데이터에 영향을 주지 않는다. 다음 실행 시 원격에서 다시 받는다.
            android.util.Log.w("DrawRepository", "회차 캐시 저장 실패", e)
        }
    }
}
