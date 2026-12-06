package com.example.fishtank.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fishtank.ui.components.LiquidGlassActionButton
import com.example.fishtank.ui.components.LiquidGlassSurface
import com.example.fishtank.ui.components.PageHeader
import com.example.fishtank.ui.components.UnifiedCardShape
import com.example.fishtank.ui.components.UnifiedPageHorizontalPadding
import com.example.fishtank.ui.theme.LocalFishTankDarkTheme
import com.kyant.backdrop.Backdrop

@Composable
fun NoteScreen(
    backdrop: Backdrop,
    savedNote: String,
    onSendNote: (String) -> Unit,
    onClearNote: () -> Unit
) {
    val isDark = LocalFishTankDarkTheme.current
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current

    val isImeOpen = WindowInsets.ime.getBottom(density) > 0
    val bottomSpacing by animateDpAsState(
        targetValue = if (isImeOpen) 16.dp else 112.dp,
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding()
            .padding(horizontal = UnifiedPageHorizontalPadding)
            .padding(top = 24.dp, bottom = bottomSpacing)
    ) {
        PageHeader(
            title = "胶囊便签",
            subtitle = "设置显示在通知栏与胶囊中的内容"
        )

        Spacer(modifier = Modifier.height(if (isImeOpen) 14.dp else 22.dp))

        LiquidGlassSurface(
            backdrop = backdrop,
            shape = UnifiedCardShape,
            blurRadius = 0.dp,
            refractionHeight = 14.dp,
            refractionAmount = 24.dp,
            chromaticAberration = false,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            TextField(
                value = textInput,
                onValueChange = { textInput = it },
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

        Spacer(modifier = Modifier.height(if (isImeOpen) 14.dp else 22.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            LiquidGlassActionButton(
                backdrop = backdrop,
                text = "发送通知",
                icon = rememberVectorPainter(Icons.Default.Check),
                isPrimary = true,
                onClick = {
                    focusManager.clearFocus()
                    onSendNote(textInput)
                },
                modifier = Modifier.weight(1f)
            )

            LiquidGlassActionButton(
                backdrop = backdrop,
                text = "清除内容",
                icon = rememberVectorPainter(Icons.Default.Close),
                isPrimary = false,
                contentColor = MaterialTheme.colorScheme.error,
                onClick = {
                    focusManager.clearFocus()
                    textInput = ""
                    onClearNote()
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}
