package com.islandos.app.bridge

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islandos.app.intelligence.SmartActionExtractor
import com.islandos.app.ui.theme.DynamicIslandTheme
import com.islandos.app.ui.theme.IslandTokens

/**
 * Translucent floating OLED pill launched on idle-cutout long-press for instant
 * text/voice capture straight into MindSpace without leaving the current app.
 */
class QuickBrainDropActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val initialFolder = intent?.getStringExtra(EXTRA_FOLDER)
            ?.takeIf { it in MindSpaceBridge.FOLDERS }
            ?: "Ideas & Voice"

        setContent {
            DynamicIslandTheme {
                var text by remember { mutableStateOf("") }
                var selectedFolder by remember { mutableStateOf(initialFolder) }

                val voiceLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult()
                ) { result ->
                    if (result.resultCode == Activity.RESULT_OK) {
                        val spoken = result.data
                            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                            ?.firstOrNull()
                            ?.trim()
                            .orEmpty()
                        if (spoken.isNotBlank()) {
                            text = if (text.isBlank()) spoken else "$text $spoken"
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Transparent)
                        .imePadding()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { finish() },
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Column(
                        modifier = Modifier
                            .padding(top = 48.dp, start = 16.dp, end = 16.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(28.dp))
                            .background(IslandTokens.OledBlack.copy(alpha = 0.96f))
                            .border(1.dp, IslandTokens.Lagoon.copy(alpha = 0.35f), RoundedCornerShape(28.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {}
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = IslandTokens.Lagoon,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Quick Brain Drop",
                                    color = IslandTokens.InkPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(IslandTokens.Fill)
                                    .clickable { finish() },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close",
                                    tint = IslandTokens.InkSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }

                        OutlinedTextField(
                            value = text,
                            onValueChange = { text = it },
                            placeholder = {
                                Text(
                                    "Drop an idea, link, prompt or note…",
                                    color = IslandTokens.InkTertiary,
                                    fontSize = 14.sp,
                                )
                            },
                            singleLine = false,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = IslandTokens.Lagoon,
                                unfocusedBorderColor = IslandTokens.FrostedBorder,
                                focusedTextColor = IslandTokens.InkPrimary,
                                unfocusedTextColor = IslandTokens.InkPrimary,
                                cursorColor = IslandTokens.Lagoon,
                            ),
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            MindSpaceBridge.FOLDERS.forEach { folder ->
                                val selected = folder == selectedFolder
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(
                                            if (selected) IslandTokens.Lagoon.copy(alpha = 0.22f)
                                            else IslandTokens.SurfaceElevated
                                        )
                                        .border(
                                            1.dp,
                                            if (selected) IslandTokens.Lagoon.copy(alpha = 0.7f)
                                            else IslandTokens.FrostedBorder,
                                            CircleShape,
                                        )
                                        .clickable { selectedFolder = folder }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        text = folder,
                                        color = if (selected) IslandTokens.Lagoon else IslandTokens.InkSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier
                                    .height(40.dp)
                                    .clip(CircleShape)
                                    .background(IslandTokens.Fill)
                                    .clickable {
                                        val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your MindSpace note")
                                        }
                                        runCatching { voiceLauncher.launch(speechIntent) }
                                            .onFailure {
                                                Toast.makeText(
                                                    this@QuickBrainDropActivity,
                                                    "Voice input not available",
                                                    Toast.LENGTH_SHORT,
                                                ).show()
                                            }
                                    }
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = "Voice input",
                                    tint = IslandTokens.Red,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Voice",
                                    color = IslandTokens.InkPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .height(40.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (text.isNotBlank()) IslandTokens.Lagoon
                                        else IslandTokens.SurfaceElevated
                                    )
                                    .clickable(enabled = text.isNotBlank()) {
                                        val note = text.trim()
                                        val url = SmartActionExtractor.extractFirstUrl(note)
                                        MindSpaceBridge.saveItem(
                                            context = applicationContext,
                                            title = note.lines().first().take(48),
                                            content = note,
                                            url = url,
                                            targetFolder = selectedFolder,
                                        )
                                        finish()
                                    }
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Save to MindSpace",
                                    tint = if (text.isNotBlank()) Color.Black else IslandTokens.InkTertiary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text(
                                    text = "Save",
                                    color = if (text.isNotBlank()) Color.Black else IslandTokens.InkTertiary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_FOLDER = "extra_folder"
    }
}
