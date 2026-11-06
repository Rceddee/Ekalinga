package com.capstone.ekalinga.ui.components

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ChatBubble(
    message: String,
    role: String, // "user" or "model"
    timestamp: Long = System.currentTimeMillis(),
    messageId: String = "",
    userInitials: String = "EK",
    isSpeaking: Boolean = false,
    onSpeakClick: () -> Unit = {},
    onEmergencyClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isUser = role == "user"
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val timeFormatted = remember(timestamp) {
        val sdf = SimpleDateFormat("h:mm a", Locale.getDefault())
        sdf.format(Date(timestamp))
    }

    val isEmergency = !isUser && (
            message.contains("🚨") ||
                    message.contains("URGENT MEDICAL ATTENTION") ||
                    message.contains("SOS button") ||
                    message.contains("emergency services")
            )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        // AI Avatar on left for assistant messages
        if (!isUser) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFE7F1EB))
                    .border(1.dp, Color(0xFFB2DFDB), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = "E-KALINGA Chatbot",
                    tint = Color(0xFF176653),
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
        }

        // Message Content Box
        Column(
            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
            modifier = Modifier.widthIn(max = 320.dp)
        ) {
            if (isUser) {
                // User Chat Bubble
                Surface(
                    shape = RoundedCornerShape(20.dp, 4.dp, 20.dp, 20.dp),
                    color = Color.Transparent,
                    modifier = Modifier.shadow(2.dp, RoundedCornerShape(20.dp, 4.dp, 20.dp, 20.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF00695C), Color(0xFF004D40))
                                )
                            )
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Column {
                            Text(
                                text = message,
                                color = Color.White,
                                fontSize = 15.sp,
                                lineHeight = 21.sp,
                                fontWeight = FontWeight.Normal
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = timeFormatted,
                                color = Color(0xFFB2DFDB),
                                fontSize = 10.5.sp,
                                modifier = Modifier.align(Alignment.End)
                            )
                        }
                    }
                }
            } else {
                // AI Assistant Bubble (Card style with clinical accents)
                Surface(
                    shape = RoundedCornerShape(4.dp, 20.dp, 20.dp, 20.dp),
                    color = Color.White,
                    border = androidx.compose.foundation.BorderStroke(
                        width = if (isEmergency) 1.5.dp else 1.dp,
                        color = if (isEmergency) Color(0xFFFCA5A5) else Color(0xFFE1E7E2)
                    ),
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp)
                    ) {
                        // AI Header Row
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "E-KALINGA Chatbot",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF176653)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (isEmergency) Color(0xFFFEE2E2) else Color(0xFFE7F1EB))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = if (isEmergency) "URGENT TRIAGE" else "Clinical Advisor",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isEmergency) Color(0xFFB91C1C) else Color(0xFF004D40)
                                    )
                                }
                            }

                            Text(
                                text = timeFormatted,
                                color = Color(0xFF94A3B8),
                                fontSize = 10.5.sp
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Formatted message content (Markdown bold & bullet parsing)
                        FormattedMedicalMessage(
                            rawText = message,
                            isEmergency = isEmergency
                        )

                        // Emergency SOS CTA if urgent symptoms detected
                        if (isEmergency && onEmergencyClick != null) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = onEmergencyClick,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFDC2626),
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "TAP TO OPEN EMERGENCY SOS",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Bottom Actions: Copy and Read Aloud (TTS)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Advisory only • Consult a physician",
                                fontSize = 9.5.sp,
                                color = Color(0xFF94A3B8),
                                fontWeight = FontWeight.Medium
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // Copy Button
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable {
                                            clipboardManager.setText(AnnotatedString(message))
                                            Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                                        }
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "Copy",
                                        tint = Color(0xFF68766F),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Copy",
                                        fontSize = 11.sp,
                                        color = Color(0xFF68766F),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                // TTS Read Aloud Button
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (isSpeaking) Color(0xFFE7F1EB) else Color.Transparent)
                                        .clickable { onSpeakClick() }
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isSpeaking) Icons.Default.StopCircle else Icons.Default.VolumeUp,
                                        contentDescription = if (isSpeaking) "Stop" else "Listen",
                                        tint = if (isSpeaking) Color(0xFF176653) else Color(0xFF68766F),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (isSpeaking) "Stop" else "Listen",
                                        fontSize = 11.sp,
                                        color = if (isSpeaking) Color(0xFF176653) else Color(0xFF68766F),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // User Avatar on right for user messages
        if (isUser) {
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF004D40), Color(0xFF00695C))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = userInitials,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 12.sp
                )
            }
        }
    }
}

/**
 * Parses markdown bold (**bold**) and bullet points (* / •)
 * into high-contrast, easily readable typography for seniors.
 */
@Composable
private fun FormattedMedicalMessage(
    rawText: String,
    isEmergency: Boolean
) {
    val annotated = remember(rawText) {
        buildAnnotatedString {
            val lines = rawText.lines()
            for ((index, line) in lines.withIndex()) {
                val trimmed = line.trim()
                if (trimmed.startsWith("•") || trimmed.startsWith("* ") || trimmed.startsWith("- ")) {
                    withStyle(SpanStyle(color = Color(0xFF176653), fontWeight = FontWeight.Bold)) {
                        append("  • ")
                    }
                    val contentAfterBullet = trimmed.removePrefix("•").removePrefix("* ").removePrefix("- ").trim()
                    appendMarkdownSpans(contentAfterBullet, isEmergency)
                } else {
                    appendMarkdownSpans(line, isEmergency)
                }
                if (index < lines.size - 1) {
                    append("\n")
                }
            }
        }
    }

    Text(
        text = annotated,
        color = if (isEmergency) Color(0xFF7F1D1D) else Color(0xFF1E293B),
        fontSize = 14.5.sp,
        lineHeight = 22.sp
    )
}

private fun AnnotatedString.Builder.appendMarkdownSpans(text: String, isEmergency: Boolean) {
    val parts = text.split("**")
    for (i in parts.indices) {
        if (i % 2 == 1) {
            // Bold span
            withStyle(
                SpanStyle(
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isEmergency) Color(0xFF991B1B) else Color(0xFF172722)
                )
            ) {
                append(parts[i])
            }
        } else {
            // Normal span
            append(parts[i])
        }
    }
}

