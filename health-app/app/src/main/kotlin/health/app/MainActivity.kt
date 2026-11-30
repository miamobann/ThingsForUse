package health.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import kotlinx.coroutines.launch

private val Accent = Color(0xFFFF5A1F)
private val Sub = Color(0xFF5D636B)
private val Card = Color(0xFFF3F4F5)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Accent, onPrimary = Color.White)) {
                TestScreen()
            }
        }
    }
}

@Composable
private fun TestScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sdkStatus = remember { HealthConnectClient.getSdkStatus(context) }
    val source = remember(sdkStatus) {
        if (sdkStatus == HealthConnectClient.SDK_AVAILABLE) HealthSource(context) else null
    }

    var granted by remember { mutableStateOf<Set<String>>(emptySet()) }
    var sessions by remember { mutableStateOf<List<RunSession>?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { result -> granted = result }

    LaunchedEffect(source) {
        if (source != null) granted = source.grantedPermissions()
    }

    Column(
        Modifier.fillMaxSize().background(Color.White).safeDrawingPadding().padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(16.dp))
        Text("Health Connect 연동 테스트", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        Text("삼성 헬스 기록이 이 앱까지 넘어오는지 확인해요.", color = Sub, fontSize = 14.sp)
        Spacer(Modifier.height(16.dp))

        StatusRow("Health Connect", sdkStatusText(sdkStatus), sdkStatus == HealthConnectClient.SDK_AVAILABLE)
        StatusRow(
            "읽기 권한",
            "${READ_PERMISSIONS.count { it in granted }} / ${READ_PERMISSIONS.size}개 허용",
            granted.containsAll(READ_PERMISSIONS),
        )
        Spacer(Modifier.height(12.dp))

        if (source != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { permissionLauncher.launch(READ_PERMISSIONS) }) { Text("권한 요청") }
                OutlinedButton(onClick = {
                    runCatching {
                        context.startActivity(Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS))
                    }.onFailure { message = "Health Connect 설정을 열 수 없어요: ${it.message}" }
                }) { Text("Health Connect 설정") }
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    scope.launch {
                        loading = true
                        message = null
                        runCatching { source.recentSessions(granted, days = 30) }
                            .onSuccess {
                                sessions = it
                                if (it.isEmpty()) message = "최근 30일 운동 기록이 없어요. 삼성 헬스의 Health Connect 동기화가 켜져 있는지 확인해 주세요."
                            }
                            .onFailure { message = "불러오기 실패: ${it.javaClass.simpleName} ${it.message ?: ""}" }
                        loading = false
                    }
                },
                enabled = !loading && ExerciseRead in granted,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Accent),
            ) { Text(if (loading) "불러오는 중…" else "최근 30일 운동 불러오기", fontSize = 16.sp) }
        }

        message?.let {
            Spacer(Modifier.height(10.dp))
            Text(it, color = Sub, fontSize = 14.sp)
        }

        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(sessions.orEmpty()) { SessionCard(it) }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun StatusRow(label: String, value: String, ok: Boolean) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Sub)
        Text(value, fontWeight = FontWeight.Bold, color = if (ok) Color(0xFF12804A) else Accent)
    }
}

@Composable
private fun SessionCard(s: RunSession) {
    Column(
        Modifier.fillMaxWidth().background(Card, RoundedCornerShape(16.dp)).padding(14.dp)
    ) {
        Text("${s.typeName} · ${s.startText}", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        if (!s.title.isNullOrBlank()) Text(s.title, color = Sub, fontSize = 13.sp)
        Spacer(Modifier.height(6.dp))
        Field("운동 시간", s.durationText)
        Field("거리", s.distanceKm?.let { "%.2f km".format(it) } ?: "없음")
        Field("평균 페이스", s.paceText ?: "계산 불가")
        Field("심박 (평균/최고)", if (s.hrAvg != null) "${s.hrAvg} / ${s.hrMax} bpm" else "없음")
        Field("걸음 수", s.steps?.toString() ?: "없음")
        Field("구간 · 랩", "${s.segmentCount}개 · ${s.lapCount}개")
        Field("경로", s.routeText)
        Field("보낸 앱", s.sourcePackage)
    }
}

@Composable
private fun Field(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Sub, fontSize = 14.sp)
        Text(value, fontSize = 14.sp)
    }
}

private fun sdkStatusText(status: Int): String = when (status) {
    HealthConnectClient.SDK_AVAILABLE -> "사용 가능"
    HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> "업데이트 필요"
    else -> "사용 불가"
}
