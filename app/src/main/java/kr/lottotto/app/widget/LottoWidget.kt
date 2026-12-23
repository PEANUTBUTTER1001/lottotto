package kr.lottotto.app.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.work.ExistingWorkPolicy
import kotlinx.coroutines.flow.MutableStateFlow
import kr.lottotto.app.LottottoApplication
import kr.lottotto.app.OpenTarget
import kr.lottotto.app.data.saved.SavedTicket
import kr.lottotto.app.launchIntent
import kr.lottotto.app.ui.kit.BallPainter
import kr.lottotto.app.ui.theme.DarkColors
import kr.lottotto.app.ui.theme.LightColors
import java.time.Instant

/** 홈 화면 위젯 (R20). 휴대폰의 라이트·다크 설정을 따른다. */
class LottoWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val c = (context.applicationContext as LottottoApplication).container
        c.draws.ensureLoaded()
        provideContent {
            // 화면을 여는 동안 자료가 바뀌어도 따라가도록 합성 안에서 읽는다
            val draws by c.draws.state.collectAsState()
            val tickets by c.tickets.items.collectAsState()
            val now by WidgetHost.now.collectAsState()
            Content(WidgetModel.of(now, draws.draws, tickets.map(SavedTicket::toTicket)))
        }
    }

    @Composable
    private fun Content(m: WidgetModel) {
        val ctx = LocalContext.current
        val open = actionStartActivity(launchIntent(ctx, if (m.hasTickets) OpenTarget.TICKETS else OpenTarget.HOME))
        // 낮은 크기로 줄이면 버튼을 빼서 글자가 잘리지 않게 한다
        val showButton = m.numbers.isEmpty() && LocalSize.current.height >= 130.dp
        Column(
            GlanceModifier.fillMaxSize().background(day { it.surface }).cornerRadius(24.dp).padding(16.dp).clickable(open),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(m.caption, style = TextStyle(day { it.text2 }, 15.sp, FontWeight.Medium), maxLines = 1)
            if (m.numbers.isEmpty()) {
                Text(m.headline, style = TextStyle(day { it.text }, 24.sp, FontWeight.Bold), maxLines = 1)
            } else {
                val w = (LocalSize.current.width.value - 32f).coerceAtLeast(120f)
                val h = BallPainter.rowHeight(w, m.numbers.size, true)
                Image(
                    ImageProvider(BallPainter.row(m.numbers, m.bonus, w, ctx.resources.displayMetrics.density)),
                    contentDescription = m.numbers.joinToString(", ") + (m.bonus?.let { ", 보너스 $it" } ?: ""),
                    modifier = GlanceModifier.fillMaxWidth().height((h + 12f).dp).padding(vertical = 6.dp),
                    contentScale = ContentScale.Fit,
                )
            }
            Text(m.line, style = TextStyle(if (m.win) day { it.success } else day { it.text }, 16.sp, FontWeight.Bold), maxLines = 2)
            if (showButton) {
                Spacer(GlanceModifier.height(12.dp))
                Box(
                    GlanceModifier.fillMaxWidth().height(48.dp).background(day { it.primarySoft }).cornerRadius(10.dp)
                        .clickable(actionStartActivity(launchIntent(ctx, OpenTarget.SCAN_SAVE)))
                        .semantics { contentDescription = "용지 저장" },
                    contentAlignment = Alignment.Center,
                ) { Text("용지 저장", style = TextStyle(day { it.onPrimarySoft }, 16.sp, FontWeight.Bold)) }
            }
        }
    }

    private fun day(pick: (kr.lottotto.app.ui.theme.LottoColors) -> Color) = ColorProvider(day = pick(LightColors), night = pick(DarkColors))
}

class LottoWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LottoWidget()

    /** 첫 위젯을 놓았을 때: 결과 확인과 날짜 갱신을 시작한다. */
    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        sync(context)
    }

    /** 마지막 위젯을 지웠을 때: 더 필요 없으면 예약을 멈춘다. */
    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        sync(context)
    }

    private fun sync(context: Context) {
        val jobs = (context.applicationContext as LottottoApplication).container.jobs
        jobs.syncResultCheck(ExistingWorkPolicy.KEEP)
        jobs.syncWidgetTick()
    }
}

/** 위젯 설치 여부 확인·추가 요청·새로 그리기. */
object WidgetHost {
    /** 위젯이 기준으로 삼는 현재 시각. 새로 그릴 때마다 갱신한다. */
    val now = MutableStateFlow(Instant.now())

    private fun component(context: Context) = ComponentName(context, LottoWidgetReceiver::class.java)

    fun installed(context: Context): Boolean =
        AppWidgetManager.getInstance(context)?.getAppWidgetIds(component(context))?.isNotEmpty() == true

    /** 휴대폰의 추가 확인 창을 연다. 지원하지 않는 홈 화면이면 false. */
    fun requestPin(context: Context): Boolean {
        val m = AppWidgetManager.getInstance(context) ?: return false
        return m.isRequestPinAppWidgetSupported && m.requestPinAppWidget(component(context), null, null)
    }

    suspend fun refresh(context: Context) {
        if (!installed(context)) return
        now.value = Instant.now()
        LottoWidget().updateAll(context)
    }
}
