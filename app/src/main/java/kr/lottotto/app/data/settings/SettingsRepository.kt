package kr.lottotto.app.data.settings

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kr.lottotto.app.data.JsonFileStore

@Serializable
enum class ThemeSetting { SYSTEM, LIGHT, DARK }

/** 앱 내 글씨 크기 3단계 (기본 1배·크게 1.15배·아주 크게 1.3배). */
@Serializable
enum class FontSetting(val scale: Float) { BASE(1f), LARGE(1.15f), XLARGE(1.3f) }

/** 알림 설정 (R14~R18). 두 알림 모두 꺼진 상태로 시작한다. [dayOfWeek]는 월=1 … 일=7. */
@Serializable
data class NotifySettings(
    val buy: Boolean = false,
    val result: Boolean = false,
    val showNumbers: Boolean = true,
    val dayOfWeek: Int = 6,
    val hour: Int = 18,
    val minute: Int = 0,
)

/**
 * cameraAsked·notifyAsked: 권한을 한 번이라도 요청했는지 (영구 거부 판별용, G7).
 * seenRound: 결과를 앱에서 봤거나 알림으로 보낸 최신 회차, missedRound: 미수신 안내를 보낸 회차 (회차당 한 번만 알림, R15·R17).
 */
@Serializable
data class AppSettings(
    val version: Int = 1,
    val theme: ThemeSetting = ThemeSetting.SYSTEM,
    val font: FontSetting = FontSetting.BASE,
    val cameraAsked: Boolean = false,
    val notifyAsked: Boolean = false,
    val notify: NotifySettings = NotifySettings(),
    val seenRound: Int? = null,
    val missedRound: Int? = null,
    /** 예약해 둔 구매 알림 시각. 재부팅·업데이트로 울리지 못했는지 확인한다 (R19). */
    val buyDueAtEpochMs: Long? = null,
    val backupAtEpochMs: Long? = null,
)

class SettingsRepository(private val store: JsonFileStore<AppSettings>) {
    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    fun load() {
        _settings.value = store.read()
    }

    /** 화면과 백그라운드 확인이 함께 부르므로, 읽고 바꾸고 쓰는 동안 겹치지 않게 한다. */
    @Synchronized
    fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        try {
            store.write(next)
        } catch (e: java.io.IOException) {
            android.util.Log.e("SettingsRepository", "설정 파일 쓰기 실패", e)
        }
    }
}
