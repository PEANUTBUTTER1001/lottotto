package kr.lottotto.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kr.lottotto.app.AppContainer
import kr.lottotto.app.LottottoApplication
import kr.lottotto.app.data.draw.DrawData
import kr.lottotto.app.data.saved.SavedPick
import kr.lottotto.app.data.settings.FontSetting
import kr.lottotto.app.data.settings.ThemeSetting
import kr.lottotto.app.domain.DrawSchedule
import kr.lottotto.app.domain.DrawStatus
import kr.lottotto.app.domain.FrequencyCalculator
import kr.lottotto.app.domain.FrequencyInfo
import kr.lottotto.app.domain.PickCondition
import kr.lottotto.app.domain.PickFix
import kr.lottotto.app.domain.PickMode
import kr.lottotto.app.domain.PickPlan
import kr.lottotto.app.domain.PickPlanner
import kr.lottotto.app.domain.Ticket
import kr.lottotto.app.domain.MAX_GAMES
import kr.lottotto.app.share.ShareCard
import kr.lottotto.app.ui.format.Fmt
import java.time.Instant

/** 화면 경로 (프로토타입 stack). 루트 4개는 하단 탭. */
sealed interface Route {
    data object Home : Route
    data object Saved : Route
    data object Draws : Route
    data object Settings : Route
    data object Generate : Route
    data class DrawDetail(val round: Int) : Route
    data object Scan : Route
    data object Manual : Route
    data object TicketResult : Route

    val isRoot: Boolean get() = this == Home || this == Saved || this == Draws || this == Settings

    /** 하단 탭을 함께 보여 주는 화면 (탭 화면 + 회차 상세). */
    val showsNav: Boolean get() = isRoot || this is DrawDetail

    /** 하단 탭 위에 주 동작 버튼을 고정하는 화면 (홈: 번호 뽑기, 저장한 번호: 번호 직접 저장). */
    val hasPinnedAction: Boolean get() = this == Home || this == Saved

    /** 하단 탭에서 선택 표시할 탭. */
    val tab: Route? get() = if (this is DrawDetail) Draws else this.takeIf { isRoot }
}

enum class RoundPickKind { COMPARE, MANUAL }
enum class DocName { HELP, PRIVACY, LICENSE, TERMS }
enum class StatsSort { NUM, COUNT }

sealed interface Sheet {
    data object Cond : Sheet
    data class Stats(val mode: PickMode) : Sheet
    data class Share(val card: ShareCard) : Sheet
    data class SavedActions(val id: String) : Sheet
    data class SavedDetail(val id: String) : Sheet
    /** 저장한 번호 탭: 원하는 숫자 6개를 직접 골라 저장. */
    data object ManualSave : Sheet
    data class RoundPick(val kind: RoundPickKind) : Sheet
}

sealed interface Dialog {
    data class Doc(val name: DocName) : Dialog
    data object ConfirmClearAll : Dialog
}

enum class SnackAction { GO_SAVED, UNDO_DELETE }
data class Snack(val id: Long, val text: String, val actionLabel: String? = null, val action: SnackAction? = null)

/** 뽑은 결과. [games]는 1게임 또는 5게임(5회 뽑기), 각 6개 오름차순. */
data class CurrentPick(val games: List<List<Int>>, val cond: PickCondition, val candCount: Int) {
    val numbers: List<Int> get() = games.first()
}

enum class ScanPhase { SCANNING, FOUND, FAIL }
data class ScanUi(val phase: ScanPhase = ScanPhase.SCANNING, val flash: Boolean = false, val attempt: Int = 0)

/** 화면 읽기 안내 (상태 변화 음성 안내). */
data class Announcement(val id: Long, val text: String)

data class UiState(
    val stack: List<Route> = listOf(Route.Home),
    val current: CurrentPick? = null,
    val cond: PickCondition = PickCondition(),
    val pickTarget: PickTarget = PickTarget.INCLUDE,
    val condMsg: String? = null,
    val compareRound: Int? = null,
    val scan: ScanUi = ScanUi(),
    val ticket: Ticket? = null,
    val manual: ManualInput? = null,
    val drawCount: Int = 12,
    /** 직접 저장 시트에서 고른 숫자 (오름차순, 최대 6개). */
    val manualPick: List<Int> = emptyList(),
    val statsSort: StatsSort = StatsSort.NUM,
    val licOpen: Set<Int> = emptySet(),
    val sheet: Sheet? = null,
    val prevSheet: Sheet? = null,
    val dialog: Dialog? = null,
    val snack: Snack? = null,
    val removed: Pair<Int, SavedPick>? = null,
    val ballsAnimKey: Int = 0,
    /** 번호 뽑기 `5회 뽑기` 체크 (다음 뽑기부터 5게임). */
    val fiveGames: Boolean = false,
    /** 자동 조회 5회를 다 쓰고도 결과가 없어 자동 확인을 멈춘 상태 (`새로 확인` 안내 표시). */
    val autoRefreshPaused: Boolean = false,
    val announce: Announcement? = null,
) {
    val route: Route get() = stack.last()
}

/**
 * 앱 전체 화면 상태와 사용자 동작 (프로토타입 S·ACT 1:1 이식).
 * 도메인 계산은 domain/ 순수 함수만 호출하고 재구현하지 않는다.
 */
class AppViewModel(private val c: AppContainer) : ViewModel() {
    private val _ui = MutableStateFlow(UiState())
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    val draws: StateFlow<DrawData> = c.draws.state
    val saved: StateFlow<List<SavedPick>> = c.saved.items
    val settings = c.settings.settings
    val online: StateFlow<Boolean> = c.network.online
    val canRefreshRemote: Boolean get() = c.draws.canRefresh
    val shareLauncher get() = c.share

    /** 회차 일정 판단용 현재 시각 (30초마다 갱신). */
    private val _now = MutableStateFlow(Instant.now())
    val now: StateFlow<Instant> = _now.asStateFlow()

    private var seq = 0L

    /** 자동 조회 규칙: 회차별 최대 5회·10분 간격·화면 보일 때만 (init보다 먼저 초기화돼야 함). */
    private val autoPolicy = AutoRefreshPolicy()

    /** 앱 화면이 사용자에게 보이는지 (`onForeground`·`onBackground`). */
    private var visible = false

    init {
        viewModelScope.launch {
            c.draws.load()
            // 시드·캐시 적재가 끝난 뒤에만 조회 필요 여부를 판단한다 (적재 전에는 회차가 비어 있어 전 구간 조회로 오판)
            autoRefreshTick()
        }
        viewModelScope.launch {
            while (true) {
                delay(30_000)
                _now.value = Instant.now()
                // 추첨 직후 결과가 아직 올라오지 않았으면 10분 간격으로 다시 확인 (회차별 최대 5회)
                autoRefreshTick()
            }
        }
    }

    /** 앱이 화면에 보이기 시작: 자동 조회 횟수를 초기화하고 필요하면 바로 1회 조회한다. */
    fun onForeground() {
        visible = true
        autoPolicy.reset()
        autoRefreshTick()
    }

    /** 앱이 화면에서 사라짐: 자동 조회를 멈춘다. */
    fun onBackground() {
        visible = false
    }

    private fun autoRefreshTick() {
        val d = c.draws.state.value
        if (!visible || !d.loaded || d.refreshing) return
        val now = Instant.now()
        val run = autoPolicy.shouldRun(now, DrawSchedule.scheduledRound(now), c.draws.needsRefresh(), c.network.online.value)
        if (run) {
            autoPolicy.recordAttempt(now)
            viewModelScope.launch {
                c.draws.refresh()
                _now.value = Instant.now()
                syncAutoPaused()
            }
        }
        syncAutoPaused()
    }

    /** 5회를 다 쓰고도 아직 조회가 필요하면 `새로 확인` 안내를 띄운다. 결과가 반영되면 내린다. */
    private fun syncAutoPaused() {
        val paused = autoPolicy.exhausted && c.draws.needsRefresh()
        if (_ui.value.autoRefreshPaused != paused) update { it.copy(autoRefreshPaused = paused) }
    }

    // ---------- 파생 값 ----------
    fun freq(d: DrawData = draws.value): FrequencyInfo? = d.latest?.let { FrequencyCalculator.compute(d.draws, it) }

    fun status(d: DrawData = draws.value, now: Instant = this.now.value): DrawStatus =
        DrawStatus.resolve(d.loaded, d.latest, d.error, now)

    /** 비교·직접 입력 회차 선택지: 발표 전 회차(최신 반영 다음 ~ 다음 추첨) + 확정 회차 최신순. */
    fun roundOptions(d: DrawData = draws.value): List<Int> {
        val latest = d.latest ?: return listOf(DrawSchedule.nextRound(now.value))
        val next = maxOf(DrawSchedule.nextRound(now.value), latest + 1)
        return (next downTo latest + 1).toList() + d.draws.keys.sortedDescending()
    }

    private fun update(f: (UiState) -> UiState) = _ui.update(f)
    private fun say(text: String) = update { it.copy(announce = Announcement(++seq, text)) }
    private fun snack(text: String, label: String? = null, action: SnackAction? = null) =
        update { it.copy(snack = Snack(++seq, text, label, action), announce = Announcement(seq, text)) }

    // ---------- 내비게이션 ----------
    fun nav(root: Route) = update { it.copy(stack = listOf(root), sheet = null, prevSheet = null) }
    fun back(): Boolean {
        val s = _ui.value
        if (s.stack.size <= 1) return false
        update { it.copy(stack = it.stack.dropLast(1)) }
        return true
    }
    private fun push(r: Route) = update { it.copy(stack = it.stack + r) }
    private fun replaceTop(r: Route) = update { it.copy(stack = it.stack.dropLast(1) + r) }

    // ---------- 번호 뽑기 ----------
    private val gameCount: Int get() = if (_ui.value.fiveGames) MAX_GAMES else 1

    /**
     * [count]게임을 뽑는다. 같은 조합이 겹치지 않게 몇 번 다시 뽑고, 조건상 조합이 모자라면 겹침을 허용한다.
     */
    private fun makePick(cond: PickCondition, count: Int = gameCount): CurrentPick? {
        val info = freq() ?: FrequencyCalculator.compute(emptyMap(), 0, 0)
        val plan = PickPlanner.plan(cond, info) as? PickPlan.Ready ?: return null
        val games = mutableListOf<List<Int>>()
        var tries = 0
        while (games.size < count) {
            val g = PickPlanner.pick(cond, plan)
            if (g !in games || ++tries > 20) games += g
        }
        return CurrentPick(games, cond, plan.base.size)
    }

    private fun announce(p: CurrentPick) =
        say(if (p.games.size == 1) "뽑은 번호 " + p.numbers.joinToString(", ") else p.games.mapIndexed { i, g -> "${Fmt.GAME_LETTERS[i]}게임 " + g.joinToString(", ") }.joinToString(". "))

    fun quickPick() {
        val p = makePick(PickCondition()) ?: return
        update { it.copy(current = p, ballsAnimKey = it.ballsAnimKey + 1, stack = if (it.route == Route.Generate) it.stack else it.stack + Route.Generate) }
        announce(p)
    }

    fun regen() {
        val cur = _ui.value.current ?: return
        val p = makePick(cur.cond)
        if (p == null) {
            val r = makePick(PickCondition()) ?: return
            update { it.copy(current = r, ballsAnimKey = it.ballsAnimKey + 1) }
            snack("지금 조건으로는 뽑을 수 없어 무작위로 뽑았습니다")
            return
        }
        update { it.copy(current = p, ballsAnimKey = it.ballsAnimKey + 1) }
        announce(p)
    }

    /** `5회 뽑기` 체크: 체크 상태만 바꾼다. 화면 번호는 그대로이고 `다시 뽑기`부터 게임 수가 반영된다. */
    fun toggleFiveGames() {
        val on = !_ui.value.fiveGames
        update { it.copy(fiveGames = on) }
        say(if (on) "다음 뽑기부터 5게임" else "다음 뽑기부터 1게임")
    }

    fun openCond() {
        val base = _ui.value.current?.cond ?: _ui.value.cond
        val held = freq()?.held != false
        val cond = if (held && base.mode != PickMode.RANDOM) base.copy(mode = PickMode.RANDOM) else base
        // 숫자판은 항상 '꼭 넣기'로 시작 (지난번 '빼기'가 남아 첫 탭이 반대로 동작하는 실수 방지)
        update { it.copy(cond = cond, condMsg = null, pickTarget = PickTarget.INCLUDE, sheet = Sheet.Cond, prevSheet = null) }
    }

    /** 조건 시트 `처음으로`: 무작위·넣기/빼기 없음·홀짝 끔으로 되돌린다. */
    fun resetCond() = update { it.copy(cond = PickCondition(), condMsg = null, pickTarget = PickTarget.INCLUDE) }

    fun condMode(m: PickMode) = update { it.copy(cond = it.cond.copy(mode = m)) }
    fun pickTarget(t: PickTarget) = update { it.copy(pickTarget = t, condMsg = null) }
    fun toggleNum(n: Int) = update { val r = CondEditor.toggle(it.cond, it.pickTarget, n); it.copy(cond = r.cond, condMsg = r.msg) }
    fun clearPicks() = update { it.copy(cond = it.cond.copy(include = emptyList(), exclude = emptyList()), condMsg = null) }
    fun toggleOddEven() = update { it.copy(cond = it.cond.copy(oddEven = !it.cond.oddEven)) }
    fun condFix(f: PickFix) = update { it.copy(cond = CondEditor.applyFix(it.cond, f)) }

    fun condGenerate() {
        val p = makePick(_ui.value.cond) ?: return
        update { it.copy(current = p, sheet = null, ballsAnimKey = it.ballsAnimKey + 1, stack = if (it.route == Route.Generate) it.stack else it.stack + Route.Generate) }
        announce(p)
    }

    fun openStats(fromCond: Boolean) = update {
        val mode = if (fromCond) it.cond.mode else it.current?.cond?.mode ?: PickMode.RANDOM
        it.copy(prevSheet = if (fromCond) it.sheet else null, sheet = Sheet.Stats(mode))
    }

    fun statsSort(s: StatsSort) = update { it.copy(statsSort = s) }

    /** 이미 저장한 번호(같은 6개)인지. 뽑기 화면의 `저장됨` 표시와 중복 저장 방지에 쓴다. */
    fun isSaved(numbers: List<Int>): Boolean = c.saved.items.value.any { it.numbers.sorted() == numbers.sorted() }

    /** 뽑은 게임을 모두 저장 (이미 저장한 조합은 건너뜀). 저장 목록에서는 A게임이 맨 위에 오도록 역순으로 넣는다. */
    fun saveCurrent() {
        val cur = _ui.value.current ?: return
        val todo = cur.games.filterNot(::isSaved)
        if (todo.isEmpty()) return
        val now = System.currentTimeMillis()
        todo.withIndex().reversed().forEach { (i, g) -> c.saved.add(SavedPick("u${now}_$i", g, now + (todo.size - 1 - i), cur.cond, cur.candCount)) }
        snack(if (todo.size == 1) "저장했습니다" else "${todo.size}게임을 저장했습니다", "보기", SnackAction.GO_SAVED)
    }

    // ---------- 공유 ----------
    fun sharePick(games: List<List<Int>>) {
        val next = DrawSchedule.nextRound(now.value)
        update { it.copy(sheet = Sheet.Share(ShareCard.Pick(games, next, DrawSchedule.drawDate(next))), prevSheet = null) }
    }

    fun shareDraw(round: Int) {
        val d = draws.value.draws[round] ?: return
        update { it.copy(sheet = Sheet.Share(ShareCard.Result(d)), prevSheet = null) }
    }

    fun onShareLaunched(ok: Boolean) {
        closeSheet()
        snack(if (ok) "공유 창을 열었습니다" else "보내기를 열지 못했습니다. 잠시 후 다시 시도해 주세요.")
    }

    // ---------- 종이 복권 확인 ----------
    fun openScan() = update {
        val s = it.copy(scan = ScanUi())
        if (it.route == Route.TicketResult) s.copy(stack = it.stack.dropLast(1) + Route.Scan) else s.copy(stack = it.stack + Route.Scan)
    }

    fun toggleFlash() = update { it.copy(scan = it.scan.copy(flash = !it.scan.flash)) }
    fun scanRetry() = update { it.copy(scan = it.scan.copy(phase = ScanPhase.SCANNING, attempt = it.scan.attempt + 1)) }
    fun scanFail() {
        update { it.copy(scan = it.scan.copy(phase = ScanPhase.FAIL)) }
        say("QR을 읽지 못했습니다")
    }

    fun scanFound(t: Ticket) {
        if (_ui.value.scan.phase == ScanPhase.FOUND) return
        update { it.copy(scan = it.scan.copy(phase = ScanPhase.FOUND), ticket = t) }
        say("QR을 읽었습니다")
        viewModelScope.launch {
            delay(600)
            if (_ui.value.route == Route.Scan) replaceTop(Route.TicketResult)
        }
    }

    fun openManual() = update {
        val m = it.manual ?: ManualInput(round = draws.value.latest ?: DrawSchedule.nextRound(now.value))
        val stack = if (it.route == Route.Scan) it.stack.dropLast(1) + Route.Manual else it.stack + Route.Manual
        it.copy(manual = m, stack = stack)
    }

    fun openRoundPick(kind: RoundPickKind) = update { it.copy(sheet = Sheet.RoundPick(kind), prevSheet = null) }
    fun pickRound(kind: RoundPickKind, r: Int) = update {
        if (kind == RoundPickKind.COMPARE) it.copy(compareRound = r, sheet = null)
        else it.copy(manual = it.manual?.copy(round = r), sheet = null)
    }

    fun manual(f: (ManualInput) -> ManualInput) = update { s -> s.manual?.let { s.copy(manual = f(it)) } ?: s }

    fun manualSubmit() {
        val m = _ui.value.manual ?: return
        if (!m.complete) return
        update { it.copy(ticket = Ticket(m.round, kr.lottotto.app.domain.TicketSource.MANUAL, m.games.map { g -> g.sorted() }), stack = it.stack + Route.TicketResult) }
    }

    // ---------- 당첨번호 ----------
    fun openRound(r: Int) = push(Route.DrawDetail(r))
    /** 지난 회차 12개 더 표시. 더 볼 회차가 없으면 무시 (무한 스크롤에서 반복 호출됨). */
    fun drawsMore() {
        val d = draws.value
        val latest = d.latest ?: return
        val min = d.minRound ?: return
        if (latest - 1 - _ui.value.drawCount >= min) update { it.copy(drawCount = it.drawCount + 12) }
    }
    /** 수동 `새로 확인`: 자동 조회 횟수 제한을 받지 않는다. */
    fun refresh() {
        viewModelScope.launch {
            c.draws.refresh()
            _now.value = Instant.now()
            syncAutoPaused()
            if (c.draws.state.value.error == null) say("당첨번호를 확인했습니다")
        }
    }

    // ---------- 번호 직접 저장 ----------
    fun openManualSave() = update { it.copy(sheet = Sheet.ManualSave, prevSheet = null, manualPick = emptyList()) }

    fun toggleManualPick(n: Int) {
        val cur = _ui.value.manualPick
        when {
            n in cur -> update { it.copy(manualPick = cur - n) }
            cur.size >= 6 -> say("6개를 모두 골랐습니다. 바꾸려면 고른 숫자를 먼저 누르세요")
            else -> {
                update { it.copy(manualPick = (cur + n).sorted()) }
                if (cur.size + 1 == 6) say("6개를 모두 골랐습니다")
            }
        }
    }

    fun clearManualPick() = update { it.copy(manualPick = emptyList()) }

    fun saveManualPick() {
        val nums = _ui.value.manualPick.sorted()
        if (nums.size != 6) return
        if (c.saved.items.value.any { it.numbers.sorted() == nums }) {
            snack("이미 저장한 번호입니다")
            return
        }
        val now = System.currentTimeMillis()
        c.saved.add(SavedPick("u$now", nums, now, manual = true))
        update { it.copy(sheet = null, prevSheet = null, manualPick = emptyList()) }
        snack("저장했습니다")
    }

    fun savedDetail(id: String) = update { it.copy(sheet = Sheet.SavedDetail(id), prevSheet = null) }
    fun savedMenu(id: String) = update { it.copy(sheet = Sheet.SavedActions(id), prevSheet = null) }
    fun deleteSaved(id: String) {
        val r = c.saved.remove(id) ?: return
        update { it.copy(removed = r, sheet = null) }
        snack("삭제했습니다", "되돌리기", SnackAction.UNDO_DELETE)
    }

    fun undoDelete() {
        val r = _ui.value.removed ?: return
        c.saved.restore(r.first, r.second)
        update { it.copy(removed = null, snack = null) }
        say("되돌렸습니다")
    }

    // ---------- 설정 ----------
    fun setTheme(t: ThemeSetting) = c.settings.update { it.copy(theme = t) }
    fun setFont(f: FontSetting) = c.settings.update { it.copy(font = f) }
    fun markCameraAsked() = c.settings.update { it.copy(cameraAsked = true) }
    fun askClearAll() = update { it.copy(dialog = Dialog.ConfirmClearAll) }
    fun clearAll() {
        c.saved.clearAll()
        update { it.copy(dialog = null, removed = null) }
        snack("저장한 번호를 모두 지웠습니다")
    }

    fun openDoc(n: DocName) = update { it.copy(dialog = Dialog.Doc(n)) }
    fun toggleLic(i: Int) = update { it.copy(licOpen = if (i in it.licOpen) it.licOpen - i else it.licOpen + i) }

    // ---------- 오버레이 ----------
    /** 출현 횟수 시트를 조건 시트에서 열었으면 조건 시트로 돌아간다. */
    fun closeSheet() = update {
        if (it.sheet is Sheet.Stats && it.prevSheet != null) it.copy(sheet = it.prevSheet, prevSheet = null)
        else it.copy(sheet = null, prevSheet = null, condMsg = null)
    }

    fun closeDialog() = update { it.copy(dialog = null) }

    fun onSnackResult(id: Long, actionPerformed: Boolean) {
        val s = _ui.value.snack ?: return
        if (s.id != id) return
        update { it.copy(snack = null) }
        if (actionPerformed) when (s.action) {
            SnackAction.GO_SAVED -> nav(Route.Saved)
            SnackAction.UNDO_DELETE -> undoDelete()
            null -> Unit
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as LottottoApplication
                AppViewModel(app.container)
            }
        }
    }
}
