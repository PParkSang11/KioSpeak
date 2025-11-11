package com.example.kiospeak


import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

// --- 앱 테마 정의 ---

/**
 * 앱 전체의 색상 팔레트를 정의합니다.
 * 친근하고 신뢰감을 주는 녹색 계열로 설정.
 */
@OptIn(ExperimentalMaterial3Api::class)
private val KiospeakLightColorScheme = lightColorScheme(
    primary = Color(0xFF006D3E), // 주요 색상 (버튼 등)
    onPrimary = Color.White,
    primaryContainer = Color(0xFF99F7B5),
    onPrimaryContainer = Color(0xFF00210F),
    secondary = Color(0xFF506354),
    onSecondary = Color.White,
    background = Color(0xFFFBFDF8), // 앱 전체 배경
    onBackground = Color(0xFF191C19),
    surface = Color(0xFFFBFDF8), // 카드 배경
    onSurface = Color(0xFF191C19),
    surfaceVariant = Color(0xFFDEE5DA), // 테두리, 구분선
    onSurfaceVariant = Color(0xFF424943),
    error = Color(0xFFBA1A1A),
    onError = Color.White
)

/**
 * 앱 전체에 Material 3 테마를 적용하는 Composable
 */
@Composable
fun KiospeakTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = KiospeakLightColorScheme,
        typography = MaterialTheme.typography.copy(
            // 앱 전체의 기본 폰트 스타일을 약간 크게 조정
            bodyLarge = MaterialTheme.typography.bodyLarge.copy(fontSize = 18.sp),
            titleLarge = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp, fontWeight = FontWeight.Bold),
            headlineMedium = MaterialTheme.typography.headlineMedium.copy(fontSize = 28.sp, fontWeight = FontWeight.Bold)
        ),
        content = content
    )
}


// --- 기획안(Part 2.2) 기반 화면 상태 ---
enum class KioskScreenState {
    START,     // 시작 화면
    ORDERING,  // 주문 화면
    PAYING,    // 결제 화면
    COMPLETE   // 출력 화면
}

// --- 데이터 클래스 ---
data class MenuItem(val id: Int, val name: String, val price: Int)
data class CartItem(val menuItem: MenuItem, val quantity: Int)

// --- LLM이 반환할 구조화된 데이터 ---
@Serializable
data class LlmResponse(
    val action: String, // "ADD", "REMOVE", "PAYMENT", "UNKNOWN"
    val items: List<LlmItem> = emptyList()
)

@Serializable
data class LlmItem(
    val name: String,
    val quantity: Int
)

// --- ViewModels ---

// 메인 ViewModel: 화면 네비게이션 담당
class MainViewModel : ViewModel() {
    var currentScreen by mutableStateOf(KioskScreenState.START)
        private set

    fun navigateTo(screen: KioskScreenState) {
        currentScreen = screen
    }
}

// 주문 ViewModel: '주문 화면'의 복잡한 로직 담당
class OrderViewModel : ViewModel() {
    // 기획안의 메뉴 예시
    val menuItems = listOf(
        MenuItem(1, "라면", 4000),
        MenuItem(2, "돈까스", 8000),
        MenuItem(3, "오므라이스", 7500),
        MenuItem(4, "스팸마요", 5000),
        MenuItem(5, "덮밥", 6000)
    )

    var cartItems = mutableStateListOf<CartItem>()
        private set

    // 기획안의 하단 문구
    var voiceTranscript by mutableStateOf("메뉴를 추가하여 주십시오")
        private set

    // LLM이 추론 중인지 여부를 UI에 알리기 위한 상태
    var isProcessing by mutableStateOf(false)
        private set

    // 화면 이동 이벤트를 KioskApp Composable에 알리기 위한 채널
    // (ViewModel이 다른 ViewModel을 직접 호출하는 것을 방지)
    private val _navigationEvent = Channel<KioskScreenState>()
    val navigationEvent = _navigationEvent.receiveAsFlow()

    // Json 파서 (LLM 응답을 파싱할 때 사용)
    private val jsonParser = Json { ignoreUnknownKeys = true }

    // On-device AI가 호출할 함수 (시뮬레이션)
    fun processVoiceCommand(command: String) {
        // 이미 처리 중이면 중복 호출 방지
        if (isProcessing) return

        voiceTranscript = "\"$command\"" // 1. 인식된 텍스트 표시
        isProcessing = true              // 2. "처리 중" 상태로 변경

        // viewModelScope에서 비동기로 LLM API/SDK 호출
        viewModelScope.launch {
            val llmJsonReponse = callLlmApi(command) // 3. (가짜) LLM API 호출
            parseLlmResponse(llmJsonReponse)         // 4. LLM 응답 파싱
            isProcessing = false                     // 5. "처리 완료" 상태
        }
    }

    /**
     * (가짜) LLM API 또는 On-device AI SDK를 호출하는 함수.
     * 이 함수 내부의 delay와 if/else를 실제 AI 코드로 교체하면 됩니다.
     */
    private suspend fun callLlmApi(command: String): String {
        // (시뮬레이션) On-device AI가 추론하는 데 1.5초가 걸린다고 가정
        delay(1500)

        // LLM이 사용자의 말을 분석하여 JSON으로 반환한다고 가정
        return when {
            command.contains("라면") && command.contains("돈까스") -> {
                """
                {
                    "action": "ADD",
                    "items": [
                        {"name": "라면", "quantity": 1},
                        {"name": "돈까스", "quantity": 1}
                    ]
                }
                """
            }
            command.contains("제거") -> {
                """
                {"action": "REMOVE", "items": [{"name": "라면", "quantity": 1}]}
                """
            }
            command.contains("결제") -> {
                """
                {"action": "PAYMENT"}
                """
            }
            else -> {
                """
                {"action": "UNKNOWN"}
                """
            }
        }
    }

    /**
     * LLM이 반환한 JSON 응답을 파싱하여 실제 장바구니(cartItems)에 적용
     */
    private suspend fun parseLlmResponse(jsonString: String) {
        try {
            val response = jsonParser.decodeFromString<LlmResponse>(jsonString)

            when (response.action) {
                "ADD" -> {
                    var addedItemNames = mutableListOf<String>()
                    response.items.forEach { llmItem ->
                        // LLM이 반환한 아이템 이름(String)을 실제 메뉴(MenuItem)와 매칭
                        val menuItem = menuItems.find { it.name == llmItem.name }
                        if (menuItem != null) {
                            addItem(menuItem, llmItem.quantity)
                            addedItemNames.add(llmItem.name)
                        }
                    }
                    voiceTranscript = "${addedItemNames.joinToString(", ")} 추가 완료"
                }
                "REMOVE" -> {
                    // (간단히) 마지막 아이템 제거
                    if (cartItems.isNotEmpty()) {
                        val removed = cartItems.removeAt(cartItems.size - 1)
                        voiceTranscript = "${removed.menuItem.name} 제거 완료"
                    }
                }
                "PAYMENT" -> {
                    voiceTranscript = "결제 화면으로 이동합니다."
                    // MainViewModel에 결제 화면으로 이동하라고 "이벤트" 전송
                    _navigationEvent.send(KioskScreenState.PAYING)
                }
                "UNKNOWN" -> {
                    voiceTranscript = "죄송합니다. 잘 못들었습니다."
                }
            }
        } catch (e: Exception) {
            // JSON 파싱 실패 또는 예외 처리
            voiceTranscript = "오류가 발생했습니다. 다시 시도해주세요."
        }
    }

    private fun addItem(item: MenuItem, quantity: Int = 1) {
        // 이미 카트에 있는지 확인
        val existingItem = cartItems.find { it.menuItem.id == item.id }
        if (existingItem != null) {
            val index = cartItems.indexOf(existingItem)
            cartItems[index] = existingItem.copy(quantity = existingItem.quantity + 1)
        } else {
            cartItems.add(CartItem(menuItem = item, quantity = quantity))
        }
    }
}

// --- 메인 앱 ---
@OptIn(ExperimentalMaterial3Api::class) // TopAppBarDefaults를 사용하기 위해 추가
@Composable
fun KioskApp(
    mainViewModel: MainViewModel = viewModel(),
    orderViewModel: OrderViewModel = viewModel()
) {
    // KiospeakTheme으로 앱 전체를 감싸서 일관된 디자인 적용
    KiospeakTheme {
        // 현재 화면 상태
        val currentScreen = mainViewModel.currentScreen

        // OrderViewModel의 화면 이동 이벤트를 구독(collect)
        LaunchedEffect(Unit) {
            orderViewModel.navigationEvent.collect { screen ->
                // 이벤트가 발생하면 MainViewModel을 통해 화면 이동
                mainViewModel.navigateTo(screen)
            }
        }

        Scaffold(
            topBar = {
                // 앱 상단에 제목 표시줄 추가
                TopAppBar(
                    title = { Text("키오스피크 (Kiospeak)") },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        titleContentColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding) // Scaffold의 padding 적용
                    .background(MaterialTheme.colorScheme.background) // 테마 배경색 적용
            ) {
                // 기획안의 화면 플로우에 따라 Composable을 교체
                when (currentScreen) {
                    KioskScreenState.START -> StartScreen(
                        onStartOrder = { mainViewModel.navigateTo(KioskScreenState.ORDERING) }
                    )
                    KioskScreenState.ORDERING -> OrderScreen(
                        viewModel = orderViewModel,
                        // "결제하기" 버튼 클릭 시, "결제" 음성 명령과 동일하게 처리
                        onStartPayment = { orderViewModel.processVoiceCommand("결제해줘") }
                    )
                    KioskScreenState.PAYING -> PayingScreen(
                        onPaymentSuccess = { mainViewModel.navigateTo(KioskScreenState.COMPLETE) },
                        onPaymentFail = { mainViewModel.navigateTo(KioskScreenState.ORDERING) } // 결제 실패 시 주문 화면으로
                    )
                    KioskScreenState.COMPLETE -> CompleteScreen(
                        onFinish = {
                            orderViewModel.cartItems.clear() // 장바구니 비우기
                            mainViewModel.navigateTo(KioskScreenState.START) // 시작 화면으로
                        }
                    )
                }
            }
        }
    } // KiospeakTheme ends
}

// --- 1. 시작 화면 (기획안 UI) ---
@Composable
fun StartScreen(onStartOrder: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onStartOrder) // 화면 전체 클릭 가능
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // 시각적 피드백을 위한 아이콘 추가
            Icon(
                imageVector = Icons.Default.Mic,
                contentDescription = "음성 인식 시작",
                modifier = Modifier.size(120.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(24.dp))
            Text(
                text = "주문 하시겠습니까?",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "화면을 터치하거나 '키오스피크'라고 말해주세요.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// --- 2. 주문 화면 (기획안 UI) ---
@Composable
fun OrderScreen(viewModel: OrderViewModel, onStartPayment: () -> Unit) {
    // ViewModel의 상태값 읽기
    val cartItems = viewModel.cartItems
    val menuItems = viewModel.menuItems
    val voiceTranscript = viewModel.voiceTranscript
    val isProcessing = viewModel.isProcessing

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp) // <-- horizontalArrangement를 verticalArrangement로 수정
    ) {
        // 상단: 메뉴 목록
        MenuSection(menuItems = menuItems)

        // 중단: 주문 목록
        CartSection(
            cartItems = cartItems,
            modifier = Modifier.weight(1f) // 남은 공간 모두 차지
        )

        // 하단: 음성 피드백 및 결제 버튼
        VoiceFeedbackSection(
            text = voiceTranscript,
            isLoading = isProcessing,
            onStartPayment = onStartPayment
        )

        // (시뮬레이션) 음성 명령 테스트 버튼 (스타일 변경)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { viewModel.processVoiceCommand("라면 1개와 돈까스 1개 추가") }, enabled = !isProcessing) { Text("라면+돈까스") }
            OutlinedButton(onClick = { viewModel.processVoiceCommand("1개 제거") }, enabled = !isProcessing) { Text("제거") }
            OutlinedButton(onClick = { viewModel.processVoiceCommand("결제해줘") }, enabled = !isProcessing) { Text("결제") }
        }
    }
}

@Composable
fun MenuSection(menuItems: List<MenuItem>) {
    // 밋밋한 Box + border 대신 Card를 사용해 입체감(그림자)과 둥근 모서리 적용
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp), // 높이 고정
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                "메뉴",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn {
                items(menuItems) { item ->
                    // 메뉴 아이템 스타일 개선
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${item.id}. ${item.name}",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${item.price}원",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Divider(modifier = Modifier.padding(vertical = 4.dp)) // 구분선
                }
            }
        }
    }
}

@Composable
fun CartSection(cartItems: List<CartItem>, modifier: Modifier = Modifier) {
    // 여기도 Card로 변경
    Card(
        modifier = modifier // weight(1f)가 적용된 modifier
            .fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                "주문 목록",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn {
                items(cartItems.size) { index ->
                    val item = cartItems[index]
                    Text(
                        "${index + 1}. ${item.menuItem.name} ${item.quantity}개",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Divider(modifier = Modifier.padding(vertical = 4.dp))
                }
            }
        }
    }
}

@Composable
fun VoiceFeedbackSection(text: String, isLoading: Boolean, onStartPayment: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier.height(60.dp), // 로딩/텍스트 영역 높이 고정 (UI 점프 방지)
            contentAlignment = Alignment.Center
        ) {
            // LLM이 추론 중일 때 로딩 인디P케이터 표시
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.padding(8.dp))
                // Text("분석 중...", ...) // "분석 중" 텍스트는 불필요할 수 있음
            } else {
                Text(
                    text = text,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(8.dp)
                )
            }
        }

        Text(
            text = "메뉴 추가가 완료 되었을 시 결제해주십시오",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        // 기본 Button 대신 FilledTonalButton을 사용해 중요하지만 과하지 않게 강조
        FilledTonalButton(
            onClick = onStartPayment,
            enabled = !isLoading, // 로딩 중에는 버튼 비활성화
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            )
        ) {
            Text("결제하기 (음성: '결제해줘')", fontSize = 18.sp)
        }
    }
}

// --- 3. 결제 화면 (기획안 UI) ---
@Composable
fun PayingScreen(onPaymentSuccess: () -> Unit, onPaymentFail: () -> Unit) {
    // LaunchedEffect: 이 화면이 "시작"될 때 딱 한 번만 실행
    LaunchedEffect(Unit) {
        // (시뮬레이션)
        // 1. 외부 결제 앱 호출
        // 2. 3초간 대기 (결제 진행 중)
        delay(3000)
        // 3. 결제 성공했다고 가정
        onPaymentSuccess()
        // (만약 실패했다면 onPaymentFail() 호출)
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "결제 중입니다....",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(32.dp))
            CircularProgressIndicator(
                modifier = Modifier.size(64.dp),
                color = MaterialTheme.colorScheme.primary, // 테마 색상 적용
                strokeWidth = 6.dp
            )
        }
    }
}

// --- 4. 출력 화면 (기획안 UI) ---
@Composable
fun CompleteScreen(onFinish: () -> Unit) {
    // 5초 후에 자동으로 처음 화면으로 돌아감
    LaunchedEffect(Unit) {
        delay(5000)
        onFinish()
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(16.dp)
        ) {
            // 성공 아이콘 추가
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = "결제 완료",
                modifier = Modifier.size(100.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(24.dp))
            Text(
                text = "결제가 완료 되었습니다.",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "영수증과 주문번호를\n출력해 주십시오",
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(32.dp))
            Button(onClick = onFinish) {
                Text("처음으로 돌아가기", fontSize = 18.sp)
            }
        }
    }
}

// --- Previews ---
@Preview(showBackground = true, name = "1. 시작 화면 (v3)")
@Composable
fun StartScreenPreview() {
    KiospeakTheme {
        StartScreen(onStartOrder = {})
    }
}

@Preview(showBackground = true, name = "2. 주문 화면 (v3)")
@Composable
fun OrderScreenEmptyPreview() {
    KiospeakTheme {
        OrderScreen(viewModel = OrderViewModel(), onStartPayment = {})
    }
}

@Preview(showBackground = true, name = "3. 결제 화면 (v3)")
@Composable
fun PayingScreenPreview() {
    KiospeakTheme {
        PayingScreen(onPaymentSuccess = {}, onPaymentFail = {})
    }
}

@Preview(showBackground = true, name = "4. 출력(완료) 화면 (v3)")
@Composable
fun CompleteScreenPreview() {
    KiospeakTheme {
        CompleteScreen(onFinish = {})
    }
}