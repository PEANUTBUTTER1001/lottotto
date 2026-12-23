package kr.lottotto.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kr.lottotto.app.data.draw.DrawData
import kr.lottotto.app.data.saved.SavedBundle
import kr.lottotto.app.data.saved.SavedPick
import kr.lottotto.app.data.saved.SavedTicket
import kr.lottotto.app.data.settings.AppSettings
import kr.lottotto.app.domain.DrawStatus
import kr.lottotto.app.ui.draws.DrawDetailScreen
import kr.lottotto.app.ui.draws.DrawsScreen
import kr.lottotto.app.ui.generate.GenerateScreen
import kr.lottotto.app.ui.home.HomeScreen
import kr.lottotto.app.ui.kit.Ic
import kr.lottotto.app.ui.kit.BtnStyle
import kr.lottotto.app.ui.kit.LButton
import kr.lottotto.app.ui.kit.IconBtn
import kr.lottotto.app.ui.kit.LIcon
import kr.lottotto.app.ui.kit.TextBtn
import kr.lottotto.app.ui.manual.ManualScreen
import kr.lottotto.app.ui.saved.SavedScreen
import kr.lottotto.app.ui.scan.ScanScreen
import kr.lottotto.app.ui.settings.SettingsScreen
import kr.lottotto.app.ui.settings.openNotifySettings
import kr.lottotto.app.ui.theme.Dimens
import kr.lottotto.app.ui.theme.LottoType
import kr.lottotto.app.ui.theme.lc
import kr.lottotto.app.ui.ticket.MyTicketScreen
import kr.lottotto.app.ui.ticket.RecordsScreen
import kr.lottotto.app.ui.ticket.TicketScreen
import java.time.Instant

/** 화면 공통 입력값. */
data class Env(
    val vm: AppViewModel,
    val ui: UiState,
    val draws: DrawData,
    val saved: List<SavedPick>,
    val bundles: List<SavedBundle>,
    val tickets: List<SavedTicket>,
    val settings: AppSettings,
    val online: Boolean,
    val now: Instant,
) {
    val status: DrawStatus get() = DrawStatus.resolve(draws.loaded, draws.latest, draws.error, now)
}

@Composable
fun LottottoRoot(vm: AppViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val draws by vm.draws.collectAsStateWithLifecycle()
    val saved by vm.saved.collectAsStateWithLifecycle()
    val bundles by vm.bundles.collectAsStateWithLifecycle()
    val tickets by vm.tickets.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val online by vm.online.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val env = Env(vm, ui, draws, saved, bundles, tickets, settings, online, now)

    // 화면이 보일 때만 자동 조회하고, 다시 보이면 자동 조회 횟수를 초기화한다 (ADR-010 보완)
    LifecycleStartEffect(vm) {
        vm.onForeground()
        onStopOrDispose { vm.onBackground() }
    }

    BackHandler(enabled = ui.dialog != null || ui.sheet != null || ui.stack.size > 1) {
        when {
            ui.dialog != null -> vm.closeDialog()
            ui.sheet != null -> vm.closeSheet()
            else -> vm.back()
        }
    }

    val snackHost = remember { SnackbarHostState() }
    val ctx = LocalContext.current
    LaunchedEffect(ui.snack?.id) {
        val s = ui.snack ?: return@LaunchedEffect
        val r = snackHost.showSnackbar(s.text, s.actionLabel, withDismissAction = false, duration = if (s.action != null) SnackbarDuration.Long else SnackbarDuration.Short)
        vm.onSnackResult(s.id, r == SnackbarResult.ActionPerformed)
        if (r == SnackbarResult.ActionPerformed && s.action == SnackAction.NotifySettings) openNotifySettings(ctx)
    }

    val holder = rememberSaveableStateHolder()
    val route = ui.route
    Box(Modifier.fillMaxSize().background(if (route == Route.Scan) androidx.compose.ui.graphics.Color(0xFF0D0E11) else lc.bg)) {
        if (route == Route.Scan) {
            ScanScreen(env)
        } else {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                AppBar(env)
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    holder.SaveableStateProvider(routeKey(route, ui.vaultTab)) {
                        when (route) {
                            Route.Manual -> ManualScreen(env) // 하단 고정 버튼이 있어 자체 스크롤
                            Route.Generate -> GenerateScreen(env) // 번호 가운데 + 하단 고정 버튼, 자체 스크롤
                            else -> {
                                val scroll = rememberScrollState()
                                if (route == Route.Draws) {
                                    // 무한 스크롤: 끝에서 화면 하나 남짓 남으면 지난 회차를 더 붙인다.
                                    // 내용 높이(maxValue)가 바뀔 때도 다시 판단해 짧은 목록에서 멈추지 않게 한다.
                                    val near = with(LocalDensity.current) { 800.dp.roundToPx() }
                                    LaunchedEffect(scroll) {
                                        snapshotFlow { (scroll.maxValue - scroll.value < near) to scroll.maxValue }
                                            .collect { (atEnd, _) -> if (atEnd) vm.drawsMore() }
                                    }
                                }
                                Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(start = Dimens.gutter, end = Dimens.gutter, top = 4.dp, bottom = 24.dp)) {
                                    when (route) {
                                        Route.Home -> HomeScreen(env)
                                        Route.Generate -> GenerateScreen(env)
                                        Route.Saved -> SavedScreen(env)
                                        Route.Draws -> DrawsScreen(env)
                                        is Route.DrawDetail -> DrawDetailScreen(env, route.round)
                                        Route.Settings -> SettingsScreen(env)
                                        Route.TicketResult -> TicketScreen(env)
                                        is Route.MyTicket -> MyTicketScreen(env, route.id)
                                        Route.Records -> RecordsScreen(env)
                                        else -> Unit
                                    }
                                }
                            }
                        }
                    }
                    if (route == Route.Draws && draws.refreshing && draws.error == null) {
                        LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.TopCenter), color = lc.primary)
                    }
                }
                // 화면 주 동작은 내용 길이와 상관없이 하단 탭 바로 위에 고정
                if (route.hasPinnedAction) {
                    Column(Modifier.fillMaxWidth().background(lc.bg)) {
                        HorizontalDivider(color = lc.line)
                        val m = Modifier.fillMaxWidth().padding(horizontal = Dimens.gutter, vertical = 10.dp)
                        if (route == Route.Home) {
                            LButton("번호 뽑기", vm::quickPick, m, style = BtnStyle.PRIMARY, icon = Ic.DICE, large = true)
                        } else when (ui.vaultTab) {
                            VaultTab.PICKS -> LButton("번호 직접 저장", vm::openManualSave, m, style = BtnStyle.TONAL, icon = Ic.PENCIL, large = true)
                            VaultTab.GAMES -> LButton("게임 직접 저장", { vm.openManual(game = true) }, m, style = BtnStyle.TONAL, icon = Ic.PENCIL, large = true)
                            VaultTab.TICKETS -> LButton("용지 저장", { vm.openScan(ScanMode.SAVE) }, m, style = BtnStyle.PRIMARY, icon = Ic.QR, large = true)
                        }
                    }
                }
                if (route.showsNav) NavBar(env)
            }
        }
        SnackbarHost(snackHost, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = if (route.hasPinnedAction) 164.dp else if (route.showsNav) 84.dp else 16.dp))
        Overlays(env)
        Announcer(ui.announce)
    }
}

private fun routeKey(r: Route, tab: VaultTab): String = when (r) {
    is Route.DrawDetail -> "draw-${r.round}"
    is Route.MyTicket -> "ticket-${r.id}"
    Route.Saved -> "saved-$tab" // 칸마다 스크롤 위치를 따로 기억
    else -> r.toString()
}

@Composable
private fun AppBar(env: Env) {
    val r = env.ui.route
    val title = when (r) {
        Route.Home -> null
        Route.Saved -> "보관함"
        Route.Draws -> "당첨번호"
        Route.Settings -> "설정"
        Route.Generate -> "번호 뽑기"
        is Route.DrawDetail -> "${r.round}회 당첨번호"
        Route.Manual -> when (env.ui.manual?.mode) {
            ManualMode.GAME -> "게임 직접 저장"
            ManualMode.SAVE -> "용지 직접 입력"
            else -> "직접 입력"
        }
        is Route.MyTicket -> "내 용지"
        Route.Records -> "구매·당첨 기록"
        Route.TicketResult -> "복권 확인 결과"
        Route.Scan -> ""
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(start = if (r.isRoot) Dimens.gutter else 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!r.isRoot) IconBtn(Ic.BACK, "뒤로", { env.vm.back() })
        if (title == null) {
            AppIcon(30.dp)
            Spacer(Modifier.width(8.dp))
            InkCenteredText("로또또", Modifier.weight(1f).semantics { heading() }, LottoType.h1)
            TextBtn("도움말", { env.vm.openDoc(DocName.HELP) }, icon = Ic.HELP)
        } else {
            Text(title, Modifier.weight(1f).semantics { heading() }, style = LottoType.title, color = lc.text)
            if (r == Route.Draws) {
                TextBtn("새로 확인", { env.vm.refresh() }, icon = Ic.REFRESH, enabled = !env.draws.refreshing && env.online)
            }
        }
    }
}

@Composable
private fun NavBar(env: Env) {
    val items = listOf(Triple(Route.Home, "홈", Ic.HOME), Triple(Route.Saved, "보관함", Ic.BOOKMARK), Triple(Route.Draws, "당첨번호", Ic.DRAWS), Triple(Route.Settings, "설정", Ic.TUNE))
    Column(Modifier.fillMaxWidth().background(lc.surface)) {
        HorizontalDivider(color = lc.line)
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 4.dp)) {
            items.forEach { (route, label, icon) ->
                val on = env.ui.route.tab == route
                Column(
                    Modifier.weight(1f).heightIn(min = 64.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(Dimens.rMd))
                        .semantics { selected = on; if (on) stateDescription = "현재 화면" }
                        .clickable(role = Role.Tab) { env.vm.nav(route) }
                        .padding(vertical = 4.dp, horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Box(Modifier.width(60.dp).heightIn(min = 32.dp).clip(CircleShape).background(if (on) lc.primarySoft else androidx.compose.ui.graphics.Color.Transparent), contentAlignment = Alignment.Center) {
                        LIcon(icon, tint = if (on) lc.onPrimarySoft else lc.text2)
                    }
                    // 프로토타입 min(기본 글씨, 19px): 글씨를 키워도 탭 이름은 19dp까지만 커지고 잘리지 않는다
                    val fs = androidx.compose.ui.platform.LocalDensity.current.fontScale
                    Text(
                        label,
                        style = LottoType.meta.copy(
                            fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                            fontSize = minOf(LottoType.meta.fontSize.value, 19f / fs).sp,
                            lineHeight = minOf(LottoType.meta.lineHeight.value, 24f / fs).sp,
                            lineBreak = androidx.compose.ui.text.style.LineBreak.Heading,
                        ),
                        color = if (on) lc.text else lc.text2,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

/** 상태 변화 음성 안내 (뽑은 번호·저장·QR 인식 실패·결과 확인). */
@Composable
private fun Announcer(a: Announcement?) {
    if (a == null) return
    Box(Modifier.size(1.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
        Text(a.text + if (a.id % 2 == 0L) "" else "​", color = androidx.compose.ui.graphics.Color.Transparent, fontSize = 1.sp)
    }
}

@Composable
fun Gap(h: Int) = Spacer(Modifier.heightIn(min = h.dp))

/** 런처 아이콘과 같은 모양(배경색 + 전경 벡터, 적응형 아이콘의 보이는 영역 72/108만 표시). 장식용. */
@Composable
private fun AppIcon(size: androidx.compose.ui.unit.Dp) {
    Box(
        Modifier.size(size).clip(androidx.compose.foundation.shape.RoundedCornerShape(size * 0.28f))
            .background(androidx.compose.ui.res.colorResource(kr.lottotto.app.R.color.ic_launcher_background)),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Image(
            androidx.compose.ui.res.painterResource(kr.lottotto.app.R.drawable.ic_launcher_foreground),
            contentDescription = null,
            modifier = Modifier.requiredSize(size * 1.5f),
        )
    }
}

/**
 * 글자 모양(잉크) 자체가 줄 상자 세로 가운데에 오도록 그리는 텍스트.
 * 줄 상자 가운데 정렬만으로는 글꼴마다 한글 글자가 위·아래로 치우쳐 보이므로(기기 글꼴 차이),
 * 기기 글꼴로 실제 글자 윤곽을 재서 그만큼 옮긴다. 아이콘 옆 제목처럼 세로 가운데가 눈에 띄는 곳에 쓴다.
 */
@Composable
private fun InkCenteredText(text: String, modifier: Modifier, style: androidx.compose.ui.text.TextStyle) {
    val density = LocalDensity.current
    val color = lc.text
    // 기기 기본 글꼴·같은 굵기·같은 크기로 글자 윤곽(기준선 기준 위·아래 끝)을 잰다
    val ink = remember(text, style, density) {
        val weight = style.fontWeight?.weight ?: 400
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            textSize = with(density) { style.fontSize.toPx() }
            typeface = if (android.os.Build.VERSION.SDK_INT >= 28) android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, weight, false)
            else if (weight >= 600) android.graphics.Typeface.DEFAULT_BOLD else android.graphics.Typeface.DEFAULT
        }
        android.graphics.Rect().also { paint.getTextBounds(text, 0, text.length, it) }
    }
    var shift by remember(text, style, density) { mutableFloatStateOf(0f) }
    Text(
        text,
        modifier.graphicsLayer { translationY = shift },
        style = style,
        color = color,
        onTextLayout = { r ->
            // 글자 윤곽 가운데 = 기준선 + (윗끝 + 아랫끝) / 2  → 줄 상자 가운데로 옮긴다
            val inkCenter = r.firstBaseline + (ink.top + ink.bottom) / 2f
            shift = r.size.height / 2f - inkCenter
        },
    )
}
