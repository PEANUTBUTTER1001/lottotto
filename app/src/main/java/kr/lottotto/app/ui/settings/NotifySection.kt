package kr.lottotto.app.ui.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kr.lottotto.app.data.settings.NotifySettings
import kr.lottotto.app.domain.NotifyPlan
import kr.lottotto.app.ui.Env
import kr.lottotto.app.ui.format.Fmt
import kr.lottotto.app.ui.generate.InlineMsg
import kr.lottotto.app.ui.kit.AdaptiveRow
import kr.lottotto.app.ui.kit.BtnStyle
import kr.lottotto.app.ui.kit.Ic
import kr.lottotto.app.ui.kit.LButton
import kr.lottotto.app.ui.kit.LIcon
import kr.lottotto.app.ui.kit.LSwitch
import kr.lottotto.app.ui.kit.Meta
import kr.lottotto.app.ui.kit.SecTitle
import kr.lottotto.app.ui.kit.Seg
import kr.lottotto.app.ui.kit.SegOption
import kr.lottotto.app.ui.kit.StateBox
import kr.lottotto.app.ui.kit.StateKind
import kr.lottotto.app.ui.scan.findActivity
import kr.lottotto.app.ui.theme.LottoType
import kr.lottotto.app.ui.theme.lc
import java.time.DayOfWeek

/** 휴대폰의 로또또 알림 설정 화면. */
fun openNotifySettings(context: Context) {
    context.startActivity(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}

enum class NotifyPerm { GRANTED, ASK, OFF }

/** 권한 창을 띄울 수 있으면 ASK, 휴대폰 설정에서만 켤 수 있으면 OFF. */
private fun notifyPerm(context: Context, allowed: Boolean, asked: Boolean): NotifyPerm = when {
    allowed -> NotifyPerm.GRANTED
    Build.VERSION.SDK_INT < 33 -> NotifyPerm.OFF
    !asked || context.findActivity()?.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) == true -> NotifyPerm.ASK
    else -> NotifyPerm.OFF
}

class NotifyPermission(val state: NotifyPerm, private val request: ((NotifySettings) -> NotifySettings) -> Unit) {
    /** 허용되면 [then]을 적용한다. 켜려던 알림을 허용 뒤에 켜기 위함 (R18). */
    fun ask(then: (NotifySettings) -> NotifySettings) = request(then)
}

@Composable
fun rememberNotifyPermission(env: Env): NotifyPermission {
    val ctx = LocalContext.current
    val vm = env.vm
    var state by remember { mutableStateOf(notifyPerm(ctx, vm.notifyAllowed(), env.settings.notifyAsked)) }
    // 켜려던 알림: 권한 창이 떠 있는 동안 화면이 다시 만들어져도 잊지 않는다
    var pending by rememberSaveable { mutableStateOf("") }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        vm.markNotifyAsked()
        state = if (ok) NotifyPerm.GRANTED else notifyPerm(ctx, vm.notifyAllowed(), asked = true)
        val p = pending
        pending = ""
        if (!ok) vm.notifyDenied() else if (p.isNotEmpty()) {
            vm.setNotify { if (p == "buy") it.copy(buy = true) else it.copy(result = true) }
            vm.notifyTurnedOn()
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { state = notifyPerm(ctx, vm.notifyAllowed(), env.settings.notifyAsked) }
    return NotifyPermission(state) { then ->
        val target = then(NotifySettings())
        when (state) {
            NotifyPerm.GRANTED -> {
                vm.setNotify(then)
                vm.notifyTurnedOn()
            }
            NotifyPerm.ASK -> {
                pending = if (target.buy) "buy" else if (target.result) "result" else ""
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            NotifyPerm.OFF -> vm.notifyDenied()
        }
    }
}

/** 설정 › 알림 (R14~R18). */
@Composable
fun NotifySection(env: Env, perm: NotifyPermission) {
    val vm = env.vm
    val ctx = LocalContext.current
    val n = env.settings.notify
    FamilySection("알림") {
        if (perm.state != NotifyPerm.GRANTED && (n.buy || n.result)) {
            StateBox(
                StateKind.WARN, Ic.BELL, "휴대폰에서 알림이 꺼져 있습니다", "켜야 알림을 받을 수 있습니다.", Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                actions = { LButton("설정에서 허용", { openNotifySettings(ctx) }) },
            )
        }
        AdaptiveRow("구매 알림", desc = "매주 정한 요일과 시각에 알립니다.") {
            LSwitch(n.buy, { if (n.buy) vm.setNotify { it.copy(buy = false) } else perm.ask { it.copy(buy = true) } }, "구매 알림")
        }
        if (n.buy) {
            HorizontalDivider(color = lc.line)
            LinkRow("알림 시각", value = "${Fmt.dayName(n.dayOfWeek)} ${Fmt.clock(n.hour, n.minute)}", onClick = vm::openBuyTime)
        }
        HorizontalDivider(color = lc.line)
        AdaptiveRow("추첨 결과 알림", desc = "토요일 밤 9시쯤 결과가 확인되면 알립니다.") {
            LSwitch(n.result, { if (n.result) vm.setNotify { it.copy(result = false) } else perm.ask { it.copy(result = true) } }, "추첨 결과 알림")
        }
        if (n.result) {
            HorizontalDivider(color = lc.line)
            AdaptiveRow("알림에 당첨번호 표시", desc = if (n.showNumbers) "당첨번호와 내 용지 결과가 알림에 나옵니다." else "결과가 나왔다는 것만 알립니다.") {
                LSwitch(n.showNumbers, { vm.setNotify { it.copy(showNumbers = !it.showNumbers) } }, "알림에 당첨번호 표시")
            }
        }
    }
}

/** 설정의 이동 행: 제목·설명 + 오른쪽 값·화살표. */
@Composable
fun LinkRow(title: String, desc: String? = null, value: String? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = LottoType.body.copy(fontWeight = FontWeight.Bold), color = lc.text)
            if (desc != null) Meta(desc)
        }
        if (value != null) Text(value, style = LottoType.meta.copy(fontWeight = FontWeight.Bold), color = lc.text2, textAlign = TextAlign.End)
        LIcon(Ic.CHEV, tint = lc.text3)
    }
}

/** 구매 알림 시각 (R14). 분은 10분 단위. */
@Composable
fun BuyTimeSheet(env: Env) {
    val n = env.settings.notify
    var day by rememberSaveable { mutableIntStateOf(n.dayOfWeek) }
    var hour by rememberSaveable { mutableIntStateOf(n.hour) }
    var minute by rememberSaveable { mutableIntStateOf(n.minute) }
    val valid = NotifyPlan.buyTimeValid(DayOfWeek.of(day), hour, minute)
    SecTitle("요일", top = 4.dp)
    Row(Modifier.fillMaxWidth().padding(top = 6.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        // 일요일부터 (달력 순서)
        listOf(7, 1, 2, 3, 4, 5, 6).forEach { d ->
            val on = d == day
            val shape = RoundedCornerShape(10.dp)
            Box(
                Modifier.weight(1f).heightIn(min = 48.dp).clip(shape).background(if (on) lc.primary else lc.surface).border(1.5.dp, if (on) lc.primary else lc.lineStrong, shape)
                    .semantics { contentDescription = Fmt.dayName(d); selected(on) }
                    .clickable(role = Role.RadioButton) { day = d },
                contentAlignment = Alignment.Center,
            ) { Text(Fmt.dayShort(d), Modifier.clearAndSetSemantics { }, style = LottoType.label, color = if (on) lc.onPrimary else lc.text, maxLines = 1) }
        }
    }
    SecTitle("시각")
    Seg(listOf(SegOption(false, "오전"), SegOption(true, "오후")), hour >= 12, { pm -> hour = hour % 12 + if (pm) 12 else 0 }, Modifier.fillMaxWidth().padding(top = 6.dp))
    Stepper("시", "${if (hour % 12 == 0) 12 else hour % 12}시") { hour = hour / 12 * 12 + (hour % 12 + it + 12) % 12 }
    Stepper("분", "${minute.toString().padStart(2, '0')}분") { minute = (minute + it * 10 + 60) % 60 }
    if (valid) Meta("휴대폰 상태에 따라 1시간 넘게 늦을 수 있습니다.", Modifier.padding(top = 12.dp))
    else InlineMsg("토요일은 오후 8시에 판매가 끝납니다. 그 전으로 정해 주세요.")
    LButton(
        "${Fmt.dayName(day)} ${Fmt.clock(hour, minute)}에 알림", { env.vm.saveBuyTime(day, hour, minute) },
        Modifier.fillMaxWidth().padding(top = 14.dp), style = BtnStyle.PRIMARY, large = true, enabled = valid,
    )
}

private fun androidx.compose.ui.semantics.SemanticsPropertyReceiver.selected(on: Boolean) {
    this[androidx.compose.ui.semantics.SemanticsProperties.Selected] = on
}

@Composable
private fun Stepper(label: String, value: String, onStep: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StepBtn("−", "$label 줄이기") { onStep(-1) }
        Text(value, Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }, style = LottoType.h1, color = lc.text, textAlign = TextAlign.Center)
        StepBtn("+", "$label 늘리기") { onStep(1) }
    }
}

@Composable
private fun StepBtn(sign: String, label: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier.size(56.dp).clip(shape).border(1.5.dp, lc.lineStrong, shape).semantics { contentDescription = label }.clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(sign, Modifier.clearAndSetSemantics { }, style = LottoType.h1, color = lc.text) }
}
