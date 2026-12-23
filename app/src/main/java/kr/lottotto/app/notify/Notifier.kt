package kr.lottotto.app.notify

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import kr.lottotto.app.OpenTarget
import kr.lottotto.app.R
import kr.lottotto.app.openIntent

/** 알림 표시. 권한이 꺼져 있으면 아무것도 하지 않는다. */
class Notifier(private val context: Context) {
    private val nm = NotificationManagerCompat.from(context)

    /** 휴대폰 설정에서 로또또 알림이 허용돼 있는지 (Android 12 이하는 기본 허용). */
    fun allowed(): Boolean = nm.areNotificationsEnabled()

    /** [expiresInMs] 뒤(판매 마감)에는 지난 안내가 남지 않도록 저절로 사라진다. */
    fun buy(n: Notice, expiresInMs: Long) = post(ID_BUY, CH_BUY, n, NotificationCompat.VISIBILITY_PUBLIC, expiresInMs)

    /** 잠금화면에서 민감한 내용을 숨기도록 설정한 휴대폰에는 당첨번호만 보이고 내 용지 결과는 가려진다. */
    fun result(n: Notice) = post(ID_RESULT, CH_RESULT, n, NotificationCompat.VISIBILITY_PRIVATE)

    private fun post(id: Int, channel: String, n: Notice, visibility: Int, expiresInMs: Long? = null) {
        if (!allowed()) return
        channels()
        val target = if (n.opensTickets) OpenTarget.TICKETS else OpenTarget.HOME
        val base = {
            NotificationCompat.Builder(context, channel)
                .setSmallIcon(R.drawable.ic_notify)
                .setColor(0xFF3B37C4.toInt())
                .setContentTitle(n.title)
                .setContentText(n.numbers)
                .setContentIntent(openIntent(context, target))
                .setAutoCancel(true)
        }
        val public: Notification = base().build()
        val note = base()
            .setStyle(NotificationCompat.BigTextStyle().bigText(n.full))
            .setVisibility(visibility)
            .setPublicVersion(public)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .apply { if (expiresInMs != null) setTimeoutAfter(expiresInMs) }
            .build()
        try {
            nm.notify(id, note)
        } catch (e: SecurityException) {
            // 확인 직후 권한이 꺼진 경우: 보내지 않는다
            android.util.Log.w("Notifier", "알림 권한 없음", e)
        }
    }

    private fun channels() {
        val m = context.getSystemService(NotificationManager::class.java)
        m.createNotificationChannels(
            listOf(
                NotificationChannel(CH_BUY, "구매 알림", NotificationManager.IMPORTANCE_DEFAULT),
                NotificationChannel(CH_RESULT, "추첨 결과 알림", NotificationManager.IMPORTANCE_DEFAULT),
            ),
        )
    }

    private companion object {
        const val CH_BUY = "buy"
        const val CH_RESULT = "result"
        const val ID_BUY = 1
        const val ID_RESULT = 2
    }
}
