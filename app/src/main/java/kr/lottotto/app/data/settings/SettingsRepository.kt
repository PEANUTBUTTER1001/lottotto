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

/** cameraAsked: 카메라 권한을 한 번이라도 요청했는지 (영구 거부 판별용, G7). */
@Serializable
data class AppSettings(
    val version: Int = 1,
    val theme: ThemeSetting = ThemeSetting.SYSTEM,
    val font: FontSetting = FontSetting.BASE,
    val cameraAsked: Boolean = false,
)

class SettingsRepository(private val store: JsonFileStore<AppSettings>) {
    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    fun load() {
        _settings.value = store.read()
    }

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
