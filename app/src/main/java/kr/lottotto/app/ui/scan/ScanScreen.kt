package kr.lottotto.app.ui.scan

import kr.lottotto.app.domain.TicketBook
import kr.lottotto.app.ui.ScanMode
import kr.lottotto.app.ui.ScanToast
import kr.lottotto.app.ui.format.Fmt
import kr.lottotto.app.ui.kit.Meta
import kr.lottotto.app.ui.theme.lc
import kr.lottotto.app.ui.ticket.waitText
import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer
import kotlinx.coroutines.delay
import kr.lottotto.app.ui.Env
import kr.lottotto.app.ui.ScanPhase
import kr.lottotto.app.ui.kit.BtnRow
import kr.lottotto.app.ui.kit.BtnStyle
import kr.lottotto.app.ui.kit.Ic
import kr.lottotto.app.ui.kit.IconBtn
import kr.lottotto.app.ui.kit.LButton
import kr.lottotto.app.ui.kit.LIcon
import kr.lottotto.app.ui.kit.TextBtn
import kr.lottotto.app.ui.kit.flex
import kr.lottotto.app.ui.theme.LottoType
import java.util.concurrent.Executors

/** 카메라 권한 상태 (G7): 묻기 전·허용·거부(다시 요청 가능)·영구 거부(설정에서만 허용). */
enum class CamPerm { ASK, GRANTED, DENIED, PERMANENT }

fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun cameraPermission(context: Context, asked: Boolean): CamPerm {
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) return CamPerm.GRANTED
    if (!asked) return CamPerm.ASK
    val act = context.findActivity() ?: return CamPerm.DENIED
    return if (act.shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)) CamPerm.DENIED else CamPerm.PERMANENT
}

fun openAppSettings(context: Context) {
    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

private const val FAIL_AFTER_MS = 15_000L

/** 종이 복권 QR 촬영 (FR-005). 전체 화면·어두운 배경. 촬영 이미지는 메모리에서 해석 후 폐기 (SEC-001). */
@Composable
fun ScanScreen(env: Env) {
    val ctx = LocalContext.current
    val vm = env.vm
    var perm by remember { mutableStateOf(cameraPermission(ctx, env.settings.cameraAsked)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        vm.markCameraAsked()
        perm = if (granted) CamPerm.GRANTED else cameraPermission(ctx, asked = true)
    }
    // 첫 진입 시에만 권한 요청 (AC-005·AC-014)
    LaunchedEffect(Unit) { if (perm == CamPerm.ASK) launcher.launch(Manifest.permission.CAMERA) }
    // 설정에서 허용하고 돌아오면 다시 확인
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (perm != CamPerm.ASK) perm = cameraPermission(ctx, asked = true)
    }

    // 어두운 화면이므로 상태 표시줄 아이콘을 밝게
    val view = androidx.compose.ui.platform.LocalView.current
    DisposableEffect(Unit) {
        val ctl = ctx.findActivity()?.window?.let { androidx.core.view.WindowCompat.getInsetsController(it, view) }
        val prev = ctl?.isAppearanceLightStatusBars
        ctl?.isAppearanceLightStatusBars = false
        onDispose { if (prev != null) ctl.isAppearanceLightStatusBars = prev }
    }

    val scan = env.ui.scan
    Column(Modifier.fillMaxSize().background(Color(0xFF0D0E11)).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBtn(Ic.CLOSE, "닫기", { vm.back() }, tint = Color.White)
            Text(if (scan.mode == ScanMode.SAVE) "용지 저장" else "종이 복권 확인", Modifier.weight(1f).semantics { heading() }, style = LottoType.title, color = Color.White)
            if (perm == CamPerm.GRANTED && (scan.phase != ScanPhase.FOUND || scan.mode == ScanMode.SAVE)) {
                TextBtn(if (scan.flash) "플래시 끄기" else "플래시", vm::toggleFlash, icon = Ic.FLASH, color = Color.White)
            }
        }
        when (perm) {
            CamPerm.GRANTED -> CameraArea(env, Modifier.weight(1f))
            CamPerm.ASK -> Box(Modifier.weight(1f))
            CamPerm.DENIED, CamPerm.PERMANENT -> Denied(
                Modifier.weight(1f),
                onManual = { vm.openManual() },
                retryLabel = if (perm == CamPerm.DENIED) "다시 허용" else "설정에서 허용",
                onRetry = { if (perm == CamPerm.DENIED) launcher.launch(Manifest.permission.CAMERA) else openAppSettings(ctx) },
            )
        }
    }
}

@Composable
private fun Denied(modifier: Modifier, onManual: () -> Unit, retryLabel: String, onRetry: () -> Unit) {
    Column(modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)) {
        LIcon(Ic.CAMOFF, tint = Color.White, size = 48.dp)
        Text("카메라를 쓸 수 없습니다", style = LottoType.title, color = Color.White)
        Text("카메라 권한이 꺼져 있습니다.\n회차와 번호를 직접 입력할 수 있습니다.", style = LottoType.body, color = Color(0xFFC7CBD4), textAlign = TextAlign.Center)
        LButton("직접 입력", onManual, Modifier.fillMaxWidth(), style = BtnStyle.LIGHT, icon = Ic.PENCIL, large = true)
        LButton(retryLabel, onRetry, Modifier.fillMaxWidth(), style = BtnStyle.ON_DARK, large = true)
    }
}

@Composable
private fun CameraArea(env: Env, modifier: Modifier) {
    val vm = env.vm
    val scan = env.ui.scan
    val save = scan.mode == ScanMode.SAVE
    var camera by remember { mutableStateOf<Camera?>(null) }
    val scanning = scan.phase == ScanPhase.SCANNING

    // 일정 시간 안에 읽지 못하면 실패 안내 (반사광·훼손)
    // 한 장이라도 저장한 연속 촬영에서는 다음 용지를 꺼내는 시간이므로 실패로 보지 않는다
    LaunchedEffect(scan.attempt, scan.phase) {
        if (scan.phase == ScanPhase.SCANNING && scan.added.isEmpty()) {
            delay(FAIL_AFTER_MS)
            vm.scanFail()
        }
    }
    LaunchedEffect(camera, scan.flash) { camera?.cameraControl?.enableTorch(scan.flash) }

    Box(modifier.fillMaxWidth()) {
        CameraPreview(active = scanning, onCamera = { camera = it }, onDecoded = vm::scanRaw)
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Finder(found = scan.phase == ScanPhase.FOUND)
            }
            val hint = when (scan.phase) {
                ScanPhase.FOUND -> if (scan.toast == null) "QR을 읽었습니다" else ""
                ScanPhase.SCANNING -> if (save && scan.added.isNotEmpty()) "다음 용지를 네모 안에 맞춰 주세요" else "복권의 QR을 네모 안에 맞춰 주세요"
                ScanPhase.FAIL -> ""
            }
            scan.toast?.let { ToastBox(it) }
            if (hint.isNotEmpty()) Text(hint, Modifier.padding(12.dp).semantics { liveRegion = LiveRegionMode.Polite }, style = LottoType.body.copy(fontWeight = FontWeight.Bold), color = Color.White, textAlign = TextAlign.Center)
            if (scan.phase == ScanPhase.FAIL) {
                Column(
                    Modifier.fillMaxWidth().padding(16.dp).clip(RoundedCornerShape(20.dp)).background(Color(0xFF1A1D24)).padding(16.dp)
                        .semantics { liveRegion = LiveRegionMode.Assertive },
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LIcon(Ic.ALERT, tint = Color(0xFFFF9088))
                        Text("QR을 읽지 못했습니다", style = LottoType.label, color = Color.White)
                    }
                    Text("빛 반사를 피하고 복권을 평평하게 펴 주세요.", style = LottoType.body, color = Color(0xFFC7CBD4))
                    BtnRow {
                        LButton("다시 촬영", vm::scanRetry, flex(), style = BtnStyle.PRIMARY, icon = Ic.REFRESH)
                        LButton("직접 입력", { vm.openManual() }, flex(), style = BtnStyle.ON_DARK, icon = Ic.PENCIL)
                    }
                }
            } else if (save && scan.added.isNotEmpty()) {
                ScanTray(env)
            } else {
                // 촬영 중에도 직접 입력 상시 제공
                LButton("직접 입력", { vm.openManual() }, Modifier.fillMaxWidth().padding(16.dp), style = BtnStyle.ON_DARK, icon = Ic.PENCIL, large = true)
            }
        }
    }
}

/** 방금 읽은 용지 안내 (저장함·이미 저장한 용지). */
@Composable
private fun ToastBox(t: ScanToast) {
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 12.dp).clip(RoundedCornerShape(12.dp)).background(Color.White).padding(horizontal = 16.dp, vertical = 10.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LIcon(if (t.good) Ic.CHECK else Ic.INFO, tint = if (t.good) Color(0xFF18753A) else Color(0xFF7F4E00))
        Text(t.text, style = LottoType.label, color = Color(0xFF14161B))
    }
}

/** 연속 촬영에서 저장한 용지 수와 마침 (R7). */
@Composable
private fun ScanTray(env: Env) {
    val vm = env.vm
    val ids = env.ui.scan.added
    val last = env.tickets.firstOrNull { it.id == ids.last() }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)).background(lc.surface).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("${ids.size}장 저장", Modifier.weight(1f), style = LottoType.title, color = lc.text)
            TextBtn("방금 것 취소", vm::scanUndo, color = lc.primary)
        }
        if (last != null) {
            val r = TicketBook.judge(last.games, env.draws.draws[last.round])
            Meta("${last.round}회 · ${last.games.size}게임 · ${r?.let { Fmt.tally(it.tally) } ?: env.waitText(last.round)}")
        }
        BtnRow {
            LButton("직접 입력", { vm.openManual() }, flex(), icon = Ic.PENCIL, large = true)
            LButton("완료", vm::scanDone, flex(), style = BtnStyle.PRIMARY, large = true)
        }
    }
}

/** QR 맞춤 네모 틀. 움직이는 가로선 없이 틀만 보여 주고, 읽으면 초록색으로 바뀐다. */
@Composable
private fun Finder(found: Boolean) {
    Box(Modifier.size(260.dp).border(3.dp, if (found) Color(0xFF7FD79D) else Color.White, RoundedCornerShape(18.dp)))
}

@Composable
private fun CameraPreview(active: Boolean, onCamera: (Camera) -> Unit, onDecoded: (String) -> Unit) {
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val activeState by rememberUpdatedState(active)
    val decoded by rememberUpdatedState(onDecoded)
    val executor = remember { Executors.newSingleThreadExecutor() }
    val previewView = remember { PreviewView(ctx).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }
    val reader = remember {
        MultiFormatReader().apply { setHints(mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE), DecodeHintType.TRY_HARDER to true)) }
    }
    DisposableEffect(owner) {
        // 화면이 정리된 뒤 늦게 도착한 준비 콜백이 카메라를 다시 켜지 않도록 표시한다 (R5)
        var disposed = false
        val future = ProcessCameraProvider.getInstance(ctx)
        future.addListener({
            if (disposed) return@addListener
            val provider = future.get()
            val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
            val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
            analysis.setAnalyzer(executor) { img ->
                val text = if (activeState) decode(reader, img) else null
                img.close()
                if (text != null) previewView.post { if (activeState) decoded(text) }
            }
            provider.unbindAll()
            onCamera(provider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis))
        }, ContextCompat.getMainExecutor(ctx))
        onDispose {
            disposed = true
            if (future.isDone) runCatching { future.get().unbindAll() }
            executor.shutdown()
        }
    }
    AndroidView({ previewView }, Modifier.fillMaxSize())
}

/** Y 평면만 사용해 QR 해석. 프레임은 파일로 저장하지 않는다. */
private fun decode(reader: MultiFormatReader, img: ImageProxy): String? {
    val plane = img.planes[0]
    val buf = plane.buffer
    val rowStride = plane.rowStride
    val w = img.width
    val h = img.height
    val data = ByteArray(w * h)
    buf.rewind()
    if (rowStride == w) {
        buf.get(data, 0, minOf(data.size, buf.remaining()))
    } else {
        for (row in 0 until h) {
            buf.position(row * rowStride)
            buf.get(data, row * w, w)
        }
    }
    val src = PlanarYUVLuminanceSource(data, w, h, 0, 0, w, h, false)
    return try {
        reader.decodeWithState(BinaryBitmap(HybridBinarizer(src))).text
    } catch (e: NotFoundException) {
        null
    } catch (e: ReaderException) {
        null
    } finally {
        reader.reset()
    }
}
