package kr.lottotto.app

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kr.lottotto.app.data.settings.ThemeSetting
import kr.lottotto.app.ui.AppViewModel
import kr.lottotto.app.ui.LottottoRoot
import kr.lottotto.app.ui.kit.LocalReduceMotion
import kr.lottotto.app.ui.theme.LottottoTheme

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels { AppViewModel.Factory }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.openTarget()?.let(vm::open)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 화면이 다시 만들어질 때(회전 등)나 최근 앱 목록에서 다시 열 때는 처음 들어온 알림을 되풀이해 열지 않는다
        val fromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !fromHistory) intent.openTarget()?.let(vm::open)
        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            val dark = when (settings.theme) {
                ThemeSetting.SYSTEM -> isSystemInDarkTheme()
                ThemeSetting.LIGHT -> false
                ThemeSetting.DARK -> true
            }
            DisposableEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose { }
            }
            // 기기 `애니메이션 줄이기`(애니메이터 길이 0) 존중
            val reduceMotion = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
            LottottoTheme(dark = dark, appFontScale = settings.font.scale) {
                CompositionLocalProvider(LocalReduceMotion provides reduceMotion) {
                    LottottoRoot(vm)
                }
            }
        }
    }
}
