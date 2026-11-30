package kr.lottotto.app

import android.app.Application
import android.content.Context
import com.kakao.sdk.common.KakaoSdk
import kr.lottotto.app.data.JsonFileStore
import kr.lottotto.app.data.NetworkMonitor
import kr.lottotto.app.data.draw.DrawFile
import kr.lottotto.app.data.draw.DrawRepository
import kr.lottotto.app.data.draw.OfficialDrawSource
import kr.lottotto.app.data.draw.RemoteDrawSource
import kr.lottotto.app.data.saved.SavedFile
import kr.lottotto.app.data.saved.SavedPickRepository
import kr.lottotto.app.data.settings.AppSettings
import kr.lottotto.app.data.settings.SettingsRepository
import kr.lottotto.app.share.ShareLauncher
import java.io.File
import java.io.IOException

/** 수동 의존성 구성 (DI 라이브러리 미사용). 모든 저장은 앱 내부 저장소(filesDir) 한정 (SEC-001). */
class AppContainer(context: Context) {
    private val files: File = context.filesDir

    val network = NetworkMonitor(context)

    val draws = DrawRepository(
        seedJson = {
            try {
                context.assets.open("draws_seed.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            } catch (e: IOException) {
                null
            }
        },
        cache = JsonFileStore(File(files, "draws_cache.json"), DrawFile.serializer()) { DrawFile() },
        // 운영자 JSON 주소가 있으면 그쪽을, 없으면 동행복권 당첨결과 조회를 직접 읽는다
        source = if (BuildConfig.DRAWS_URL.isNotBlank()) RemoteDrawSource(BuildConfig.DRAWS_URL) else OfficialDrawSource(),
        isOnline = network::isOnline,
    )

    val saved = SavedPickRepository(JsonFileStore(File(files, "saved_picks.json"), SavedFile.serializer()) { SavedFile() })

    val settings = SettingsRepository(JsonFileStore(File(files, "settings.json"), AppSettings.serializer()) { AppSettings() })

    val share = ShareLauncher(kakaoEnabled = BuildConfig.KAKAO_NATIVE_APP_KEY.isNotBlank())

    init {
        saved.load()
        settings.load()
    }
}

class LottottoApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.KAKAO_NATIVE_APP_KEY.isNotBlank()) KakaoSdk.init(this, BuildConfig.KAKAO_NATIVE_APP_KEY)
        container = AppContainer(this)
    }
}
