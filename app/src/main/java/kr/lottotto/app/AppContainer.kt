package kr.lottotto.app

import android.app.Application
import android.content.Context
import com.kakao.sdk.common.KakaoSdk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kr.lottotto.app.data.JsonFileStore
import kr.lottotto.app.data.NetworkMonitor
import kr.lottotto.app.data.draw.DrawFile
import kr.lottotto.app.data.draw.DrawRepository
import kr.lottotto.app.data.draw.OfficialDrawSource
import kr.lottotto.app.data.draw.RemoteDrawSource
import kr.lottotto.app.data.saved.BundleFile
import kr.lottotto.app.data.saved.SavedBundleRepository
import kr.lottotto.app.data.saved.SavedFile
import kr.lottotto.app.data.saved.SavedPickRepository
import kr.lottotto.app.data.saved.SavedTicketRepository
import kr.lottotto.app.data.saved.TicketFile
import kr.lottotto.app.data.settings.AppSettings
import kr.lottotto.app.data.settings.SettingsRepository
import kr.lottotto.app.notify.BackgroundJobs
import kr.lottotto.app.share.ShareLauncher
import kr.lottotto.app.widget.WidgetHost
import java.io.File
import java.io.IOException

/** 수동 의존성 구성 (DI 라이브러리 미사용). 모든 저장은 앱 내부 저장소(filesDir) 한정 (SEC-001). */
class AppContainer(private val context: Context) {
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

    val bundles = SavedBundleRepository(JsonFileStore(File(files, "saved_games.json"), BundleFile.serializer()) { BundleFile() })

    val tickets = SavedTicketRepository(JsonFileStore(File(files, "saved_tickets.json"), TicketFile.serializer()) { TicketFile() })

    val jobs = BackgroundJobs(context, settings, draws, tickets)

    val share = ShareLauncher(kakaoEnabled = BuildConfig.KAKAO_NATIVE_APP_KEY.isNotBlank())

    init {
        saved.load()
        bundles.load()
        tickets.load()
        settings.load()
    }

    /** 앱이 켜질 때: 예약을 현재 설정에 맞추고, 당첨번호·용지가 바뀌면 위젯을 새로 그린다. */
    fun start(scope: CoroutineScope) {
        jobs.syncAll(alarmsLost = false)
        scope.launch {
            combine(draws.state.map { it.draws }.distinctUntilChanged(), tickets.items) { d, t -> d to t }
                .drop(1)
                .collect { WidgetHost.refresh(context) }
        }
    }
}

class LottottoApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.KAKAO_NATIVE_APP_KEY.isNotBlank()) KakaoSdk.init(this, BuildConfig.KAKAO_NATIVE_APP_KEY)
        container = AppContainer(this)
        container.start(CoroutineScope(SupervisorJob() + Dispatchers.Default))
    }
}
