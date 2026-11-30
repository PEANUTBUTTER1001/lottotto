package kr.lottotto.app.ui.kit

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kr.lottotto.app.ui.theme.Dimens
import kr.lottotto.app.ui.theme.LottoType
import kr.lottotto.app.ui.theme.lc

private val BtnShape = RoundedCornerShape(10.dp)
private val SegBoxShape = RoundedCornerShape(12.dp)
private val SegItemShape = RoundedCornerShape(9.dp)

enum class BtnStyle { PRIMARY, TONAL, OUTLINE, DANGER_OUTLINE, DANGER, ON_DARK, LIGHT }

/**
 * 버튼 (pbtube 패밀리룩): 모서리 10dp 사각형, 보조=회색 1dp 테두리, 위험=반투명 빨간 테두리.
 * 크기는 로또또 고령자 기준 유지 — 최소 48dp(큰 버튼 58dp) 조작 영역, 16sp 이상.
 */
@Composable
fun LButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: BtnStyle = BtnStyle.OUTLINE,
    icon: Ic? = null,
    large: Boolean = false,
    small: Boolean = false,
    enabled: Boolean = true,
    busy: Boolean = false,
) {
    val c = lc
    val (bg, fg, border) = when (style) {
        BtnStyle.PRIMARY -> Triple(c.primary, c.onPrimary, null)
        BtnStyle.TONAL -> Triple(c.primarySoft, c.onPrimarySoft, null)
        BtnStyle.OUTLINE -> Triple(Color.Transparent, c.text, c.lineStrong)
        BtnStyle.DANGER_OUTLINE -> Triple(Color.Transparent, c.danger, c.danger.copy(alpha = 0.45f))
        BtnStyle.DANGER -> Triple(c.danger, if (c.dark) Color(0xFF2A0905) else Color.White, null)
        BtnStyle.ON_DARK -> Triple(Color(0x26FFFFFF), Color.White, Color(0x59FFFFFF))
        BtnStyle.LIGHT -> Triple(Color.White, Color(0xFF14161B), null)
    }
    val shape = BtnShape
    Row(
        modifier
            .heightIn(min = if (large) 58.dp else Dimens.touch)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(shape)
            .background(bg, shape)
            .then(if (border != null) Modifier.border(BorderStroke(1.dp, border), shape) else Modifier)
            .clickable(enabled = enabled && !busy, role = Role.Button, onClick = onClick)
            .padding(horizontal = if (small) 12.dp else if (large) 20.dp else 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(18.dp), color = fg, strokeWidth = 2.5.dp)
            Spacer(Modifier.width(8.dp))
        } else if (icon != null) {
            LIcon(icon, tint = fg, size = if (large) 22.dp else 20.dp)
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text,
            style = (if (large) LottoType.body else if (small) LottoType.meta else LottoType.label).copy(fontWeight = if (large) FontWeight.Bold else FontWeight.SemiBold),
            color = fg,
            textAlign = TextAlign.Center,
        )
    }
}

/** 버튼 여러 개를 한 줄에 균등 배치하고 좁으면 줄바꿈 (.btn-row). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BtnRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Dimens.gapS),
        verticalArrangement = Arrangement.spacedBy(Dimens.gapS),
        content = { content() },
    )
}

/** 버튼 줄 안에서 균등 분배·최소 폭 9rem (flex: 1 1 9rem). */
fun RowScope.flex(): Modifier = Modifier.weight(1f).widthIn(min = 144.dp)

/** 텍스트 버튼 (48dp). */
@Composable
fun TextBtn(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: Ic? = null, enabled: Boolean = true, color: Color = lc.text) {
    Row(
        modifier
            .heightIn(min = Dimens.touch)
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .alpha(if (enabled) 1f else 0.45f)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            LIcon(icon, tint = color)
            Spacer(Modifier.width(6.dp))
        }
        Text(text, style = LottoType.label.copy(fontWeight = FontWeight.SemiBold), color = color)
    }
}

/** 아이콘 버튼. 화면 읽기용 이름 필수. */
@Composable
fun IconBtn(icon: Ic, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color = lc.text) {
    Box(
        modifier
            .size(Dimens.touch)
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { LIcon(icon, tint = tint) }
}

enum class StateKind { INFO, ERR, WARN, OK }

/** 상태 블록 (확인 중·실패·주의). icon=null이면 진행 표시. */
@Composable
fun StateBox(kind: StateKind, icon: Ic?, title: String, body: String? = null, modifier: Modifier = Modifier, actions: (@Composable () -> Unit)? = null) {
    val c = lc
    val (bg, fg) = when (kind) {
        StateKind.INFO -> c.primarySoft to c.onPrimarySoft
        StateKind.ERR -> c.dangerSoft to c.danger
        StateKind.WARN -> c.warningSoft to c.warning
        StateKind.OK -> c.successSoft to c.success
    }
    Row(
        modifier.fillMaxWidth().padding(vertical = 8.dp).clip(RoundedCornerShape(Dimens.rMd)).background(bg).padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (icon == null) CircularProgressIndicator(Modifier.size(22.dp), color = fg, strokeWidth = 2.5.dp) else LIcon(icon, tint = fg)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = LottoType.label, color = if (kind == StateKind.INFO) c.text else fg)
            if (body != null) Text(body, style = LottoType.meta, color = c.text2)
            if (actions != null) {
                Spacer(Modifier.height(4.dp))
                actions()
            }
        }
    }
}

/** [iconTint]: 아이콘 고정 색 (예: 해=주황, 달=남색). null이면 글자 색을 따른다. */
data class SegOption<T>(val value: T, val label: String, val icon: Ic? = null, val enabled: Boolean = true, val iconTint: Color? = null)

/**
 * 분할 선택 (pbtube 패밀리룩): 연한 통 안에서 선택된 칸만 흰 카드처럼 떠 보임(테두리).
 * 좁은 폭·큰 글씨에서는 세로 배치로 바뀌어 글자가 잘리지 않는다. 각 칸은 라디오 버튼으로 읽힌다.
 */
@Composable
fun <T> Seg(options: List<SegOption<T>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier, vertical: Boolean = false) {
    val c = lc
    val item: @Composable (SegOption<T>, Modifier) -> Unit = { o, m ->
        val on = o.value == selected
        Row(
            m.heightIn(min = 44.dp)
                .clip(SegItemShape)
                .then(if (on) Modifier.background(c.surface).border(1.dp, c.lineStrong, SegItemShape) else Modifier)
                .semantics { this.selected = on }
                .clickable(enabled = o.enabled, role = Role.RadioButton) { onSelect(o.value) }
                .alpha(if (o.enabled) 1f else 0.45f)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val fg = if (on) c.text else c.text2
            if (o.icon != null) {
                LIcon(o.icon, tint = if (o.enabled && o.iconTint != null) o.iconTint else fg, size = 18.dp)
                Spacer(Modifier.width(6.dp))
            }
            Text(o.label, style = LottoType.label.copy(fontWeight = FontWeight.SemiBold), color = fg, textAlign = TextAlign.Center)
        }
    }
    val box = modifier.clip(SegBoxShape).background(c.surface2).border(1.dp, c.line, SegBoxShape).padding(3.dp)
    if (vertical) {
        Column(box.fillMaxWidth()) { options.forEach { item(it, Modifier.fillMaxWidth()) } }
    } else {
        // 칸 폭에 글자가 다 들어가지 않으면 세로 배치로 바꾼다 (프로토타입 seg compact/vert: 글자 잘림·한 글자씩 줄바꿈 방지)
        Layout(content = { options.forEach { item(it, Modifier) } }, modifier = box, measurePolicy = SegMeasurePolicy)
    }
}

private object SegMeasurePolicy : MeasurePolicy {
    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val n = measurables.size.coerceAtLeast(1)
        val maxW = if (constraints.hasBoundedWidth) constraints.maxWidth else measurables.sumOf { it.maxIntrinsicWidth(Constraints.Infinity) }
        val per = maxW / n
        val fits = measurables.all { it.maxIntrinsicWidth(Constraints.Infinity) <= per }
        return if (fits) {
            val ps = measurables.map { it.measure(Constraints.fixedWidth(per)) }
            val h = ps.maxOf { it.height }
            layout(per * n, h) { ps.forEachIndexed { i, p -> p.place(i * per, (h - p.height) / 2) } }
        } else {
            val ps = measurables.map { it.measure(Constraints.fixedWidth(maxW)) }
            layout(maxW, ps.sumOf { it.height }) {
                var y = 0
                ps.forEach { it.place(0, y); y += it.height }
            }
        }
    }

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        measurables.size * (measurables.maxOfOrNull { it.maxIntrinsicWidth(height) } ?: 0)

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        measurables.maxOfOrNull { it.minIntrinsicWidth(height) } ?: 0

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int =
        measurables.sumOf { it.maxIntrinsicHeight(width) }

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int =
        measurables.maxOfOrNull { it.minIntrinsicHeight(width) } ?: 0
}

@Composable
fun LSwitch(checked: Boolean, onToggle: () -> Unit, label: String) {
    Switch(
        checked = checked,
        onCheckedChange = { onToggle() },
        modifier = Modifier.semantics { contentDescription = label },
        colors = SwitchDefaults.colors(checkedTrackColor = lc.primary, checkedThumbColor = lc.onPrimary),
    )
}

/** 평평한 목록 (위·아래 진한 선, 행 사이 연한 선). */
@Composable
fun FlatList(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth()) {
        HorizontalDivider(color = lc.lineStrong)
        content()
        HorizontalDivider(color = lc.lineStrong)
    }
}

@Composable
fun RowDivider() = HorizontalDivider(color = lc.line)

/** 목록 행 (최소 60dp). */
@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    leading: Ic? = null,
    meta: String? = null,
    trailingText: String? = null,
    chevron: Boolean = onClick != null,
    titleColor: Color = lc.text,
    trailing: (@Composable () -> Unit)? = null,
    sub: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 60.dp)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.gap),
    ) {
        if (leading != null) LIcon(leading, tint = titleColor)
        Column(Modifier.weight(1f)) {
            Text(title, style = LottoType.body.copy(fontWeight = FontWeight.Bold), color = titleColor)
            if (meta != null) Text(meta, style = LottoType.meta, color = lc.text3)
            sub?.invoke()
        }
        if (trailingText != null) Text(trailingText, style = LottoType.meta, color = lc.text3)
        trailing?.invoke()
        if (chevron) LIcon(Ic.CHEV, tint = lc.text3)
    }
}

/**
 * 설정 행: 제목이 조작 요소 옆에 다 들어가면 한 줄, 아니면 두 줄로 배치 (프로토타입 measureRows).
 */
@Composable
fun AdaptiveRow(title: String, modifier: Modifier = Modifier, desc: String? = null, control: @Composable () -> Unit) {
    AdaptiveSlotRow(
        modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        lead = {
            Column {
                Text(title, style = LottoType.body.copy(fontWeight = FontWeight.Bold), color = lc.text)
                if (desc != null) Text(desc, style = LottoType.meta, color = lc.text3)
            }
        },
        control = control,
    )
}

/** [lead] 옆에 [control]이 다 들어가면 한 줄, 아니면 두 줄. */
@Composable
fun AdaptiveSlotRow(modifier: Modifier = Modifier, lead: @Composable () -> Unit, control: @Composable () -> Unit) {
    val gap = 12.dp
    Layout(
        modifier = modifier.fillMaxWidth(),
        content = {
            Box { lead() }
            Box { control() }
        },
    ) { ms, cons ->
        val gapPx = gap.roundToPx()
        val ctlW = ms[1].maxIntrinsicWidth(cons.maxHeight)
        val ttlW = ms[0].maxIntrinsicWidth(cons.maxHeight)
        val inline = ttlW + gapPx + ctlW <= cons.maxWidth
        if (inline) {
            val ctl = ms[1].measure(Constraints(maxWidth = ctlW))
            val ttl = ms[0].measure(Constraints(maxWidth = cons.maxWidth - ctl.width - gapPx))
            val h = maxOf(ttl.height, ctl.height)
            layout(cons.maxWidth, h) {
                ttl.place(0, (h - ttl.height) / 2)
                ctl.place(cons.maxWidth - ctl.width, (h - ctl.height) / 2)
            }
        } else {
            val ttl = ms[0].measure(Constraints(maxWidth = cons.maxWidth))
            val ctl = ms[1].measure(Constraints(minWidth = cons.maxWidth, maxWidth = cons.maxWidth))
            layout(cons.maxWidth, ttl.height + gapPx / 2 + ctl.height) {
                ttl.place(0, 0)
                ctl.place(0, ttl.height + gapPx / 2)
            }
        }
    }
}

/** 섹션 소제목. */
@Composable
fun SecTitle(text: String, modifier: Modifier = Modifier, top: Dp = 20.dp) {
    Text(text, modifier = modifier.padding(top = top, bottom = 6.dp), style = LottoType.meta.copy(fontWeight = FontWeight.Bold), color = lc.text2)
}

@Composable
fun Meta(text: String, modifier: Modifier = Modifier, color: Color = lc.text3, align: TextAlign? = null) {
    Text(text, modifier = modifier, style = LottoType.meta, color = color, textAlign = align)
}

@Composable
fun Note(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier, style = LottoType.meta, color = lc.text2)
}

val ScreenPadding = PaddingValues(start = Dimens.gutter, end = Dimens.gutter, top = 4.dp, bottom = 24.dp)
