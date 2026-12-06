package com.example.fishtank.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fishtank.data.NoteHistoryCodec
import com.example.fishtank.data.NoteHistoryEntry
import com.example.fishtank.ui.components.AdaptiveLayoutSpec
import com.example.fishtank.ui.components.LiquidGlassActionButton
import com.example.fishtank.ui.components.LiquidGlassCard
import com.example.fishtank.ui.components.PageHeader
import com.example.fishtank.ui.components.UnifiedCardShape
import com.example.fishtank.ui.theme.LocalFishTankDarkTheme
import com.kyant.backdrop.Backdrop

@Composable
fun NoteScreen(
    backdrop: Backdrop,
    layoutSpec: AdaptiveLayoutSpec,
    savedNote: String,
    noteHistory: List<NoteHistoryEntry>,
    onSendNote: (String) -> Unit,
    onClearNote: () -> Unit,
    onDeleteHistoryEntry: (NoteHistoryEntry) -> Unit,
    onClearHistory: () -> Unit
) {
    val isDark = LocalFishTankDarkTheme.current
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current

    val imeInsets = WindowInsets.ime
    val isImeOpen by remember(imeInsets, density) {
        derivedStateOf { imeInsets.getBottom(density) > 0 }
    }
    val restingBottom = layoutSpec.contentBottomPadding
    val bottomSpacing by animateDpAsState(
        targetValue = if (isImeOpen) 14.dp else restingBottom,
        label = "NoteBottomSpacing"
    )

    var textInput by rememberSaveable { mutableStateOf(savedNote) }
    var lastSavedNote by rememberSaveable { mutableStateOf(savedNote) }

    LaunchedEffect(savedNote) {
        if (savedNote != lastSavedNote) {
            textInput = savedNote
            lastSavedNote = savedNote
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .then(
                if (layoutSpec.useSideRail) {
                    Modifier.displayCutoutPadding().navigationBarsPadding()
                } else {
                    Modifier
                }
            )
            .imePadding()
            .padding(
                start = layoutSpec.contentStartPadding,
                end = layoutSpec.contentEndPadding,
                top = layoutSpec.contentTopPadding,
                bottom = bottomSpacing
            ),
        contentAlignment = Alignment.TopCenter
    ) {
        if (layoutSpec.useTwoPaneLayout) {
            Column(
                modifier = Modifier
                    .widthIn(max = 1080.dp)
                    .fillMaxSize()
            ) {
                PageHeader(
                    title = "胶囊便签",
                    subtitle = "设置显示在通知栏、胶囊与桌面小组件中的内容"
                )

                Spacer(modifier = Modifier.height(if (layoutSpec.isCompactHeight) 12.dp else 20.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    // Left column: Note editor + action buttons
                    Column(
                        modifier = Modifier
                            .weight(0.54f)
                            .fillMaxHeight()
                    ) {
                        NoteEditorCard(
                            textInput = textInput,
                            isDark = isDark,
                            onValueChange = { textInput = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        NoteActionRow(
                            backdrop = backdrop,
                            onSend = {
                                focusManager.clearFocus()
                                onSendNote(textInput)
                            },
                            onClear = {
                                focusManager.clearFocus()
                                textInput = ""
                                onClearNote()
                            }
                        )
                    }

                    // Right column: Persistent iPad-style Note History panel
                    NoteHistoryCard(
                        savedNote = savedNote,
                        noteHistory = noteHistory,
                        onSelectEntry = { textInput = it.text },
                        onDeleteHistoryEntry = onDeleteHistoryEntry,
                        onClearHistory = onClearHistory,
                        modifier = Modifier
                            .weight(0.46f)
                            .fillMaxHeight()
                    )
                }
            }
        } else {
            val showHistoryPanel = !isImeOpen && noteHistory.isNotEmpty()
            Column(
                modifier = Modifier
                    .widthIn(max = 620.dp)
                    .fillMaxSize()
            ) {
                PageHeader(
                    title = "胶囊便签",
                    subtitle = "设置显示在通知栏、胶囊与桌面小组件中的内容"
                )

                Spacer(modifier = Modifier.height(if (isImeOpen) 14.dp else 20.dp))

                NoteEditorCard(
                    textInput = textInput,
                    isDark = isDark,
                    onValueChange = { textInput = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(if (showHistoryPanel) 0.44f else 1f)
                )

                Spacer(modifier = Modifier.height(if (isImeOpen) 14.dp else 16.dp))

                NoteActionRow(
                    backdrop = backdrop,
                    onSend = {
                        focusManager.clearFocus()
                        onSendNote(textInput)
                    },
                    onClear = {
                        focusManager.clearFocus()
                        textInput = ""
                        onClearNote()
                    }
                )

                if (showHistoryPanel) {
                    Spacer(modifier = Modifier.height(16.dp))

                    NoteHistoryCard(
                        savedNote = savedNote,
                        noteHistory = noteHistory,
                        onSelectEntry = { textInput = it.text },
                        onDeleteHistoryEntry = onDeleteHistoryEntry,
                        onClearHistory = onClearHistory,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.56f)
                    )
                }
            }
        }
    }
}

@Composable
private fun NoteEditorCard(
    textInput: String,
    isDark: Boolean,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LiquidGlassCard(
        shape = UnifiedCardShape,
        modifier = modifier
    ) {
        TextField(
            value = textInput,
            onValueChange = onValueChange,
            placeholder = {
                Text(
                    "在此输入提醒事项...",
                    color = if (isDark) Color.LightGray.copy(alpha = 0.55f) else Color.Gray.copy(alpha = 0.6f)
                )
            },
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Transparent)
                .padding(4.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                unfocusedTextColor = MaterialTheme.colorScheme.onSurface
            ),
            textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 18.sp)
        )
    }
}

@Composable
private fun NoteActionRow(
    backdrop: Backdrop,
    onSend: () -> Unit,
    onClear: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        LiquidGlassActionButton(
            backdrop = backdrop,
            text = "发送通知",
            icon = rememberVectorPainter(Icons.Default.Check),
            isPrimary = true,
            onClick = onSend,
            modifier = Modifier.weight(1f)
        )

        LiquidGlassActionButton(
            backdrop = backdrop,
            text = "清除内容",
            icon = rememberVectorPainter(Icons.Default.Close),
            isPrimary = false,
            contentColor = MaterialTheme.colorScheme.error,
            onClick = onClear,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun NoteHistoryCard(
    savedNote: String,
    noteHistory: List<NoteHistoryEntry>,
    onSelectEntry: (NoteHistoryEntry) -> Unit,
    onDeleteHistoryEntry: (NoteHistoryEntry) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    LiquidGlassCard(
        shape = UnifiedCardShape,
        modifier = modifier
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "便签历史 (${noteHistory.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                    modifier = Modifier.weight(1f)
                )
                if (noteHistory.isNotEmpty()) {
                    Text(
                        text = "清空历史",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onClearHistory)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
            )

            if (noteHistory.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "发送后的便签会自动保存在这里，点击任意记录即可一键回填。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.48f)
                    )
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(
                        items = noteHistory,
                        key = { _, item -> "${item.timestampMillis}_${item.text}" }
                    ) { index, entry ->
                        val isActive = savedNote.isNotEmpty() && entry.text == savedNote
                        NoteHistoryRow(
                            entry = entry,
                            isActive = isActive,
                            onSelect = { onSelectEntry(entry) },
                            onDelete = { onDeleteHistoryEntry(entry) }
                        )
                        if (index < noteHistory.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteHistoryRow(
    entry: NoteHistoryEntry,
    isActive: Boolean,
    onSelect: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isActive) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "置顶",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = entry.text.replace('\n', ' '),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = NoteHistoryCodec.formatTimestamp(entry.timestampMillis),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.48f)
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable(onClick = onDelete),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "删除历史记录",
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
