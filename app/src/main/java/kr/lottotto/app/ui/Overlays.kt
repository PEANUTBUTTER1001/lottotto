package kr.lottotto.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog as ComposeDialog
import androidx.compose.ui.window.DialogProperties
import kr.lottotto.app.share.ShareCard
import kr.lottotto.app.ui.format.Fmt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.Box
import kr.lottotto.app.ui.kit.AdaptiveSlotRow
import kr.lottotto.app.ui.generate.CondFooter
import kr.lottotto.app.ui.generate.CondSheet
import kr.lottotto.app.ui.generate.StatsSheet
import kr.lottotto.app.ui.kit.BallRow
import kr.lottotto.app.ui.kit.BallSize
import kr.lottotto.app.ui.kit.BtnStyle
import kr.lottotto.app.ui.kit.Ic
import kr.lottotto.app.ui.kit.IconBtn
import kr.lottotto.app.ui.kit.LButton
import kr.lottotto.app.ui.kit.LIcon
import kr.lottotto.app.ui.kit.Meta
import kr.lottotto.app.ui.kit.StateBox
import kr.lottotto.app.ui.kit.StateKind
import kr.lottotto.app.ui.kit.TextBtn
import kr.lottotto.app.ui.saved.RoundPickSheet
import kr.lottotto.app.ui.saved.BundleActionsSheet
import kr.lottotto.app.ui.saved.NameSheet
import kr.lottotto.app.ui.saved.SavedActionsSheet
import kr.lottotto.app.ui.saved.SavedDetailSheet
import kr.lottotto.app.ui.saved.ManualSaveFooter
import kr.lottotto.app.ui.saved.ManualSaveSheet
import kr.lottotto.app.ui.settings.AppDocs
import kr.lottotto.app.ui.settings.BuyTimeSheet
import kr.lottotto.app.ui.settings.DocBlock
import kr.lottotto.app.ui.theme.LottoType
import kr.lottotto.app.ui.theme.lc
import java.time.Instant

/** 하단 시트·대화상자. 열리면 포커스가 창 안에 머물고 닫으면 원래 화면으로 돌아간다(Material 3 기본 동작). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Overlays(env: Env) {
    val vm = env.vm
    val sheet = env.ui.sheet
    if (sheet != null) {
        val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = vm::closeSheet, sheetState = state, containerColor = lc.surface, scrimColor = lc.scrim) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    val title: @Composable () -> Unit = {
                        Text(sheetTitle(env, sheet), Modifier.semantics { heading() }, style = LottoType.title.copy(lineBreak = PhraseBreak), color = lc.text)
                    }
                    Box(Modifier.weight(1f)) {
                        if (sheet == Sheet.Cond) {
                            // 제목 옆에 다 들어가지 않으면(큰 글씨) '처음으로'를 제목 아래 줄로 내려 제목이 단어 중간에서 잘리지 않게 한다
                            AdaptiveSlotRow(lead = title, control = { TextBtn("처음으로", vm::resetCond, icon = Ic.REFRESH) })
                        } else {
                            title()
                        }
                    }
                    IconBtn(Ic.CLOSE, "닫기", vm::closeSheet)
                }
                // 스크롤 끝 떨림 방지: 끝 늘어남 효과를 끄고, 내용 스크롤 뒤 남은 움직임을 시트(끌어서 닫기)로 넘기지 않는다.
                // 시트 닫기는 손잡이·제목 끌기, 닫기 버튼, 뒤로 가기, 바깥 탭으로 한다.
                val body = Modifier.fillMaxWidth().nestedScroll(KeepScrollInSheet).padding(horizontal = 16.dp).padding(bottom = 16.dp)
                CompositionLocalProvider(LocalOverscrollFactory provides null) {
                    if (sheet is Sheet.RoundPick) {
                        Column(body) { RoundPickSheet(env, sheet.kind) }
                    } else if (sheet == Sheet.ManualSave) {
                        // 용지만 스크롤하고, 고른 숫자·저장 버튼은 아래에 고정
                        Column(Modifier.weight(1f, fill = false).fillMaxWidth().nestedScroll(KeepScrollInSheet).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                            ManualSaveSheet(env)
                        }
                        HorizontalDivider(color = lc.line)
                        ManualSaveFooter(env)
                    } else if (sheet == Sheet.Cond) {
                        // 본문만 스크롤하고, 조건 요약·막힌 이유·뽑기 버튼은 아래에 고정
                        Column(Modifier.weight(1f, fill = false).fillMaxWidth().nestedScroll(KeepScrollInSheet).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                            CondSheet(env)
                        }
                        HorizontalDivider(color = lc.line)
                        CondFooter(env)
                    } else {
                        Column(body.verticalScroll(rememberScrollState())) {
                            when (sheet) {
                                Sheet.Cond -> CondSheet(env)
                                is Sheet.Stats -> StatsSheet(env, sheet.mode)
                                is Sheet.Share -> ShareSheet(env, sheet.card)
                                is Sheet.SavedActions -> SavedActionsSheet(env, sheet.id)
                                is Sheet.SavedDetail -> SavedDetailSheet(env, sheet.id)
                                is Sheet.BundleActions -> BundleActionsSheet(env, sheet.id)
                                is Sheet.Name -> NameSheet(env, sheet.tab, sheet.id)
                                Sheet.BuyTime -> BuyTimeSheet(env)
                                is Sheet.RoundPick, Sheet.ManualSave -> Unit
                            }
                        }
                    }
                }
            }
        }
    }

    when (val d = env.ui.dialog) {
        null -> Unit
        is Dialog.ConfirmClear -> {
            val (name, count) = when (d.tab) {
                VaultTab.PICKS -> "번호를" to "${env.saved.size}개가"
                VaultTab.GAMES -> "게임을" to "${env.bundles.size}묶음이"
                VaultTab.TICKETS -> "용지를" to "${env.tickets.size}장이"
            }
            Confirm(env, "저장한 $name 모두 지울까요?", "$count 이 휴대폰에서 지워집니다. 되돌릴 수 없습니다.") {
                LButton("모두 지우기", { vm.clear(d.tab) }, style = BtnStyle.DANGER)
            }
        }
        is Dialog.ConfirmRestore -> {
            val a = d.file.add
            Confirm(
                env, "백업 파일을 불러올까요?",
                "${Fmt.mdt(Instant.ofEpochMilli(d.file.createdAtEpochMs))}에 만든 파일입니다. 번호 ${a.numbers.size}개, 게임 ${a.games.size}묶음, 용지 ${a.tickets.size}장을 더합니다. 이미 있는 것은 건너뜁니다.",
            ) { LButton("불러오기", { vm.restoreBackup(a) }, style = BtnStyle.PRIMARY) }
        }
        is Dialog.Doc -> DocDialog(env, d.name)
    }
}

@Composable
private fun Confirm(env: Env, title: String, body: String, ok: @Composable () -> Unit) = AlertDialog(
    onDismissRequest = env.vm::closeDialog,
    title = { Text(title, style = LottoType.title) },
    text = { Text(body, style = LottoType.body) },
    confirmButton = ok,
    dismissButton = { TextBtn("취소", env.vm::closeDialog) },
    containerColor = lc.surface,
)

/** 한국어 제목을 어절 단위로 줄바꿈 (Android 13 이상, 그 아래는 기본 줄바꿈). */
private val PhraseBreak = androidx.compose.ui.text.style.LineBreak(
    strategy = androidx.compose.ui.text.style.LineBreak.Strategy.Balanced,
    strictness = androidx.compose.ui.text.style.LineBreak.Strictness.Default,
    wordBreak = androidx.compose.ui.text.style.LineBreak.WordBreak.Phrase,
)

/** 시트 안 스크롤이 끝까지 간 뒤 남은 스크롤·튕김을 여기서 모두 소비해 시트가 움직이지 않게 한다. */
private object KeepScrollInSheet : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset = available
    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity = available
}

private fun sheetTitle(env: Env, s: Sheet): String = when (s) {
    Sheet.Cond -> "조건 설정"
    is Sheet.Stats -> "최근 50회 출현 횟수"
    is Sheet.Share -> "공유 내용"
    is Sheet.SavedActions -> env.saved.firstOrNull { it.id == s.id }?.let { it.name ?: "${Fmt.mdt(Instant.ofEpochMilli(it.savedAtEpochMs))} 번호" } ?: ""
    is Sheet.SavedDetail -> env.saved.firstOrNull { it.id == s.id }?.name ?: "저장한 번호"
    is Sheet.BundleActions -> env.bundles.firstOrNull { it.id == s.id }?.let { it.name ?: "${Fmt.mdt(Instant.ofEpochMilli(it.savedAtEpochMs))} 게임" } ?: ""
    is Sheet.Name -> {
        val named = if (s.tab == VaultTab.GAMES) env.bundles.firstOrNull { it.id == s.id }?.name else env.saved.firstOrNull { it.id == s.id }?.name
        if (named != null) "이름 바꾸기" else "이름 정하기"
    }
    Sheet.BuyTime -> "구매 알림 시각"
    Sheet.ManualSave -> "번호 직접 저장"
    is Sheet.RoundPick -> "회차 선택"
}

/** 카톡 미리보기 (FR-008): 실제 카드 모양, 설치 버튼 안내, 오프라인이면 보내기 비활성. */
@Composable
private fun ShareSheet(env: Env, card: ShareCard) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(lc.surface2)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(card.title, style = LottoType.title, color = lc.text)
            Meta(card.subtitle)
            when (card) {
                is ShareCard.Pick -> if (card.games.size == 1) {
                    BallRow(card.numbers, BallSize.MD, Modifier.fillMaxWidth(), label = "뽑은 번호 ", fill = true, center = true)
                } else {
                    // 5회 뽑기: 게임마다 한 줄
                    card.games.forEachIndexed { i, g ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(Fmt.GAME_LETTERS[i].toString(), Modifier.width(18.dp), style = LottoType.label, color = lc.text2)
                            BallRow(g, BallSize.SM, Modifier.weight(1f), label = "${Fmt.GAME_LETTERS[i]}게임 ", fill = true)
                        }
                    }
                }
                is ShareCard.Result -> BallRow(card.draw.numbers, BallSize.MD, Modifier.fillMaxWidth(), bonus = card.draw.bonus, label = "당첨번호 ", fill = true, center = true)
            }
            if (card is ShareCard.Result) Meta("출처 동행복권")
        }
        Text("안드로이드 앱 설치", Modifier.fillMaxWidth().background(lc.surface3).padding(14.dp), style = LottoType.label, color = lc.text, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
    Meta("설치 버튼은 안드로이드 휴대폰에서 열립니다.", Modifier.padding(top = 8.dp))
    if (!env.online) StateBox(StateKind.ERR, Ic.WIFI, "인터넷에 연결되어 있지 않습니다", "연결된 뒤 다시 보내 주세요.")
    LButton(
        "공유하기",
        { env.vm.shareLauncher.share(ctx, card) { ok -> env.vm.onShareLaunched(ok) } },
        Modifier.fillMaxWidth().padding(top = 12.dp),
        style = BtnStyle.PRIMARY, icon = Ic.CHAT, large = true, enabled = env.online,
    )
}

@Composable
private fun DocDialog(env: Env, name: DocName) {
    val vm = env.vm
    ComposeDialog(onDismissRequest = vm::closeDialog, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(lc.surface)) {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(AppDocs.title(name), Modifier.weight(1f).semantics { heading() }, style = LottoType.title.copy(fontWeight = FontWeight.ExtraBold), color = lc.text)
                IconBtn(Ic.CLOSE, "닫기", vm::closeDialog)
            }
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                if (name == DocName.LICENSE) {
                    AppDocs.LICENSES.forEachIndexed { i, l ->
                        val open = i in env.ui.licOpen
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 56.dp).semantics { stateDescription = if (open) "펼침" else "접힘" }
                                .clickable(role = Role.Button) { vm.toggleLic(i) },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(l.name, style = LottoType.label, color = lc.text)
                                Meta(l.license)
                            }
                            LIcon(if (open) Ic.DOWN else Ic.CHEV, tint = lc.text3)
                        }
                        if (open) Meta("Copyright ${l.holder}\n${l.use}", Modifier.padding(bottom = 10.dp))
                    }
                } else {
                    AppDocs.blocks(name).forEach { b ->
                        when (b) {
                            is DocBlock.H -> Text(b.text, Modifier.padding(top = 14.dp, bottom = 4.dp), style = LottoType.label, color = lc.text)
                            is DocBlock.P -> Text(b.text, style = LottoType.body, color = lc.text2)
                            is DocBlock.Ul -> b.items.forEach { Text("• $it", style = LottoType.body, color = lc.text2) }
                            is DocBlock.Eff -> Meta(b.text, Modifier.padding(top = 14.dp))
                        }
                    }
                }
            }
            LButton("확인", vm::closeDialog, Modifier.fillMaxWidth().padding(16.dp), style = BtnStyle.PRIMARY)
        }
    }
}
