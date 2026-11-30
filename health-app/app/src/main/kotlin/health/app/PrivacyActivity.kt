package health.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Health Connect가 권한 요청 전에 띄우는 '데이터 사용 설명' 화면 */
class PrivacyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Column(
                    Modifier.fillMaxSize().background(Color.White).safeDrawingPadding().padding(20.dp)
                ) {
                    Text("건강 데이터 사용", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(12.dp))
                    Text("운동 기록(시간, 거리, 심박, 걸음 수)을 읽어 러닝 기록과 계획 조정에 씁니다.")
                    Spacer(Modifier.height(8.dp))
                    Text("읽은 데이터는 이 폰 안에서만 쓰고, 외부로 보내지 않습니다.")
                }
            }
        }
    }
}
