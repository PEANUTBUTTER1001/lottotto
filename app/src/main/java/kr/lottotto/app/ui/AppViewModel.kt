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
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import kr.lottotto.app.AppContainer
import kr.lottotto.app.LottottoApplication
import kr.lottotto.app.data.draw.DrawData
import kr.lottotto.app.OpenTarget
import kr.lottotto.app.data.backup.Backup
import kr.lottotto.app.data.backup.BackupRead
import kr.lottotto.app.data.backup.VaultItems
import kr.lottotto.app.data.saved.SavedBundle
import kr.lottotto.app.data.saved.SavedPick
import kr.lottotto.app.data.saved.SavedTicket
import kr.lottotto.app.data.settings.FontSetting
import kr.lottotto.app.data.settings.NotifySettings
import kr.lottotto.app.data.settings.ThemeSetting
import kr.lottotto.app.domain.DrawSchedule
import kr.lottotto.app.domain.DrawStatus
import kr.lottotto.app.domain.FrequencyCalculator
import kr.lottotto.app.domain.FrequencyInfo
import kr.lottotto.app.domain.ItemName
import kr.lottotto.app.domain.NotifyPlan
import kr.lottotto.app.domain.PickCondition
import kr.lottotto.app.domain.PickFix
import kr.lottotto.app.domain.PickMode
import kr.lottotto.app.domain.PickPlan
import kr.lottotto.app.domain.PickPlanner
import kr.lottotto.app.domain.Ticket
import kr.lottotto.app.domain.TicketBook
import kr.lottotto.app.domain.TicketQrParser
import kr.lottotto.app.domain.MAX_GAMES
import kr.lottotto.app.share.ShareCard
import kr.lottotto.app.ui.format.Fmt
import java.time.DayOfWeek
import java.time.Instant
import java.time.YearMonth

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
    /** 저장한 용지 한 장. */
    data class MyTicket(val id: String) : Route
    /** 월별 구매·당첨 기록. */
    data object Records : Route

    val isRoot: Boolean get() = this == Home || this == Saved || this == Draws || this == Settings

    /** 하단 탭을 함께 보여 주는 화면 (탭 화면 + 회차 상세). */
    val showsNav: Boolean get() = isRoot || this is DrawDetail

    /** 하단 탭 위에 주 동작 버튼을 고정하는 화면 (홈: 번호 뽑기, 보관함: 칸마다 저장 버튼). */
    val hasPinnedAction: Boolean get() = this == Home || this == Saved

    /** 하단 탭에서 선택 표시할 탭. */
    val tab: Route? get() = if (this is DrawDetail) Draws else this.takeIf { isRoot }
}

/** 보관함 칸: 번호(6개 한 줄) · 게임(최대 5게임 묶음) · 내 용지(구매한 복권). */
enum class VaultTab { PICKS, GAMES, TICKETS }

enum class RoundPickKind { COMPARE, MANUAL }
enum class DocName { HELP, PRIVACY, LICENSE, TERMS }
enum class StatsSort { NUM, COUNT }

sealed interface Sheet {
    data object Cond : Sheet
    data class Stats(val mode: PickMode) : Sheet
    data class Share(val card: ShareCard) : Sheet
    data class SavedActions(val id: String) : Sheet
    data class SavedDetail(val id: String) : Sheet
    data class BundleActions(val id: String) : Sheet
    /** 번호·게임 이름 정하기. */
    data class Name(val tab: VaultTab, val id: String) : Sheet
    data object BuyTime : Sheet
    /** 원하는 숫자 6개를 직접 골라 저장. */
    data object ManualSave : Sheet
    data class RoundPick(val kind: RoundPickKind) : Sheet
}

sealed interface Dialog {
    data class Doc(val name: DocName) : Dialog
    data class ConfirmClear(val tab: VaultTab) : Dialog
    data class ConfirmRestore(val file: BackupRead.Ready) : Dialog
}

sealed interface SnackAction {
    data class GoVault(val tab: VaultTab) : SnackAction
    data class SetName(val tab: VaultTab, val id: String) : SnackAction
    data object UndoDelete : SnackAction
    data object NotifySettings : SnackAction
}

/** 되돌릴 수 있는 삭제 (원래 위치, 항목). */
sealed interface Removed {
    data class Pick(val index: Int, val item: SavedPick) : Removed
    data class Bundle(val index: Int, val item: SavedBundle) : Removed
    data class MyTicket(val index: Int, val item: SavedTicket) : Removed
}
data class Snack(val id: Long, val text: String, val actionLabel: String? = null, val action: SnackAction? = null)

/** 뽑은 결과. [games]는 1게임 또는 5게임(5회 뽑기), 각 6개 오름차순. */
data class CurrentPick(val games: List<List<Int>>, val cond: PickCondition, val candCount: Int) {
    val numbers: List<Int> get() = games.first()
}

enum class ScanPhase { SCANNING, FOUND, FAIL }
enum class ScanMode { CHECK, SAVE }
data class ScanToast(val text: String, val good: Boolean)

/** [added]: 이번 연속 촬영에서 저장한 용지(저장 순서). */
data class ScanUi(
    val phase: ScanPhase = ScanPhase.SCANNING,
    val flash: Boolean = false,
    val attempt: Int = 0,
    val mode: ScanMode = ScanMode.CHECK,
    val added: List<String> = emptyList(),
    val toast: ScanToast? = null,
)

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
    /** 열린 시트 안에 보여 줄 안내 (시트에 가려지는 아래쪽 안내 대신). */
    val sheetMsg: String? = null,
    val statsSort: StatsSort = StatsSort.NUM,
    val licOpen: Set<Int> = emptySet(),
    val sheet: Sheet? = null,
    val prevSheet: Sheet? = null,
    val dialog: Dialog? = null,
    val snack: Snack? = null,
    val removed: Removed? = null,
    val vaultTab: VaultTab = VaultTab.PICKS,
    /** 구매·당첨 기록에서 펼친 달. */
    val openMonths: Set<YearMonth> = emptySet(),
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
    val bundles: StateFlow<List<SavedBundle>> = c.bundles.items
    val tickets: StateFlow<List<SavedTicket>> = c.tickets.items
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
            c.draws.ensureLoaded()
            // 시드·캐시 적재가 끝난 뒤에만 조회 필요 여부를 판단한다 (적재 전에는 회차가 비어 있어 전 구간 조회로 오판)
            autoRefreshTick()
        }
        // 화면에서 본 결과는 알림으로 다시 보내지 않는다 (R15)
        viewModelScope.launch { c.draws.state.collect { d -> if (visible) d.latest?.let(c.jobs::markSeen) } }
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
        c.jobs.appVisible = true
        draws.value.latest?.let(c.jobs::markSeen)
        _now.value = Instant.now()
        autoPolicy.reset()
        autoRefreshTick()
    }

    /** 앱이 화면에서 사라짐: 자동 조회를 멈춘다. */
    fun onBackground() {
        visible = false
        c.jobs.appVisible = false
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
    private fun isSaved(numbers: List<Int>): Boolean = c.saved.items.value.any { it.numbers.sorted() == numbers.sorted() }
    private fun isSavedBundle(games: List<List<Int>>): Boolean = c.bundles.items.value.any { TicketBook.sameGames(it.games, games) }

    private fun newId() = "u${System.currentTimeMillis()}_${++seq}"
    private fun saveFailed() = snack(SAVE_FAILED)
    private fun sheetFail(text: String) = update { it.copy(sheetMsg = text, announce = Announcement(++seq, text)) }

    /** 뽑은 번호 저장: 1게임은 번호 칸, 5게임은 게임 칸에 한 묶음으로 (R2). */
    fun saveCurrent() {
        val cur = _ui.value.current ?: return
        val now = System.currentTimeMillis()
        if (cur.games.size == 1) {
            if (isSaved(cur.numbers)) return
            if (!c.saved.add(SavedPick(newId(), cur.numbers, now, cur.cond, cur.candCount))) return saveFailed()
            snack("번호에 저장했습니다", "보기", SnackAction.GoVault(VaultTab.PICKS))
        } else {
            if (isSavedBundle(cur.games)) return
            if (!c.bundles.add(SavedBundle(newId(), cur.games, now, cur.cond, cur.candCount))) return saveFailed()
            snack("${cur.games.size}게임을 통째로 저장했습니다", "보기", SnackAction.GoVault(VaultTab.GAMES))
        }
    }

    /** 게임 칸이 비었을 때: 무작위 5게임을 뽑는다. */
    fun quickFive() {
        update { it.copy(fiveGames = true) }
        quickPick()
    }

    // ---------- 보관함 ----------
    fun vaultTab(t: VaultTab) = update { it.copy(vaultTab = t) }
    fun openVault(t: VaultTab) {
        vaultTab(t)
        nav(Route.Saved)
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
    fun openScan(mode: ScanMode = ScanMode.CHECK) = update {
        lastRaw = null
        val s = it.copy(scan = ScanUi(mode = mode))
        if (it.route == Route.TicketResult) s.copy(stack = it.stack.dropLast(1) + Route.Scan) else s.copy(stack = it.stack + Route.Scan)
    }

    fun toggleFlash() = update { it.copy(scan = it.scan.copy(flash = !it.scan.flash)) }
    fun scanRetry() {
        lastRaw = null // 같은 QR을 다시 비춰도 읽은 결과를 안내한다
        update { it.copy(scan = it.scan.copy(phase = ScanPhase.SCANNING, attempt = it.scan.attempt + 1, toast = null)) }
    }
    fun scanFail() {
        update { it.copy(scan = it.scan.copy(phase = ScanPhase.FAIL)) }
        say("QR을 읽지 못했습니다")
    }

    /** 직전에 처리한 QR과 마지막으로 본 시각. 같은 용지가 화면에 남아 있는 동안 되풀이해 처리하지 않는다. */
    private var lastRaw: String? = null
    private var lastRawAt = 0L

    /** 촬영한 QR 글자 처리. 해석한 뒤 원문은 저장하지 않는다. */
    fun scanRaw(raw: String) {
        val s = _ui.value.scan
        if (s.phase != ScanPhase.SCANNING) return
        if (s.mode == ScanMode.SAVE) {
            val at = System.currentTimeMillis()
            val repeated = raw == lastRaw && at - lastRawAt < SAME_QR_MS
            lastRaw = raw
            lastRawAt = at
            if (repeated) return
        }
        // 아직 판매하지 않은 회차는 잘못 읽은 것으로 본다 (R13)
        val t = TicketQrParser.parse(raw)?.takeIf { it.round <= DrawSchedule.nextRound(Instant.now()) } ?: return scanFail()
        if (s.mode == ScanMode.SAVE) scanSave(t) else scanFound(t)
    }

    /** 연속 촬영: 저장하고 결과를 잠깐 보여 준 뒤 다음 용지를 기다린다 (R7). */
    private fun scanSave(t: Ticket) {
        val saved = c.tickets.items.value
        val id = newId()
        val (toast, added) = when {
            TicketBook.isDuplicate(t, saved.map(SavedTicket::toTicket)) -> ScanToast("이미 저장한 용지입니다", false) to null
            !c.tickets.add(SavedTicket(id, t.round, t.games, t.source, t.serial, System.currentTimeMillis())) -> ScanToast("저장하지 못했습니다", false) to null
            else -> {
                val r = TicketBook.judge(t.games, draws.value.draws[t.round])
                ScanToast("${t.round}회 ${t.games.size}게임을 저장했습니다" + (r?.let { "\n" + Fmt.tallyWithAmount(it.tally) } ?: ""), true) to id
            }
        }
        update { it.copy(scan = it.scan.copy(phase = ScanPhase.FOUND, toast = toast, added = if (added != null) it.scan.added + added else it.scan.added)) }
        say(toast.text)
        viewModelScope.launch {
            delay(1_900)
            if (_ui.value.route == Route.Scan && _ui.value.scan.phase == ScanPhase.FOUND) update { it.copy(scan = it.scan.copy(phase = ScanPhase.SCANNING, toast = null)) }
        }
    }

    /** `방금 것 취소`: 마지막으로 저장한 용지를 뺀다. */
    fun scanUndo() {
        val id = _ui.value.scan.added.lastOrNull() ?: return
        if (c.tickets.remove(id) == null && c.tickets.find(id) != null) return saveFailed()
        update { it.copy(scan = it.scan.copy(added = it.scan.added.dropLast(1), toast = null)) }
        say("방금 저장한 용지를 취소했습니다")
    }

    fun scanDone() {
        val n = _ui.value.scan.added.size
        openVault(VaultTab.TICKETS)
        snack("용지 ${n}장을 저장했습니다")
    }

    /** 확인 결과 화면의 `이 용지 저장` (R8). */
    fun saveChecked() {
        val t = _ui.value.ticket ?: return
        if (ticketSaved(t)) return
        if (!c.tickets.add(SavedTicket(newId(), t.round, t.games, t.source, t.serial, System.currentTimeMillis()))) return saveFailed()
        snack("용지를 저장했습니다", "보기", SnackAction.GoVault(VaultTab.TICKETS))
    }

    fun ticketSaved(t: Ticket): Boolean = TicketBook.isDuplicate(t, c.tickets.items.value.map(SavedTicket::toTicket))

    // ---------- 내 용지 ----------
    fun openTicket(id: String) = push(Route.MyTicket(id))
    fun openRecords() = push(Route.Records)
    fun toggleMonth(m: YearMonth) = update { it.copy(openMonths = if (m in it.openMonths) it.openMonths - m else it.openMonths + m) }

    /** 당첨금 수령 표시·되돌리기 (R10). */
    fun setClaimed(id: String, on: Boolean) {
        if (!c.tickets.update(id) { it.copy(claimedAtEpochMs = if (on) System.currentTimeMillis() else null) }) return saveFailed()
        say(if (on) "수령 완료로 표시했습니다" else "받기 전으로 되돌렸습니다")
    }

    fun deleteTicket(id: String) {
        val r = c.tickets.remove(id) ?: return deleteFailed()
        update { it.copy(removed = Removed.MyTicket(r.first, r.second)) }
        back()
        snack("용지를 삭제했습니다", "되돌리기", SnackAction.UndoDelete)
    }

    private fun scanFound(t: Ticket) {
        if (_ui.value.scan.phase == ScanPhase.FOUND) return
        update { it.copy(scan = it.scan.copy(phase = ScanPhase.FOUND), ticket = t) }
        say("QR을 읽었습니다")
        viewModelScope.launch {
            delay(600)
            if (_ui.value.route == Route.Scan) replaceTop(Route.TicketResult)
        }
    }

    /** 직접 입력. 촬영 화면에서 열면 그 쓰임(바로 확인·용지 저장)을 이어받고, 고른 숫자가 있으면 이어서 쓴다. 비어 있으면 지난 회차가 남지 않게 새로 시작한다. */
    fun openManual(game: Boolean = false) = update {
        val mode = when {
            game -> ManualMode.GAME
            it.route == Route.Scan && it.scan.mode == ScanMode.SAVE -> ManualMode.SAVE
            else -> ManualMode.CHECK
        }
        val next = DrawSchedule.nextRound(now.value)
        val m = it.manual?.takeIf { x -> x.mode == mode && x.games.any(List<Int>::isNotEmpty) } ?: when (mode) {
            ManualMode.GAME -> ManualInput(round = next, games = List(MAX_GAMES) { emptyList() }, mode = mode)
            ManualMode.SAVE -> ManualInput(round = next, mode = mode)
            ManualMode.CHECK -> ManualInput(round = draws.value.latest ?: next)
        }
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
        when (m.mode) {
            ManualMode.GAME -> return saveManualGames(m)
            ManualMode.SAVE -> return saveManualTicket(m)
            ManualMode.CHECK -> Unit
        }
        update { it.copy(ticket = Ticket(m.round, kr.lottotto.app.domain.TicketSource.MANUAL, m.games.map { g -> g.sorted() }), stack = it.stack + Route.TicketResult) }
    }

    private fun saveManualGames(m: ManualInput) {
        if (isSavedBundle(m.filled)) return snack("이미 저장한 게임입니다")
        val id = newId()
        if (!c.bundles.add(SavedBundle(id, m.filled, System.currentTimeMillis(), manual = true))) return saveFailed()
        update { it.copy(manual = null) }
        openVault(VaultTab.GAMES)
        snack("${m.filled.size}게임을 저장했습니다", "이름 정하기", SnackAction.SetName(VaultTab.GAMES, id))
    }

    private fun saveManualTicket(m: ManualInput) {
        val t = Ticket(m.round, kr.lottotto.app.domain.TicketSource.MANUAL, m.filled)
        if (ticketSaved(t)) return snack("이미 저장한 용지입니다")
        if (!c.tickets.add(SavedTicket(newId(), t.round, t.games, t.source, savedAtEpochMs = System.currentTimeMillis()))) return saveFailed()
        update { it.copy(manual = null) }
        openVault(VaultTab.TICKETS)
        snack("용지 1장을 저장했습니다")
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
    fun openManualSave() = update { it.copy(sheet = Sheet.ManualSave, prevSheet = null, manualPick = emptyList(), sheetMsg = null) }

    fun toggleManualPick(n: Int) {
        val cur = _ui.value.manualPick
        when {
            n in cur -> update { it.copy(manualPick = cur - n, sheetMsg = null) }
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
        if (isSaved(nums)) return sheetFail("이미 저장한 번호입니다")
        val id = newId()
        if (!c.saved.add(SavedPick(id, nums, System.currentTimeMillis(), manual = true))) return sheetFail(SAVE_FAILED)
        update { it.copy(sheet = null, prevSheet = null, manualPick = emptyList()) }
        snack("번호에 저장했습니다", "이름 정하기", SnackAction.SetName(VaultTab.PICKS, id))
    }

    fun savedDetail(id: String) = update { it.copy(sheet = Sheet.SavedDetail(id), prevSheet = null) }
    fun savedMenu(id: String) = update { it.copy(sheet = Sheet.SavedActions(id), prevSheet = null) }
    fun deleteSaved(id: String) {
        val r = c.saved.remove(id) ?: return deleteFailed()
        update { it.copy(removed = Removed.Pick(r.first, r.second), sheet = null) }
        snack("삭제했습니다", "되돌리기", SnackAction.UndoDelete)
    }

    fun bundleMenu(id: String) = update { it.copy(sheet = Sheet.BundleActions(id), prevSheet = null) }
    fun deleteBundle(id: String) {
        val r = c.bundles.remove(id) ?: return deleteFailed()
        update { it.copy(removed = Removed.Bundle(r.first, r.second), sheet = null) }
        snack("게임을 삭제했습니다", "되돌리기", SnackAction.UndoDelete)
    }

    private fun deleteFailed() = snack("삭제하지 못했습니다. 잠시 후 다시 시도해 주세요.")

    // ---------- 이름 ----------
    fun openName(tab: VaultTab, id: String) = update { it.copy(sheet = Sheet.Name(tab, id), prevSheet = null, snack = null, sheetMsg = null) }

    /** 이름 저장. 비우면 이름을 지운다 (R5). */
    fun saveName(tab: VaultTab, id: String, raw: String) {
        val v = ItemName.clean(raw)
        val had = if (tab == VaultTab.GAMES) c.bundles.find(id)?.name else c.saved.find(id)?.name
        val ok = v == had || if (tab == VaultTab.GAMES) c.bundles.update(id) { it.copy(name = v) } else c.saved.update(id) { it.copy(name = v) }
        if (!ok) return sheetFail(SAVE_FAILED)
        update { it.copy(sheet = null, prevSheet = null, sheetMsg = null) }
        if (v != had) snack(if (v != null) "이름을 저장했습니다" else "이름을 지웠습니다")
    }

    fun undoDelete() {
        val r = _ui.value.removed ?: return
        val ok = when (r) {
            is Removed.Pick -> c.saved.restore(r.index, r.item)
            is Removed.Bundle -> c.bundles.restore(r.index, r.item)
            is Removed.MyTicket -> c.tickets.restore(r.index, r.item)
        }
        if (!ok) return saveFailed()
        update { it.copy(removed = null, snack = null) }
        say("되돌렸습니다")
    }

    // ---------- 설정 ----------
    fun setTheme(t: ThemeSetting) = c.settings.update { it.copy(theme = t) }
    fun setFont(f: FontSetting) = c.settings.update { it.copy(font = f) }
    fun markCameraAsked() = c.settings.update { it.copy(cameraAsked = true) }
    fun askClear(tab: VaultTab) = update { it.copy(dialog = Dialog.ConfirmClear(tab)) }
    fun clear(tab: VaultTab) {
        val (ok, name) = when (tab) {
            VaultTab.PICKS -> c.saved.clearAll() to "번호를"
            VaultTab.GAMES -> c.bundles.clearAll() to "게임을"
            VaultTab.TICKETS -> c.tickets.clearAll() to "용지를"
        }
        update { it.copy(dialog = null, removed = if (ok) null else it.removed) }
        if (ok) snack("저장한 $name 모두 지웠습니다") else deleteFailed()
    }

    // ---------- 알림 ----------
    fun notifyAllowed(): Boolean = c.jobs.notifier.allowed()
    fun markNotifyAsked() = c.settings.update { it.copy(notifyAsked = true) }

    /** 알림 설정을 바꾸고 예약을 맞춘다. */
    fun setNotify(change: (NotifySettings) -> NotifySettings) {
        val before = settings.value.notify
        c.settings.update { it.copy(notify = change(it.notify)) }
        val after = settings.value.notify
        if (before.copy(result = after.result, showNumbers = after.showNumbers) != after) c.jobs.syncBuy()
        if (before.result != after.result) c.jobs.syncResultCheck(androidx.work.ExistingWorkPolicy.REPLACE)
    }

    fun notifyTurnedOn() = snack("알림을 켰습니다")
    fun notifyDenied() = snack("휴대폰에서 알림을 허용해야 받을 수 있습니다", "설정 열기", SnackAction.NotifySettings)
    fun openBuyTime() = update { it.copy(sheet = Sheet.BuyTime, prevSheet = null) }
    fun saveBuyTime(day: Int, hour: Int, minute: Int) {
        if (!NotifyPlan.buyTimeValid(DayOfWeek.of(day), hour, minute)) return
        setNotify { it.copy(dayOfWeek = day, hour = hour, minute = minute) }
        update { it.copy(sheet = null, prevSheet = null) }
        snack("알림 시각을 바꿨습니다")
    }

    fun widgetPinFailed() = snack("휴대폰 첫 화면의 빈 곳을 길게 눌러 위젯에서 로또또를 추가해 주세요")

    // ---------- 백업 ----------
    fun noFileApp() = snack("이 휴대폰에서 파일을 고를 수 있는 앱을 찾지 못했습니다")

    private fun vault() = VaultItems(c.saved.items.value, c.bundles.items.value, c.tickets.items.value)

    /** 만들 내용이 있으면 true. */
    fun canBackup(): Boolean = !vault().isEmpty.also { if (it) snack("보관함이 비어 있습니다") }

    /** 사용자가 고른 위치에 백업 파일을 쓴다 (R21). */
    fun writeBackup(open: () -> java.io.OutputStream?) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val text = Backup.encode(vault(), now)
            val ok = withContext(Dispatchers.IO) {
                try {
                    open()?.use { it.write(text.toByteArray(Charsets.UTF_8)) } != null
                } catch (e: java.io.IOException) {
                    false
                } catch (e: SecurityException) {
                    false
                }
            }
            if (ok) c.settings.update { it.copy(backupAtEpochMs = now) }
            snack(if (ok) "백업 파일을 만들었습니다" else "백업 파일을 만들지 못했습니다. 다른 위치를 골라 주세요.")
        }
    }

    /** 고른 파일을 검사하고, 더할 내용이 있으면 확인 창을 연다. */
    fun readBackup(open: () -> java.io.InputStream?) {
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) {
                try {
                    val bytes = open()?.use { it.readUpTo(MAX_BACKUP_BYTES + 1) }
                    if (bytes == null || bytes.size > MAX_BACKUP_BYTES) BackupRead.Invalid else Backup.read(bytes.toString(Charsets.UTF_8), vault())
                } catch (e: java.io.IOException) {
                    null
                } catch (e: SecurityException) {
                    null
                }
            }
            when (r) {
                null -> snack("파일을 읽지 못했습니다")
                BackupRead.Invalid -> snack("로또또 백업 파일이 아니거나 손상된 파일입니다")
                BackupRead.Newer -> snack("더 새로운 로또또에서 만든 파일입니다. 앱을 업데이트해 주세요.")
                BackupRead.Nothing -> snack("새로 불러올 내용이 없습니다")
                is BackupRead.Ready -> update { it.copy(dialog = Dialog.ConfirmRestore(r)) }
            }
        }
    }

    /** 없는 항목만 더한다. 중간에 저장하지 못하면 앞서 더한 것도 되돌린다. */
    fun restoreBackup(add: VaultItems) {
        val old = vault()
        val ok = c.saved.replaceAll(old.numbers + add.numbers) && c.bundles.replaceAll(old.games + add.games) && c.tickets.replaceAll(old.tickets + add.tickets)
        if (!ok) {
            c.saved.replaceAll(old.numbers)
            c.bundles.replaceAll(old.games)
            c.tickets.replaceAll(old.tickets)
        }
        update { it.copy(dialog = null) }
        if (ok) snack("번호 ${add.numbers.size}개, 게임 ${add.games.size}묶음, 용지 ${add.tickets.size}장을 불러왔습니다") else saveFailed()
    }

    /** 알림·위젯을 눌러 들어온 경우. */
    fun open(target: OpenTarget) {
        update { it.copy(dialog = null) }
        when (target) {
            OpenTarget.HOME -> nav(Route.Home)
            OpenTarget.TICKETS -> openVault(VaultTab.TICKETS)
            OpenTarget.SCAN_SAVE -> {
                openVault(VaultTab.TICKETS)
                openScan(ScanMode.SAVE)
            }
        }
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
        if (actionPerformed) when (val a = s.action) {
            is SnackAction.GoVault -> openVault(a.tab)
            is SnackAction.SetName -> openName(a.tab, a.id)
            SnackAction.UndoDelete -> undoDelete()
            // 휴대폰 설정 화면은 화면 쪽(LottottoRoot)에서 연다
            SnackAction.NotifySettings, null -> Unit
        }
    }

    companion object {
        /** 같은 용지가 화면에서 사라졌다고 보는 시간. */
        private const val SAME_QR_MS = 3_000L
        private const val SAVE_FAILED = "저장하지 못했습니다. 휴대폰 저장 공간을 확인해 주세요."
        private const val MAX_BACKUP_BYTES = 5_000_000

        private fun java.io.InputStream.readUpTo(max: Int): ByteArray {
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(8192)
            while (out.size() < max) {
                val n = read(buf, 0, minOf(buf.size, max - out.size()))
                if (n < 0) break
                out.write(buf, 0, n)
            }
            return out.toByteArray()
        }

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as LottottoApplication
                AppViewModel(app.container)
            }
        }
    }
}
