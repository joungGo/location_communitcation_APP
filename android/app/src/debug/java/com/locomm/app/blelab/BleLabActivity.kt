package com.locomm.app.blelab

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.locomm.app.core.ble.BeaconLayout
import com.locomm.app.core.ble.DetectionEndReason
import com.locomm.app.core.ble.DetectionRuntime
import com.locomm.app.core.ble.DetectionState
import com.locomm.app.core.ble.RadioStatus
import com.locomm.app.designsystem.LoCommTheme
import kotlinx.coroutines.delay

/** 실기기 2대로 블루투스 감지를 시험하는 화면(워크플로 가정 A7). 디버그 빌드에만 들어간다. */
class BleLabActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LoCommTheme {
                BleLabScreen()
            }
        }
    }
}

private val distances = listOf("1m", "3m", "5m", "10m", "15m", "벽 너머")

@Composable
private fun BleLabScreen() {
    val context = LocalContext.current
    val state by DetectionRuntime.state.collectAsState()
    val run by BleLabRecorder.run.collectAsState()
    var settings by remember { mutableStateOf(LabSettings()) }
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = SystemClock.elapsedRealtime()
            delay(1_000)
        }
    }
    val askPermissions =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            BleLabRecorder.start(context, settings)
        }
    val askBluetooth = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {}

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(LoCommTheme.colors.backgroundNeutralPrimary)
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "블루투스 시험",
            style = LoCommTheme.typography.title3,
            color = LoCommTheme.colors.foregroundNeutralPrimary,
        )
        when (val current = state) {
            is DetectionState.Off -> {
                Line(current.reason.describe())
                Toggle("토큰을 스캔 응답에 싣기", settings.layout == BeaconLayout.SCAN_RESPONSE) { on ->
                    settings =
                        settings.copy(layout = if (on) BeaconLayout.SCAN_RESPONSE else BeaconLayout.SERVICE_DATA)
                }
                Toggle("CPU 깨워 두기", settings.keepCpuAwake) { settings = settings.copy(keepCpuAwake = it) }
                Button(onClick = { askPermissions.launch(permissionsToAsk()) }, modifier = Modifier.fillMaxWidth()) {
                    Text("감지 켜기")
                }
            }

            is DetectionState.On -> {
                Line("내 토큰 ${current.token?.hex ?: "-"}")
                Line("광고 ${current.advertising.describe()} · 스캔 ${current.scanning.describe()}")
                Line("${(current.endsAt - now).coerceAtLeast(0).asDuration()} 뒤 자동으로 꺼져요")
                if (!current.bluetoothOn) {
                    OutlinedButton(
                        onClick = { askBluetooth.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("블루투스 켜기") }
                }
                Button(onClick = { DetectionRuntime.stop(context) }, modifier = Modifier.fillMaxWidth()) {
                    Text("감지 끄기")
                }
            }
        }
        run?.let { RunResult(it, now, detecting = state is DetectionState.On) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RunResult(
    run: LabRun,
    now: Long,
    detecting: Boolean,
) {
    val context = LocalContext.current
    val log = run.log
    Heading("들린 신호")
    if (log.tokens.isEmpty()) Line("아직 없어요")
    log.tokens.values.sortedByDescending { it.lastSeenAt }.take(MAX_TOKENS_SHOWN).forEach {
        Line("${it.token.hex} · ${it.lastRssi}dBm · ${it.count}번 · ${(now - it.lastSeenAt).asDuration()} 전")
    }
    if (detecting) {
        Line("가장 긴 끊김 ${log.gapAt(now).asDuration()}")
        Line("30초 보고 ${log.reportCount}번, 가장 긴 간격 ${log.longestReportGapMillis.asDuration()}")
    }

    Heading("거리별 신호 세기")
    Line(log.sampling?.let { "${it.label} 재는 중 (20초)" } ?: "두 휴대폰을 떨어뜨려 놓고 거리를 누르세요")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        distances.forEach { distance ->
            OutlinedButton(
                onClick = { BleLabRecorder.sample(distance) },
                enabled = detecting && log.sampling == null,
            ) { Text(distance) }
        }
    }
    log.samples.forEach { Line(it.describe()) }

    Button(
        onClick = {
            val send =
                Intent(Intent.ACTION_SEND)
                    .setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, BleLabRecorder.summary(context))
            context.startActivity(Intent.createChooser(send, "시험 결과 보내기"))
        },
        modifier = Modifier.fillMaxWidth(),
    ) { Text("시험 결과 보내기") }
}

@Composable
private fun Heading(text: String) {
    Text(
        text = text,
        style = LoCommTheme.typography.headline1,
        color = LoCommTheme.colors.foregroundNeutralPrimary,
    )
}

@Composable
private fun Line(text: String) {
    Text(
        text = text,
        style = LoCommTheme.typography.body2Normal,
        color = LoCommTheme.colors.foregroundNeutralSecondary,
    )
}

@Composable
private fun Toggle(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = LoCommTheme.typography.body1Normal,
            color = LoCommTheme.colors.foregroundNeutralPrimary,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = checked, onCheckedChange = null)
    }
}

private fun permissionsToAsk(): Array<String> =
    buildList {
        addAll(DetectionRuntime.requiredPermissions)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
    }.toTypedArray()

private fun DetectionEndReason?.describe(): String =
    when (this) {
        null -> "감지가 꺼져 있어요"
        DetectionEndReason.USER -> "감지를 껐어요"
        DetectionEndReason.TIME_LIMIT -> "2시간이 지나 감지를 껐어요"
        DetectionEndReason.PERMISSION_MISSING -> "근처 기기 권한이 필요해요"
    }

private fun RadioStatus.describe(): String =
    when (this) {
        RadioStatus.Off -> "꺼짐"
        RadioStatus.On -> "켜짐"
        RadioStatus.Unsupported -> "지원 안 함"
        is RadioStatus.Failed -> "오류 $code"
    }

private const val MAX_TOKENS_SHOWN = 10
