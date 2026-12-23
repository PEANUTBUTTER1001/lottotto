package kr.lottotto.app.ui.settings

import android.Manifest
import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kr.lottotto.app.BuildConfig
import kr.lottotto.app.data.settings.FontSetting
import kr.lottotto.app.data.settings.ThemeSetting
import kr.lottotto.app.domain.DrawSchedule
import kr.lottotto.app.domain.DrawStatus
import kr.lottotto.app.ui.AppViewModel
import kr.lottotto.app.ui.VaultTab
import kr.lottotto.app.widget.WidgetHost
import kr.lottotto.app.ui.DocName
import kr.lottotto.app.ui.Env
import kr.lottotto.app.ui.Gap
import kr.lottotto.app.ui.format.Fmt
import kr.lottotto.app.ui.kit.AdaptiveRow
import kr.lottotto.app.ui.kit.BtnStyle
import kr.lottotto.app.ui.kit.Ic
import kr.lottotto.app.ui.kit.LButton
import kr.lottotto.app.ui.kit.LIcon
import kr.lottotto.app.ui.kit.Meta
import kr.lottotto.app.ui.kit.Seg
import kr.lottotto.app.ui.kit.SegOption
import kr.lottotto.app.ui.scan.CamPerm
import kr.lottotto.app.ui.scan.cameraPermission
import kr.lottotto.app.ui.scan.openAppSettings
import kr.lottotto.app.ui.theme.LottoType
import kr.lottotto.app.ui.theme.lc
import java.time.Instant
import java.time.LocalDate

/** 설정 (FR-009): 화면·알림·권한·백업·당첨번호 데이터·정리·앱 정보. */
@Composable
fun SettingsScreen(env: Env) {
    val vm = env.vm
    val ctx = LocalContext.current
    val st = env.settings
    var perm by remember { mutableStateOf(cameraPermission(ctx, st.cameraAsked)) }
    // D4: 설정에서도 사용자가 직접 누른 경우에만 권한을 요청한다
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        vm.markCameraAsked()
        perm = if (ok) CamPerm.GRANTED else cameraPermission(ctx, asked = true)
    }
    var widgetOn by remember { mutableStateOf(WidgetHost.installed(ctx)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        perm = cameraPermission(ctx, env.settings.cameraAsked)
        widgetOn = WidgetHost.installed(ctx)
    }
    val notify = rememberNotifyPermission(env)
    // 백업 (R21): 사용자가 고른 위치에만 쓰고 읽는다
    val makeBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.writeBackup { ctx.contentResolver.openOutputStream(uri, "wt") }
    }
    val pickBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.readBackup { ctx.contentResolver.openInputStream(uri) }
    }

    FamilySection("화면") {
        AdaptiveRow("테마") {
            // pbtube와 같이 해는 주황, 달은 남색
            Seg(
                listOf(
                    SegOption(ThemeSetting.SYSTEM, "시스템", Ic.PHONE),
                    SegOption(ThemeSetting.LIGHT, "라이트", Ic.SUN, iconTint = lc.warning),
                    SegOption(ThemeSetting.DARK, "다크", Ic.MOON, iconTint = lc.primary),
                ),
                st.theme, vm::setTheme,
            )
        }
        HorizontalDivider(color = lc.line)
        AdaptiveRow("글씨 크기") {
            Seg(listOf(SegOption(FontSetting.BASE, "기본"), SegOption(FontSetting.LARGE, "크게"), SegOption(FontSetting.XLARGE, "아주 크게")), st.font, vm::setFont)
        }
        HorizontalDivider(color = lc.line)
        if (widgetOn) {
            AdaptiveRow("홈 화면 위젯") { Granted("추가됨") }
        } else {
            LinkRow("홈 화면 위젯 추가", "추첨일과 내 용지 결과를 휴대폰 첫 화면에서 봅니다.") { if (!WidgetHost.requestPin(ctx)) vm.widgetPinFailed() }
        }
    }

    NotifySection(env, notify)

    FamilySection("권한") {
        if (perm == CamPerm.GRANTED) {
            AdaptiveRow("카메라") { Granted("허용됨") }
        } else {
            val off = perm == CamPerm.PERMANENT || perm == CamPerm.DENIED
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("카메라", style = LottoType.body.copy(fontWeight = FontWeight.Bold), color = lc.text)
                Meta(if (off) "꺼져 있어 QR 촬영을 쓸 수 없습니다." else "종이 복권 QR을 찍을 때 사용합니다.")
                LButton(
                    if (perm == CamPerm.PERMANENT) "설정에서 허용" else "카메라 허용",
                    { if (perm == CamPerm.PERMANENT) openAppSettings(ctx) else launcher.launch(Manifest.permission.CAMERA) },
                    Modifier.fillMaxWidth(),
                    icon = Ic.CAM,
                )
            }
        }
        HorizontalDivider(color = lc.line)
        if (notify.state == NotifyPerm.GRANTED) {
            AdaptiveRow("알림") { Granted("허용됨") }
        } else {
            val ask = notify.state == NotifyPerm.ASK
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("알림", style = LottoType.body.copy(fontWeight = FontWeight.Bold), color = lc.text)
                Meta(if (ask) "구매일과 추첨 결과를 알릴 때 사용합니다." else "꺼져 있어 알림을 받을 수 없습니다.")
                LButton(
                    if (ask) "알림 허용" else "설정에서 허용",
                    { if (ask) notify.ask { it } else openNotifySettings(ctx) },
                    Modifier.fillMaxWidth(),
                    icon = Ic.BELL,
                )
            }
        }
    }

    FamilySection("백업") {
        LinkRow("백업 파일 만들기", st.backupAtEpochMs?.let { "마지막 백업 ${Fmt.mdt(Instant.ofEpochMilli(it))}" } ?: "휴대폰을 바꾸기 전에 저장해 두세요.") {
            if (vm.canBackup()) launchPicker(vm) { makeBackup.launch("로또또 백업 ${LocalDate.now(DrawSchedule.ZONE)}.json") }
        }
        HorizontalDivider(color = lc.line)
        LinkRow("백업 파일 불러오기", "지금 보관함에 있는 내용은 그대로 둡니다.") {
            // 파일 앱마다 json 형식 이름이 달라 모든 파일에서 고르게 하고, 내용으로 검사한다
            launchPicker(vm) { pickBackup.launch(arrayOf("*/*")) }
        }
        HorizontalDivider(color = lc.line)
        Assure(Ic.INFO, "백업 파일에는 저장한 번호와 구매 기록이 들어 있습니다. 다른 사람에게 보내지 마세요.")
    }

    FamilySection("당첨번호 데이터") { DataStatus(env) }

    FamilySection("정리") {
        ClearRow(vm, VaultTab.PICKS, "번호", env.saved.size, "개가")
        ClearRow(vm, VaultTab.GAMES, "게임", env.bundles.size, "묶음이")
        ClearRow(vm, VaultTab.TICKETS, "용지", env.tickets.size, "장이")
        Assure(Ic.SHIELD, "가입 없이 쓰며, 보관함 내용은 이 휴대폰에만 저장합니다.", lc.success)
    }

    FamilySection("앱 정보") {
        AdaptiveRow("버전", desc = "로또또 ${BuildConfig.VERSION_NAME}" + (env.draws.latest?.let { " · 당첨번호 ${it}회" } ?: "")) {}
        listOf(DocName.HELP to "도움말", DocName.PRIVACY to "개인정보 처리방침", DocName.LICENSE to "오픈소스 라이선스", DocName.TERMS to "이용 안내").forEach { (d, t) ->
            HorizontalDivider(color = lc.line)
            LinkRow(t) { vm.openDoc(d) }
        }
    }
}

/** 파일 고르기 창을 연다. 파일 앱이 없는 휴대폰이면 안내한다. */
private fun launchPicker(vm: AppViewModel, open: () -> Unit) = try {
    open()
} catch (e: ActivityNotFoundException) {
    vm.noFileApp()
}

@Composable
private fun Granted(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        LIcon(Ic.CHECK, tint = lc.success, size = 20.dp)
        Text(text, style = LottoType.label.copy(fontWeight = FontWeight.SemiBold), color = lc.success)
    }
}

@Composable
private fun Assure(icon: Ic, text: String, tint: Color = lc.text2) {
    Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        LIcon(icon, tint = tint)
        Text(text, style = LottoType.meta, color = lc.text2)
    }
}

/** 종류별 모두 지우기 (R22). */
@Composable
private fun ClearRow(vm: AppViewModel, tab: VaultTab, name: String, n: Int, unit: String) {
    AdaptiveRow("저장한 $name 모두 지우기", desc = if (n > 0) "$n$unit 이 휴대폰에서 지워집니다." else "지울 ${name}${if (name == "게임") "이" else "가"} 없습니다.") {
        LButton("지우기", { vm.askClear(tab) }, style = BtnStyle.DANGER_OUTLINE, icon = Ic.TRASH, enabled = n > 0)
    }
    HorizontalDivider(color = lc.line)
}

@Composable
private fun DataStatus(env: Env) {
    val d = env.draws
    val st = env.status
    val (tone, title) = when (st) {
        DrawStatus.Initial -> FamilyTone.WAIT to "당첨번호를 불러오고 있습니다"
        is DrawStatus.Checking -> FamilyTone.WAIT to "${st.round}회 결과를 확인하고 있습니다"
        is DrawStatus.Error -> FamilyTone.ERR to "최신 결과를 확인하지 못했습니다"
        DrawStatus.Ok -> FamilyTone.OK to "${d.latest}회까지 반영했습니다"
    }
    val f = env.vm.freq(d)
    val sub = (d.lastChecked?.let { "마지막 확인 ${Fmt.full(it)}" } ?: "") + if (!env.online) "\n지금은 오프라인이라 확인할 수 없습니다." else ""
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        kr.lottotto.app.ui.kit.AdaptiveSlotRow(
            lead = { FamilyStatusHead(tone, title, sub) },
            control = { LButton(if (d.refreshing) "확인 중" else "지금 확인", env.vm::refresh, icon = Ic.REFRESH, busy = d.refreshing, enabled = env.online) },
        )
        if (d.refreshing) LinearProgressIndicator(Modifier.fillMaxWidth(), color = lc.primary)
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(lc.surface2).padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FamilyInfoRow(true, "출처", "동행복권 공식 발표")
            if (f != null) FamilyInfoRow(!f.held, "빈도 집계", "${f.from}~${f.to}회 · 50회")
            if (f != null && f.held) Text("${f.missing.joinToString(", ")}회 결과 확인 중이라 많이·적게 나온 숫자 뽑기를 잠시 멈췄습니다.", style = LottoType.meta, color = lc.warning)
        }
    }
}
