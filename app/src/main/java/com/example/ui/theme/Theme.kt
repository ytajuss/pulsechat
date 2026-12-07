package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class ChatPalette(
    val topBarBackground: Color,
    val topBarContent: Color,
    val topBarSubtleContent: Color,
    val canvasBackground: Color,
    val canvasPattern: Color,
    val outgoingBubble: Color,
    val incomingBubble: Color,
    val onBubbleText: Color,
    val timestampText: Color,
    val composerBackground: Color,
    val inputPillBackground: Color,
    val noticeBackground: Color,
    val noticeText: Color,
    val ownerChipBackground: Color,
    val ownerChipBorder: Color,
    val readTick: Color,
    val onlineDot: Color,
    val accentSend: Color,
    val alexAccent: Color,
    val mayaAccent: Color,
    val leoAccent: Color,
    val novaAiAccent: Color
)

private val LightChatPalette = ChatPalette(
    topBarBackground = EmeraldPrimary,
    topBarContent = TopBarTextWhite,
    topBarSubtleContent = TopBarSubtleWhite,
    canvasBackground = ChatCanvasLight,
    canvasPattern = ChatPatternLight,
    outgoingBubble = OutgoingBubbleLight,
    incomingBubble = IncomingBubbleLight,
    onBubbleText = OnChatBubbleLight,
    timestampText = SecondaryTextLight,
    composerBackground = ComposerBgLight,
    inputPillBackground = IncomingBubbleLight,
    noticeBackground = NoticeBgLight,
    noticeText = NoticeTextLight,
    ownerChipBackground = OwnerChipBg,
    ownerChipBorder = OwnerChipBorder,
    readTick = ReadTickBlue,
    onlineDot = OnlineDotGreen,
    accentSend = EmeraldPrimary,
    alexAccent = SenderAlex,
    mayaAccent = SenderMaya,
    leoAccent = SenderLeo,
    novaAiAccent = SenderNovaAi
)

private val DarkChatPalette = ChatPalette(
    topBarBackground = EmeraldHeaderDark,
    topBarContent = TopBarTextWhite,
    topBarSubtleContent = SecondaryTextDark,
    canvasBackground = ChatCanvasDark,
    canvasPattern = ChatPatternDark,
    outgoingBubble = OutgoingBubbleDark,
    incomingBubble = IncomingBubbleDark,
    onBubbleText = OnChatBubbleDark,
    timestampText = SecondaryTextDark,
    composerBackground = ChatCanvasDark,
    inputPillBackground = IncomingBubbleDark,
    noticeBackground = NoticeBgDark,
    noticeText = NoticeTextDark,
    ownerChipBackground = OwnerChipBg,
    ownerChipBorder = OwnerChipBorder,
    readTick = ReadTickBlue,
    onlineDot = OnlineDotGreen,
    accentSend = EmeraldMint,
    alexAccent = SenderAlex,
    mayaAccent = SenderMaya,
    leoAccent = SenderLeo,
    novaAiAccent = EmeraldMint
)

val LocalChatPalette = staticCompositionLocalOf { LightChatPalette }

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldMint,
    onPrimary = ChatCanvasDark,
    secondary = MessengerBlue,
    background = ChatCanvasDark,
    surface = IncomingBubbleDark,
    surfaceVariant = EmeraldHeaderDark,
    onBackground = OnChatBubbleDark,
    onSurface = OnChatBubbleDark
)

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = TopBarTextWhite,
    secondary = MessengerBlue,
    background = ChatCanvasLight,
    surface = IncomingBubbleLight,
    surfaceVariant = ComposerBgLight,
    onBackground = OnChatBubbleLight,
    onSurface = OnChatBubbleLight
)

@Composable
fun PulseChatTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val chatPalette = if (darkTheme) DarkChatPalette else LightChatPalette

    CompositionLocalProvider(LocalChatPalette provides chatPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PulseChatTypography,
            content = content
        )
    }
}
