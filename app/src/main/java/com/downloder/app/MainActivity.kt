package com.downloder.app

import android.os.Bundle
import android.util.Patterns
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val Background = Color(0xFF0D0E13)
private val SurfaceDark = Color(0xFF191A23)
private val Purple = Color(0xFF9365F5)
private val White = Color(0xFFF8F7FC)
private val Muted = Color(0xFF92939F)
private val BorderDark = Color(0xFF30313C)
private val NavBg = Color(0xFF15161D)
private val NavBorder = Color(0xFF292A34)
private val AccentCardBg = Color(0xFF1C1729)
private val AccentText = Color(0xFFC6AAFF)
private val ErrorColor = Color(0xFFFF6B8B)
private val ErrorBg = Color(0xFF2B1620)

enum class AppDestination(val icon: String, val label: String) {
    HOME("⌂", "Home"),
    DOWNLOADS("↓", "Downloads"),
    HISTORY("◷", "Histórico"),
    SETTINGS("⚙", "Ajustes")
}

enum class PlatformType(val icon: String, val displayName: String) {
    INSTAGRAM("◎", "Instagram"),
    TIKTOK("♪", "TikTok"),
    PINTEREST("P", "Pinterest"),
    UNKNOWN("?", "Não reconhecida")
}

enum class FeedbackTone {
    INFO,
    SUCCESS,
    ERROR
}

data class AnalyzedLinkItem(
    val url: String,
    val platform: PlatformType
)

data class DownloadedVideoItem(
    val id: String,
    val title: String,
    val url: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = Background,
                    surface = SurfaceDark,
                    primary = Purple,
                    onPrimary = White,
                    onBackground = White,
                    onSurface = White
                )
            ) {
                DownloderApp()
            }
        }
    }
}

@Composable
fun DownloderApp() {
    val coroutineScope = rememberCoroutineScope()
    val clipboardManager = LocalClipboardManager.current

    var link by remember { mutableStateOf("") }
    var currentDestination by remember { mutableStateOf(AppDestination.HOME) }
    var feedbackMessage by remember { mutableStateOf("") }
    var feedbackTone by remember { mutableStateOf(FeedbackTone.INFO) }
    var isAnalyzing by remember { mutableStateOf(false) }

    val historyItems = remember { mutableStateListOf<AnalyzedLinkItem>() }
    val downloadedItems = remember { mutableStateListOf<DownloadedVideoItem>() }

    var autoDetectClipboard by remember { mutableStateOf(true) }
    var wifiOnly by remember { mutableStateOf(false) }
    var saveHistory by remember { mutableStateOf(true) }
    var preferredQuality by remember { mutableStateOf("1080p") }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            AppTopHeader()
            HorizontalDivider(color = Color(0xFF252630))

            when (currentDestination) {
                AppDestination.HOME -> HomeScreen(
                    link = link,
                    feedbackMessage = feedbackMessage,
                    feedbackTone = feedbackTone,
                    isAnalyzing = isAnalyzing,
                    onLinkChange = {
                        link = it
                        feedbackMessage = ""
                    },
                    onPasteClick = {
                        val pasted = clipboardManager.getText()?.text?.trim().orEmpty()
                        if (pasted.isBlank()) {
                            feedbackTone = FeedbackTone.ERROR
                            feedbackMessage = "A área de transferência está vazia."
                        } else {
                            link = pasted
                            feedbackTone = FeedbackTone.INFO
                            feedbackMessage = "Link colado da área de transferência."
                        }
                    },
                    onAnalyzeClick = {
                        if (isAnalyzing) return@HomeScreen
                        val trimmed = link.trim()
                        if (trimmed.isBlank()) {
                            feedbackTone = FeedbackTone.ERROR
                            feedbackMessage = "Cole um link antes de analisar."
                            return@HomeScreen
                        }
                        if (!isValidHttpUrl(trimmed)) {
                            feedbackTone = FeedbackTone.ERROR
                            feedbackMessage = "Link inválido. Use uma URL completa começando com http:// ou https://."
                            return@HomeScreen
                        }
                        val detected = detectPlatform(trimmed)
                        if (detected == PlatformType.UNKNOWN) {
                            feedbackTone = FeedbackTone.ERROR
                            feedbackMessage = "Plataforma não reconhecida. Suportamos apenas Instagram, TikTok e Pinterest."
                            return@HomeScreen
                        }

                        isAnalyzing = true
                        feedbackTone = FeedbackTone.INFO
                        feedbackMessage = "Identificando ${detected.displayName} e validando link..."

                        coroutineScope.launch {
                            delay(850L)
                            if (saveHistory) {
                                historyItems.removeAll { it.url == trimmed }
                                historyItems.add(
                                    0,
                                    AnalyzedLinkItem(
                                        url = trimmed,
                                        platform = detected
                                    )
                                )
                            }
                            isAnalyzing = false
                            feedbackTone = FeedbackTone.SUCCESS
                            feedbackMessage = "${detected.displayName} identificado. Pré-análise concluída (download real em etapa futura)."
                        }
                    },
                    modifier = Modifier.weight(1f)
                )

                AppDestination.DOWNLOADS -> DownloadsScreen(
                    items = downloadedItems,
                    onGoHome = { currentDestination = AppDestination.HOME },
                    modifier = Modifier.weight(1f)
                )

                AppDestination.HISTORY -> HistoryScreen(
                    items = historyItems,
                    onUseLink = { selectedUrl ->
                        link = selectedUrl
                        feedbackMessage = ""
                        currentDestination = AppDestination.HOME
                    },
                    onClearHistory = { historyItems.clear() },
                    modifier = Modifier.weight(1f)
                )

                AppDestination.SETTINGS -> SettingsScreen(
                    autoDetectClipboard = autoDetectClipboard,
                    onAutoDetectClipboardChange = { autoDetectClipboard = it },
                    wifiOnly = wifiOnly,
                    onWifiOnlyChange = { wifiOnly = it },
                    saveHistory = saveHistory,
                    onSaveHistoryChange = { saveHistory = it },
                    preferredQuality = preferredQuality,
                    onPreferredQualityChange = { preferredQuality = it },
                    modifier = Modifier.weight(1f)
                )
            }

            BottomNavigationBar(
                selectedDestination = currentDestination,
                onSelect = { currentDestination = it }
            )
        }
    }
}

@Composable
private fun AppTopHeader() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 22.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .size(43.dp)
                .background(Purple, RoundedCornerShape(14.dp)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text("↓", color = White, fontSize = 29.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(12.dp))
        Text("downloder", color = White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        Text(
            "PRO",
            color = Purple,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .background(Color(0xFF292037), RoundedCornerShape(8.dp))
                .padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun HomeScreen(
    link: String,
    feedbackMessage: String,
    feedbackTone: FeedbackTone,
    isAnalyzing: Boolean,
    onLinkChange: (String) -> Unit,
    onPasteClick: () -> Unit,
    onAnalyzeClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val trimmed = link.trim()
    val hasText = trimmed.isNotEmpty()
    val isValidUrl = hasText && isValidHttpUrl(trimmed)
    val detectedPlatform = if (hasText) detectPlatform(trimmed) else null

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp)
    ) {
        Spacer(Modifier.height(35.dp))
        Text(
            "SEU CONTEÚDO, LIVRE.",
            color = Purple,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp
        )
        Spacer(Modifier.height(15.dp))
        Text(
            text = "Baixe seus vídeos\nfavoritos.",
            color = White,
            fontSize = 35.sp,
            lineHeight = 43.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Spacer(Modifier.height(12.dp))
        Text(
            "Cole um link e tenha seu conteúdo disponível para assistir offline.",
            color = Muted,
            fontSize = 14.sp,
            lineHeight = 22.sp
        )
        Spacer(Modifier.height(30.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceDark, RoundedCornerShape(20.dp))
                .border(1.dp, BorderDark, RoundedCornerShape(20.dp))
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "LINK DO VÍDEO",
                    color = Muted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp
                )
                Spacer(Modifier.weight(1f))
                if (detectedPlatform != null) {
                    val badgeColor = when {
                        !isValidUrl -> ErrorColor
                        detectedPlatform == PlatformType.UNKNOWN -> ErrorColor
                        else -> AccentText
                    }
                    val badgeBg = when {
                        !isValidUrl || detectedPlatform == PlatformType.UNKNOWN -> ErrorBg
                        else -> AccentCardBg
                    }
                    val badgeText = when {
                        !isValidUrl -> "!  URL inválida"
                        else -> "${detectedPlatform.icon}  ${detectedPlatform.displayName}"
                    }
                    Text(
                        text = badgeText,
                        color = badgeColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .background(badgeBg, RoundedCornerShape(8.dp))
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = link,
                onValueChange = onLinkChange,
                enabled = !isAnalyzing,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Cole seu link aqui...", color = Muted) },
                trailingIcon = {
                    TextButton(
                        onClick = onPasteClick,
                        enabled = !isAnalyzing,
                        modifier = Modifier.padding(end = 4.dp)
                    ) {
                        Text(
                            "Colar",
                            color = Purple,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = White,
                    unfocusedTextColor = White,
                    disabledTextColor = Muted,
                    focusedBorderColor = Purple,
                    unfocusedBorderColor = Color(0xFF363743),
                    cursorColor = Purple,
                    focusedContainerColor = Background,
                    unfocusedContainerColor = Background,
                    disabledContainerColor = Background
                )
            )
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = onAnalyzeClick,
                enabled = !isAnalyzing,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(13.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Purple,
                    disabledContainerColor = Color(0xFF4A3775)
                )
            ) {
                if (isAnalyzing) {
                    CircularProgressIndicator(
                        color = White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Analisando...",
                        color = White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    Text(
                        "Analisar vídeo   →",
                        color = White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            if (feedbackMessage.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                val textColor = when (feedbackTone) {
                    FeedbackTone.ERROR -> ErrorColor
                    FeedbackTone.SUCCESS -> AccentText
                    FeedbackTone.INFO -> Purple
                }
                Text(feedbackMessage, color = textColor, fontSize = 12.sp, lineHeight = 17.sp)
            }
        }

        Spacer(Modifier.height(35.dp))
        SectionLabel("PLATAFORMAS")
        Spacer(Modifier.height(15.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            PlatformCard(
                icon = PlatformType.INSTAGRAM.icon,
                name = PlatformType.INSTAGRAM.displayName,
                highlighted = detectedPlatform == PlatformType.INSTAGRAM && isValidUrl,
                modifier = Modifier.weight(1f)
            )
            PlatformCard(
                icon = PlatformType.TIKTOK.icon,
                name = PlatformType.TIKTOK.displayName,
                highlighted = detectedPlatform == PlatformType.TIKTOK && isValidUrl,
                modifier = Modifier.weight(1f)
            )
            PlatformCard(
                icon = PlatformType.PINTEREST.icon,
                name = PlatformType.PINTEREST.displayName,
                highlighted = detectedPlatform == PlatformType.PINTEREST && isValidUrl,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(25.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(AccentCardBg, RoundedCornerShape(16.dp))
                .padding(18.dp)
        ) {
            Text(
                "✦  Simples. Rápido. Elegante.",
                color = AccentText,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
            Spacer(Modifier.height(7.dp))
            Text(
                "Sua biblioteca de conteúdos em um só lugar.",
                color = Muted,
                fontSize = 12.sp
            )
        }
        Spacer(Modifier.height(25.dp))
    }
}

@Composable
private fun DownloadsScreen(
    items: List<DownloadedVideoItem>,
    onGoHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp)
    ) {
        Spacer(Modifier.height(28.dp))
        SectionLabel("BIBLIOTECA OFFLINE")
        Spacer(Modifier.height(10.dp))
        Text(
            "Downloads",
            color = White,
            fontSize = 30.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Seus vídeos salvos aparecerão aqui assim que o download real for ativado.",
            color = Muted,
            fontSize = 14.sp,
            lineHeight = 20.sp
        )
        Spacer(Modifier.height(24.dp))

        if (items.isEmpty()) {
            EmptyStateCard(
                icon = "↓",
                title = "Nenhum download ainda",
                description = "Cole um link na tela inicial para preparar sua fila. Nenhum arquivo falso é exibido aqui.",
                actionLabel = "Ir para Home",
                onActionClick = onGoHome
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items.forEach { video ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SurfaceDark, RoundedCornerShape(16.dp))
                            .border(1.dp, BorderDark, RoundedCornerShape(16.dp))
                            .padding(16.dp)
                    ) {
                        Text(
                            video.title,
                            color = White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            video.url,
                            color = Muted,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun HistoryScreen(
    items: List<AnalyzedLinkItem>,
    onUseLink: (String) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp)
    ) {
        Spacer(Modifier.height(28.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                SectionLabel("ATIVIDADE RECENTE")
                Spacer(Modifier.height(10.dp))
                Text(
                    "Histórico",
                    color = White,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            if (items.isNotEmpty()) {
                Text(
                    "Limpar",
                    color = Purple,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .background(AccentCardBg, RoundedCornerShape(10.dp))
                        .clickable { onClearHistory() }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Links enviados para análise nesta sessão.",
            color = Muted,
            fontSize = 14.sp
        )
        Spacer(Modifier.height(24.dp))

        if (items.isEmpty()) {
            EmptyStateCard(
                icon = "◷",
                title = "Histórico vazio",
                description = "Quando você analisar um link na tela Home, ele ficará salvo aqui para reutilização rápida.",
                actionLabel = "Analisar um link",
                onActionClick = { onUseLink("") }
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items.forEach { entry ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SurfaceDark, RoundedCornerShape(16.dp))
                            .border(1.dp, BorderDark, RoundedCornerShape(16.dp))
                            .clickable { onUseLink(entry.url) }
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${entry.platform.icon}  ${entry.platform.displayName.uppercase()}",
                                color = Purple,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp,
                                modifier = Modifier
                                    .background(AccentCardBg, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                "Usar link →",
                                color = AccentText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            entry.url,
                            color = White,
                            fontSize = 13.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SettingsScreen(
    autoDetectClipboard: Boolean,
    onAutoDetectClipboardChange: (Boolean) -> Unit,
    wifiOnly: Boolean,
    onWifiOnlyChange: (Boolean) -> Unit,
    saveHistory: Boolean,
    onSaveHistoryChange: (Boolean) -> Unit,
    preferredQuality: String,
    onPreferredQualityChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val qualityOptions = listOf("720p", "1080p", "Original")

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp)
    ) {
        Spacer(Modifier.height(28.dp))
        SectionLabel("PREFERÊNCIAS")
        Spacer(Modifier.height(10.dp))
        Text(
            "Ajustes",
            color = White,
            fontSize = 30.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Configure o comportamento base do aplicativo antes da etapa de download.",
            color = Muted,
            fontSize = 14.sp,
            lineHeight = 20.sp
        )
        Spacer(Modifier.height(24.dp))

        SettingsSwitchCard(
            title = "Detectar links copiados",
            subtitle = "Sugerir automaticamente links válidos ao abrir a tela inicial.",
            checked = autoDetectClipboard,
            onCheckedChange = onAutoDetectClipboardChange
        )
        Spacer(Modifier.height(12.dp))
        SettingsSwitchCard(
            title = "Apenas no Wi-Fi",
            subtitle = "Evitar uso de dados móveis em futuras etapas de download.",
            checked = wifiOnly,
            onCheckedChange = onWifiOnlyChange
        )
        Spacer(Modifier.height(12.dp))
        SettingsSwitchCard(
            title = "Salvar histórico de links",
            subtitle = "Registrar os links analisados na aba Histórico.",
            checked = saveHistory,
            onCheckedChange = onSaveHistoryChange
        )
        Spacer(Modifier.height(20.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceDark, RoundedCornerShape(18.dp))
                .border(1.dp, BorderDark, RoundedCornerShape(18.dp))
                .padding(18.dp)
        ) {
            SectionLabel("QUALIDADE PREFERIDA")
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                qualityOptions.forEach { option ->
                    val selected = preferredQuality == option
                    Text(
                        text = option,
                        color = if (selected) White else Muted,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .weight(1f)
                            .background(
                                if (selected) Purple else Background,
                                RoundedCornerShape(10.dp)
                            )
                            .border(
                                1.dp,
                                if (selected) Purple else BorderDark,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { onPreferredQualityChange(option) }
                            .padding(vertical = 12.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SettingsSwitchCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SurfaceDark, RoundedCornerShape(16.dp))
            .border(1.dp, BorderDark, RoundedCornerShape(16.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(subtitle, color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = White,
                checkedTrackColor = Purple,
                uncheckedThumbColor = Muted,
                uncheckedTrackColor = Background,
                uncheckedBorderColor = BorderDark
            )
        )
    }
}

@Composable
private fun EmptyStateCard(
    icon: String,
    title: String,
    description: String,
    actionLabel: String,
    onActionClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SurfaceDark, RoundedCornerShape(20.dp))
            .border(1.dp, BorderDark, RoundedCornerShape(20.dp))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .size(54.dp)
                .background(AccentCardBg, RoundedCornerShape(16.dp)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(icon, color = Purple, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(16.dp))
        Text(title, color = White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            description,
            color = Muted,
            fontSize = 13.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onActionClick,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Purple)
        ) {
            Text(actionLabel, color = White, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        color = Muted,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.5.sp
    )
}

@Composable
private fun BottomNavigationBar(
    selectedDestination: AppDestination,
    onSelect: (AppDestination) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(NavBg)
            .border(1.dp, NavBorder)
            .navigationBarsPadding()
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceAround
    ) {
        AppDestination.entries.forEach { destination ->
            NavItem(
                icon = destination.icon,
                label = destination.label,
                selected = selectedDestination.label,
                onClick = { onSelect(destination) }
            )
        }
    }
}

@Composable
private fun PlatformCard(
    icon: String,
    name: String,
    highlighted: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(if (highlighted) AccentCardBg else SurfaceDark, RoundedCornerShape(15.dp))
            .border(
                1.dp,
                if (highlighted) Purple else BorderDark,
                RoundedCornerShape(15.dp)
            )
            .padding(vertical = 17.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            icon,
            color = if (highlighted) AccentText else Purple,
            fontSize = 27.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        Text(name, color = White, fontSize = 10.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun NavItem(icon: String, label: String, selected: String, onClick: (String) -> Unit) {
    val isSelected = selected == label
    Column(
        modifier = Modifier
            .clickable { onClick(label) }
            .padding(horizontal = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(icon, color = if (isSelected) Purple else Muted, fontSize = 23.sp)
        Text(label, color = if (isSelected) Purple else Muted, fontSize = 10.sp)
    }
}

private fun isValidHttpUrl(value: String): Boolean {
    val lower = value.lowercase()
    if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false
    return Patterns.WEB_URL.matcher(value).matches()
}

private fun detectPlatform(url: String): PlatformType {
    val normalized = url.lowercase()
    return when {
        "instagram.com" in normalized -> PlatformType.INSTAGRAM
        "tiktok.com" in normalized || "vm.tiktok.com" in normalized -> PlatformType.TIKTOK
        "pinterest.com" in normalized || "pin.it" in normalized -> PlatformType.PINTEREST
        else -> PlatformType.UNKNOWN
    }
}
