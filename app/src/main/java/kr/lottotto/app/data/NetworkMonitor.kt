package kr.lottotto.app.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 온라인 여부 (FR-011). 뽑기·저장·비교는 오프라인 동작, 새 결과 조회·카톡 보내기만 연결 필요.
 * 기본 네트워크 콜백이 알려 주는 상태를 그대로 쓴다. (onLost 시점에 activeNetwork를 다시 조회하면
 * 끊긴 네트워크가 아직 남아 있어 온라인으로 잘못 판정되는 문제가 있었다 — QA 결함)
 */
class NetworkMonitor(context: Context) {
    private val cm = context.getSystemService(ConnectivityManager::class.java)
    private val _online = MutableStateFlow(initial())
    val online: StateFlow<Boolean> = _online.asStateFlow()

    init {
        cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                _online.value = usable(caps)
            }

            override fun onLost(network: Network) {
                _online.value = false
            }

            override fun onUnavailable() {
                _online.value = false
            }
        })
    }

    fun isOnline(): Boolean = _online.value

    private fun initial(): Boolean = cm.getNetworkCapabilities(cm.activeNetwork)?.let(::usable) ?: false

    private fun usable(caps: NetworkCapabilities) =
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}
