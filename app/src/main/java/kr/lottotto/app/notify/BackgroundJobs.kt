package kr.lottotto.app.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kr.lottotto.app.LottottoApplication
import kr.lottotto.app.data.draw.DrawRepository
import kr.lottotto.app.data.saved.SavedTicket
import kr.lottotto.app.data.saved.SavedTicketRepository
import kr.lottotto.app.data.settings.SettingsRepository
import kr.lottotto.app.domain.DrawSchedule
import kr.lottotto.app.domain.NotifyPlan
import kr.lottotto.app.domain.TicketBook
import kr.lottotto.app.widget.WidgetHost
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/**
 * 앱을 닫은 상태의 예약 작업 (R14~R20).
 * - 구매 알림: 권한이 필요 없는 일반 알람(절전 상태에서도 울리지만 1시간 넘게 늦을 수 있음, Q1-a)
 * - 결과 확인: 결과 알림을 켰거나 위젯을 둔 경우에만 추첨 뒤 약 30분 간격, 다음 날 오전 9시까지 (Q2-a)
 * - 위젯: 휴대폰을 깨우지 않는 알람으로 날짜·상태가 바뀌는 시각에 새로 그림
 */
class BackgroundJobs(
    private val context: Context,
    private val settings: SettingsRepository,
    private val draws: DrawRepository,
    private val tickets: SavedTicketRepository,
    private val clock: () -> Instant = Instant::now,
) {
    private val alarms = context.getSystemService(AlarmManager::class.java)
    val notifier = Notifier(context)

    /** 앱 화면이 보이는 동안에는 결과를 화면에서 바로 보므로 알림을 보내지 않는다. */
    @Volatile
    var appVisible = false

    /**
     * 모든 예약을 현재 설정에 맞춘다. 이미 잡힌 결과 확인은 유지한다.
     * @param alarmsLost 재부팅·업데이트처럼 알람이 사라졌을 수 있으면 true
     */
    fun syncAll(alarmsLost: Boolean) {
        // 앱을 켤 때마다 다시 잡으면, 조금 늦게 울릴 예정이던 이번 주 알림이 다음 주로 밀린다
        if (alarmsLost || !buyScheduled()) {
            // 꺼져 있던 동안 지나간 이번 주 알림은 판매 마감 전이면 지금 보낸다
            if (NotifyPlan.buyOverdue(settings.settings.value.buyDueAtEpochMs, clock())) onBuyAlarm() else syncBuy()
        }
        syncResultCheck(ExistingWorkPolicy.KEEP)
        syncWidgetTick()
    }

    // ---------- 구매 알림 ----------
    fun syncBuy() {
        val n = settings.settings.value.notify
        val pi = alarmIntent(AlarmReceiver.BUY)
        if (!n.buy) {
            alarms.cancel(pi)
            pi.cancel()
            setBuyDue(null)
            return
        }
        val at = NotifyPlan.nextBuy(DayOfWeek.of(n.dayOfWeek), n.hour, n.minute, clock())
        val ms = at.toInstant().toEpochMilli()
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
        setBuyDue(ms)
    }

    private fun setBuyDue(ms: Long?) {
        if (settings.settings.value.buyDueAtEpochMs != ms) settings.update { it.copy(buyDueAtEpochMs = ms) }
    }

    private fun buyScheduled(): Boolean =
        PendingIntent.getBroadcast(context, 0, Intent(context, AlarmReceiver::class.java).setAction(AlarmReceiver.BUY), PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE) != null

    fun onBuyAlarm() {
        val n = settings.settings.value.notify
        val now = clock()
        if (n.buy) NotifyPlan.buyRound(DayOfWeek.of(n.dayOfWeek), n.hour, n.minute, now)?.let {
            notifier.buy(Notices.buy(it), Duration.between(now, DrawSchedule.saleClose(it).toInstant()).toMillis())
        }
        syncBuy()
    }

    // ---------- 결과 확인 ----------
    private fun resultCheckNeeded() = settings.settings.value.notify.result || WidgetHost.installed(context)

    fun syncResultCheck(policy: ExistingWorkPolicy) {
        val wm = WorkManager.getInstance(context)
        if (!resultCheckNeeded()) {
            wm.cancelUniqueWork(WORK_RESULT)
            return
        }
        val now = clock()
        var delay = Duration.between(now, NotifyPlan.nextCheck(now, draws.state.value.latest))
        // 모든 휴대폰이 같은 순간에 조회하지 않도록 첫 확인은 10분 안에서 흩어 놓는다
        if (delay > Duration.ofHours(1)) delay = delay.plusSeconds(Random.nextLong(600))
        wm.enqueueUniqueWork(
            WORK_RESULT, policy,
            OneTimeWorkRequestBuilder<ResultCheckWorker>().setInitialDelay(delay.toMillis().coerceAtLeast(0), TimeUnit.MILLISECONDS).build(),
        )
    }

    suspend fun runResultCheck() {
        if (!resultCheckNeeded()) return
        draws.ensureLoaded()
        if (draws.needsRefresh()) draws.refresh()
        deliverResult()
        WidgetHost.refresh(context)
        syncResultCheck(ExistingWorkPolicy.APPEND_OR_REPLACE)
    }

    private fun deliverResult() {
        val s = settings.settings.value
        val d = draws.state.value
        when (NotifyPlan.resultAction(clock(), d.latest, s.seenRound, s.missedRound)) {
            NotifyPlan.ResultAction.NONE -> Unit
            NotifyPlan.ResultAction.RESULT -> {
                val draw = d.latest?.let { d.draws[it] } ?: return
                if (s.notify.result && !appVisible) {
                    val mine = TicketBook.summary(draw.round, tickets.items.value.map(SavedTicket::toTicket), d.draws)
                    notifier.result(Notices.result(draw, mine, s.notify.showNumbers))
                }
                markSeen(draw.round)
            }
            NotifyPlan.ResultAction.MISSED -> {
                val round = DrawSchedule.scheduledRound(clock())
                if (s.notify.result && !appVisible) notifier.result(Notices.missed(round))
                settings.update { it.copy(missedRound = round) }
            }
        }
    }

    /** 앱에서 본 회차는 알리지 않는다 (R15). */
    fun markSeen(round: Int) {
        if ((settings.settings.value.seenRound ?: 0) < round) settings.update { it.copy(seenRound = round) }
    }

    // ---------- 위젯 ----------
    fun syncWidgetTick() {
        val pi = alarmIntent(AlarmReceiver.WIDGET)
        if (!WidgetHost.installed(context)) {
            alarms.cancel(pi)
            return
        }
        alarms.set(AlarmManager.RTC, NotifyPlan.nextWidgetTick(clock()).toEpochMilli() + 1_000, pi)
    }

    private fun alarmIntent(action: String): PendingIntent =
        PendingIntent.getBroadcast(context, 0, Intent(context, AlarmReceiver::class.java).setAction(action), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private companion object {
        const val WORK_RESULT = "result-check"
    }
}

class ResultCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        (applicationContext as LottottoApplication).container.jobs.runResultCheck()
        return Result.success()
    }
}

/** 구매 알림·위젯 알람과 재부팅·앱 업데이트 뒤 예약 복구 (R19). */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val jobs = (context.applicationContext as LottottoApplication).container.jobs
        when (intent.action) {
            BUY -> jobs.onBuyAlarm()
            WIDGET -> refreshWidget(context, jobs)
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> {
                jobs.syncAll(alarmsLost = true)
                refreshWidget(context, jobs)
            }
        }
    }

    private fun refreshWidget(context: Context, jobs: BackgroundJobs) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                WidgetHost.refresh(context)
                jobs.syncWidgetTick()
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val BUY = "kr.lottotto.app.BUY_ALARM"
        const val WIDGET = "kr.lottotto.app.WIDGET_TICK"
    }
}
