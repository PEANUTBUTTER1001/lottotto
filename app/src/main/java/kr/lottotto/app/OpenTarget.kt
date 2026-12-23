package kr.lottotto.app

import android.app.PendingIntent
import android.content.Context
import android.content.Intent

/** 알림·위젯을 눌렀을 때 열 화면. */
enum class OpenTarget { HOME, TICKETS, SCAN_SAVE }

private const val EXTRA_OPEN = "kr.lottotto.app.OPEN"

fun launchIntent(context: Context, target: OpenTarget): Intent =
    Intent(context, MainActivity::class.java)
        .setAction("kr.lottotto.app.OPEN_${target.name}") // 동작 이름이 같으면 PendingIntent가 서로 덮어쓴다
        .putExtra(EXTRA_OPEN, target.name)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)

fun openIntent(context: Context, target: OpenTarget): PendingIntent =
    PendingIntent.getActivity(context, target.ordinal, launchIntent(context, target), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

fun Intent.openTarget(): OpenTarget? = getStringExtra(EXTRA_OPEN)?.let { v -> OpenTarget.entries.firstOrNull { it.name == v } }
