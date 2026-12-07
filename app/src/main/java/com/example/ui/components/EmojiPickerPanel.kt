package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalChatPalette

private data class EmojiCategory(
    val title: String,
    val icon: String,
    val emojis: List<String>
)

private val EMOJI_CATEGORIES = listOf(
    EmojiCategory(
        title = "Smileys",
        icon = "😄",
        emojis = listOf(
            "😀", "😃", "😄", "😁", "😆", "😅", "😂", "🤣",
            "😊", "😇", "🙂", "😉", "😍", "🥰", "😘", "😋",
            "😎", "🤩", "🥳", "🤔", "😴", "😭", "😮", "🤯"
        )
    ),
    EmojiCategory(
        title = "Gestures",
        icon = "👍",
        emojis = listOf(
            "👋", "🤚", "👌", "✌️", "🤞", "🤟", "🤘", "🤙",
            "👍", "👎", "👏", "🙌", "🫶", "🤝", "🙏", "💪",
            "👀", "🧠", "🫂", "💃", "🕺", "🚶", "🏃", "✍️"
        )
    ),
    EmojiCategory(
        title = "Hearts",
        icon = "❤️",
        emojis = listOf(
            "❤️", "🧡", "💛", "💚", "🩵", "💙", "💜", "🖤",
            "🤍", "💖", "💗", "💓", "💞", "💕", "❣️", "💔",
            "✨", "🌟", "💫", "⚡", "🔥", "🌈", "🌸", "🦋"
        )
    ),
    EmojiCategory(
        title = "Fun",
        icon = "🎉",
        emojis = listOf(
            "🎉", "🎊", "🎈", "🎁", "🏆", "🥇", "🎮", "🎧",
            "🎵", "🎸", "🚀", "🛸", "☕", "🍕", "🍔", "🍟",
            "🍩", "🍦", "🍓", "🍉", "⚽", "🏀", "📸", "💻"
        )
    )
)

@Composable
fun EmojiPickerPanel(
    visible: Boolean,
    onEmojiSelected: (String) -> Unit,
    onBackspace: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalChatPalette.current
    var selectedTab by remember { mutableIntStateOf(0) }

    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(),
        exit = shrinkVertically(),
        modifier = modifier
    ) {
        Surface(
            color = palette.composerBackground,
            tonalElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("emoji_picker_panel")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Category bar + Backspace
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        EMOJI_CATEGORIES.forEachIndexed { index, category ->
                            val isSelected = selectedTab == index
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (isSelected) palette.accentSend.copy(alpha = 0.16f)
                                        else palette.inputPillBackground
                                    )
                                    .clickable { selectedTab = index }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(text = category.icon, fontSize = 15.sp)
                                Text(
                                    text = category.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) palette.accentSend else palette.onBubbleText
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onBackspace,
                        modifier = Modifier.testTag("emoji_backspace_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Backspace,
                            contentDescription = "Backspace",
                            tint = palette.timestampText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Emoji Grid
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 48.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                ) {
                    items(EMOJI_CATEGORIES[selectedTab].emojis) { emoji ->
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onEmojiSelected(emoji) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = emoji, fontSize = 24.sp)
                        }
                    }
                }
            }
        }
    }
}
