package com.nosmith.nova.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.nosmith.nova.NovaApplication
import com.nosmith.nova.data.db.MemoryEntity
import com.nosmith.nova.haptics.NovaHapticsEngine
import com.nosmith.nova.ui.components.NovaDotMatrixReveal
import com.nosmith.nova.ui.components.NovaHudFrame
import com.nosmith.nova.ui.components.NovaSectionHeader
import com.nosmith.nova.ui.theme.NovaColors
import com.nosmith.nova.ui.theme.rememberReducedMotion
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private val MEMORY_CATEGORIES = listOf("PERSONAL", "STUDY", "WORK", "TECH", "PLACES", "GENERAL")

@Composable
fun NovaMemoryScreen(
    memories: List<MemoryEntity>,
    archivedMemories: List<MemoryEntity> = emptyList(),
    onSaveMemory: (String, String, String?) -> Unit,
    onUpdateMemory: (Long, String, String, String?) -> Unit,
    onArchiveMemory: (Long) -> Unit = {},
    onRestoreMemory: (Long) -> Unit = {},
    onDeleteMemory: (Long) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = remember(context) {
        (context.applicationContext as? NovaApplication)?.haptics ?: NovaHapticsEngine(context)
    }
    val reducedMotion = rememberReducedMotion()

    var searchQuery by remember { mutableStateOf("") }
    var newSubject by remember { mutableStateOf("") }
    var newContent by remember { mutableStateOf("") }
    var newCategory by remember { mutableStateOf<String?>(null) }
    var showArchived by remember { mutableStateOf(false) }
    var stackHeadOffset by remember { mutableIntStateOf(0) }
    var lastArchived by remember { mutableStateOf<MemoryEntity?>(null) }
    var selectedDetail by remember { mutableStateOf<MemoryEntity?>(null) }
    var editingMemory by remember { mutableStateOf<MemoryEntity?>(null) }
    var editSubject by remember { mutableStateOf("") }
    var editContent by remember { mutableStateOf("") }
    var editCategory by remember { mutableStateOf("PERSONAL") }

    val dateFormatter = remember {
        DateTimeFormatter.ofPattern("dd MMM yyyy • HH:mm").withZone(ZoneId.systemDefault())
    }

    val activeSource = if (showArchived) archivedMemories else memories
    val filtered = remember(activeSource, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) activeSource
        else activeSource.filter {
            it.subjectDisplay.lowercase().contains(q) ||
                it.content.lowercase().contains(q) ||
                it.keywords.lowercase().contains(q) ||
                it.category.lowercase().contains(q) ||
                it.fullStatement.lowercase().contains(q)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(NovaColors.TrueBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            NovaSectionHeader(
                title = "LOCAL_MEMORY.db",
                trailing = if (showArchived) "${archivedMemories.size} ARCHIVED" else "${memories.size} CARDS"
            )
        }

        // Undo archive banner
        if (lastArchived != null) {
            item(key = "undo_banner") {
                AnimatedVisibility(visible = true, enter = fadeIn(), exit = fadeOut()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, NovaColors.SignalRed, RoundedCornerShape(12.dp))
                            .background(NovaColors.Graphite)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ARCHIVED: ${lastArchived!!.subjectDisplay.uppercase()}",
                            style = MaterialTheme.typography.labelMedium,
                            color = NovaColors.White,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "UNDO",
                            style = MaterialTheme.typography.labelLarge,
                            color = NovaColors.SignalRed,
                            modifier = Modifier
                                .clickable {
                                    lastArchived?.let { onRestoreMemory(it.id) }
                                    lastArchived = null
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // Stacked Interactive Cards (Active mode, non-empty)
        if (!showArchived && filtered.isNotEmpty()) {
            item(key = "memory_card_stack") {
                val ordered = remember(filtered, stackHeadOffset) {
                    val shift = if (filtered.isEmpty()) 0 else (stackHeadOffset % filtered.size)
                    filtered.drop(shift) + filtered.take(shift)
                }
                MemoryCardStack(
                    cards = ordered,
                    dateFormatter = dateFormatter,
                    reducedMotion = reducedMotion,
                    onSwipeLeftArchive = { card ->
                        haptics.pulseButtonPress()
                        lastArchived = card
                        onArchiveMemory(card.id)
                    },
                    onSwipeRightNext = {
                        haptics.pulseTick()
                        stackHeadOffset++
                    },
                    onTapCard = { card ->
                        haptics.pulseButtonPress()
                        selectedDetail = card
                    }
                )
            }
        }

        // Search + Active/Archived Filter Row
        if (memories.isNotEmpty() || archivedMemories.isNotEmpty()) {
            item(key = "search_filter") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        label = { Text("SEARCH SUBJECT, LOCATION, CATEGORY") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NovaColors.SignalRed,
                            unfocusedBorderColor = NovaColors.BorderDim,
                            focusedTextColor = NovaColors.White,
                            unfocusedTextColor = NovaColors.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChipPill(
                            label = "ACTIVE (${memories.size})",
                            selected = !showArchived,
                            onClick = { showArchived = false },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChipPill(
                            label = "ARCHIVED (${archivedMemories.size})",
                            selected = showArchived,
                            onClick = { showArchived = true },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Create New Memory Card
        item(key = "create_memory_card") {
            NovaHudFrame(
                borderColor = NovaColors.SignalRed.copy(alpha = 0.7f),
                containerColor = NovaColors.Graphite,
                showScanlines = false
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "STORE NEW FACT OR LOCATION",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaColors.SignalRed
                    )
                    OutlinedTextField(
                        value = newSubject,
                        onValueChange = { newSubject = it },
                        singleLine = true,
                        label = { Text("SUBJECT (e.g. socks, passport, keys)") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NovaColors.SignalRed,
                            unfocusedBorderColor = NovaColors.BorderDim,
                            focusedTextColor = NovaColors.White,
                            unfocusedTextColor = NovaColors.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newContent,
                        onValueChange = { newContent = it },
                        singleLine = true,
                        label = { Text("LOCATION / DETAIL (e.g. in the third rack)") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NovaColors.SignalRed,
                            unfocusedBorderColor = NovaColors.BorderDim,
                            focusedTextColor = NovaColors.White,
                            unfocusedTextColor = NovaColors.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MEMORY_CATEGORIES.forEach { cat ->
                            val selected = newCategory == cat
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(
                                        1.dp,
                                        if (selected) NovaColors.SignalRed else NovaColors.BorderDim,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .background(
                                        if (selected) NovaColors.DeepRed.copy(alpha = 0.45f) else NovaColors.TrueBlack
                                    )
                                    .clickable { newCategory = if (selected) null else cat }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = cat,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) NovaColors.White else NovaColors.Muted
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, NovaColors.SignalRed, RoundedCornerShape(10.dp))
                                .background(NovaColors.DeepRed.copy(alpha = 0.50f))
                                .clickable {
                                    if (newSubject.isNotBlank() && newContent.isNotBlank()) {
                                        onSaveMemory(newSubject.trim(), newContent.trim(), newCategory)
                                        newSubject = ""
                                        newContent = ""
                                        newCategory = null
                                    }
                                }
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("SAVE", style = MaterialTheme.typography.labelLarge, color = NovaColors.White)
                        }
                        if (memories.isNotEmpty() || archivedMemories.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, NovaColors.BorderDim, RoundedCornerShape(10.dp))
                                    .background(NovaColors.TrueBlack)
                                    .clickable { onClearAll() }
                                    .padding(horizontal = 12.dp, vertical = 11.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("WIPE ALL", style = MaterialTheme.typography.labelSmall, color = NovaColors.Muted)
                            }
                        }
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item(key = "empty_memories") {
                NovaHudFrame(
                    borderColor = NovaColors.BorderDim,
                    containerColor = NovaColors.VoidBlack,
                    showScanlines = false
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = when {
                                showArchived -> "NO ARCHIVED MEMORIES"
                                memories.isEmpty() -> "NO LOCAL MEMORIES STORED"
                                else -> "NO MATCHING MEMORIES"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = NovaColors.White
                        )
                        Text(
                            text = "Say: \"Nova, my socks are in the third rack, second closet\" or ask \"Where are my socks?\"",
                            style = MaterialTheme.typography.bodyMedium,
                            color = NovaColors.Muted
                        )
                    }
                }
            }
        } else if (showArchived) {
            items(filtered, key = { it.id }) { item ->
                NovaDotMatrixReveal(revealKey = "arch_${item.id}") {
                    NovaHudFrame(
                        borderColor = NovaColors.BorderDim,
                        containerColor = NovaColors.Graphite,
                        showScanlines = false
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedDetail = item }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "${item.subjectDisplay.uppercase()} • ${item.category}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = NovaColors.SignalRed
                                )
                                Text(
                                    text = item.content,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = NovaColors.White
                                )
                            }
                            IconButton(onClick = { onRestoreMemory(item.id) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.Refresh, contentDescription = "Restore", tint = NovaColors.White)
                            }
                            IconButton(onClick = { onDeleteMemory(item.id) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = NovaColors.Muted)
                            }
                        }
                    }
                }
            }
        }
    }

    // Smooth in-place expanded detail card (preserves the card's visual identity)
    val detail = selectedDetail
    AnimatedVisibility(
        visible = detail != null,
        enter = fadeIn() + androidx.compose.animation.scaleIn(initialScale = 0.92f),
        exit = fadeOut() + androidx.compose.animation.scaleOut(targetScale = 0.92f)
    ) {
        if (detail != null) {
            val related = remember(memories, detail) {
                memories.filter { it.id != detail.id && it.category == detail.category }.take(3)
            }
            val shape = RoundedCornerShape(22.dp)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(NovaColors.TrueBlack.copy(alpha = 0.86f))
                    .clickable(onClick = { selectedDetail = null })
                    .padding(18.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .border(1.5.dp, NovaColors.SignalRed, shape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(NovaColors.DeepRed, NovaColors.GradientEnd, NovaColors.Graphite)
                            )
                        )
                        .clickable(enabled = false, onClick = {})
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${detail.subjectDisplay.uppercase()} LOCATION",
                                style = MaterialTheme.typography.titleMedium,
                                color = NovaColors.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .border(1.dp, NovaColors.SignalRed, RoundedCornerShape(6.dp))
                                    .background(NovaColors.TrueBlack.copy(alpha = 0.6f))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(detail.category, style = MaterialTheme.typography.labelSmall, color = NovaColors.White)
                            }
                        }

                        Text(
                            text = detail.fullStatement,
                            style = MaterialTheme.typography.titleLarge,
                            color = NovaColors.White
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "CREATED: ${dateFormatter.format(Instant.ofEpochMilli(detail.createdAtMillis))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = NovaColors.White.copy(alpha = 0.72f)
                            )
                            Text(
                                "UPDATED: ${dateFormatter.format(Instant.ofEpochMilli(detail.updatedAtMillis))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = NovaColors.White.copy(alpha = 0.72f)
                            )
                        }

                        if (related.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("RELATED MEMORIES", style = MaterialTheme.typography.labelSmall, color = NovaColors.AccentGlow)
                                related.forEach { rel ->
                                    Text(
                                        text = "• ${rel.subjectDisplay}: ${rel.content}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = NovaColors.White.copy(alpha = 0.80f)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, NovaColors.White.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                                    .clickable {
                                        editingMemory = detail
                                        editSubject = detail.subjectDisplay
                                        editContent = detail.content
                                        editCategory = detail.category
                                        selectedDetail = null
                                    }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("EDIT", style = MaterialTheme.typography.labelSmall, color = NovaColors.White)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, NovaColors.SignalRed, RoundedCornerShape(10.dp))
                                    .clickable {
                                        if (detail.isArchived) onRestoreMemory(detail.id) else {
                                            lastArchived = detail
                                            onArchiveMemory(detail.id)
                                        }
                                        selectedDetail = null
                                    }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(if (detail.isArchived) "RESTORE" else "ARCHIVE", style = MaterialTheme.typography.labelSmall, color = NovaColors.White)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, NovaColors.BorderDim, RoundedCornerShape(10.dp))
                                    .clickable {
                                        onDeleteMemory(detail.id)
                                        selectedDetail = null
                                    }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("DELETE", style = MaterialTheme.typography.labelSmall, color = NovaColors.Muted)
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(NovaColors.TrueBlack.copy(alpha = 0.65f))
                                .clickable { selectedDetail = null }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("RETURN TO STACK", style = MaterialTheme.typography.labelLarge, color = NovaColors.White)
                        }
                    }
                }
            }
        }
    }

    // Edit Dialog
    val editing = editingMemory
    if (editing != null) {
        AlertDialog(
            onDismissRequest = { editingMemory = null },
            containerColor = NovaColors.Graphite,
            titleContentColor = NovaColors.White,
            textContentColor = NovaColors.White,
            title = { Text("EDIT MEMORY", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editSubject,
                        onValueChange = { editSubject = it },
                        singleLine = true,
                        label = { Text("SUBJECT") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NovaColors.SignalRed,
                            unfocusedBorderColor = NovaColors.BorderDim,
                            focusedTextColor = NovaColors.White,
                            unfocusedTextColor = NovaColors.White
                        )
                    )
                    OutlinedTextField(
                        value = editContent,
                        onValueChange = { editContent = it },
                        singleLine = true,
                        label = { Text("LOCATION / DETAIL") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NovaColors.SignalRed,
                            unfocusedBorderColor = NovaColors.BorderDim,
                            focusedTextColor = NovaColors.White,
                            unfocusedTextColor = NovaColors.White
                        )
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MEMORY_CATEGORIES.forEach { cat ->
                            val sel = editCategory == cat
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(1.dp, if (sel) NovaColors.SignalRed else NovaColors.BorderDim, RoundedCornerShape(8.dp))
                                    .background(if (sel) NovaColors.DeepRed.copy(alpha = 0.4f) else NovaColors.TrueBlack)
                                    .clickable { editCategory = cat }
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Text(cat, style = MaterialTheme.typography.labelSmall, color = if (sel) NovaColors.White else NovaColors.Muted)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (editSubject.isNotBlank() && editContent.isNotBlank()) {
                            onUpdateMemory(editing.id, editSubject.trim(), editContent.trim(), editCategory)
                            editingMemory = null
                        }
                    }
                ) {
                    Text("SAVE", color = NovaColors.SignalRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingMemory = null }) {
                    Text("CANCEL", color = NovaColors.Muted)
                }
            }
        )
    }
}

@Composable
private fun FilterChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, if (selected) NovaColors.SignalRed else NovaColors.BorderDim, RoundedCornerShape(10.dp))
            .background(if (selected) NovaColors.DeepRed.copy(alpha = 0.35f) else NovaColors.Graphite)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) NovaColors.White else NovaColors.Muted
        )
    }
}

@Composable
private fun MemoryCardStack(
    cards: List<MemoryEntity>,
    dateFormatter: DateTimeFormatter,
    reducedMotion: Boolean,
    onSwipeLeftArchive: (MemoryEntity) -> Unit,
    onSwipeRightNext: () -> Unit,
    onTapCard: (MemoryEntity) -> Unit
) {
    val visibleCards = cards.take(3)
    val scope = rememberCoroutineScope()
    val dragX = remember { Animatable(0f) }
    val dragY = remember { Animatable(0f) }
    var isHolding by remember { mutableStateOf(false) }

    val holdScale by animateFloatAsState(
        targetValue = if (isHolding && !reducedMotion) 1.035f else 1f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 360f),
        label = "card_hold_scale"
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(228.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            visibleCards.reversed().forEachIndexed { revIdx, card ->
                val depth = (visibleCards.size - 1) - revIdx
                val isTop = depth == 0
                androidx.compose.runtime.key(card.id) {
                    val stackScale by animateFloatAsState(
                        targetValue = 1f - depth * 0.045f,
                        animationSpec = spring(dampingRatio = 0.74f, stiffness = 260f),
                        label = "stack_scale_${card.id}"
                    )
                    val stackOffsetY by androidx.compose.animation.core.animateDpAsState(
                        targetValue = (depth * 14).dp,
                        animationSpec = spring(dampingRatio = 0.74f, stiffness = 260f),
                        label = "stack_offset_${card.id}"
                    )
                    val stackAlpha by animateFloatAsState(
                        targetValue = if (isTop) {
                            (1f - kotlin.math.abs(dragX.value) / 900f).coerceIn(0.15f, 1f)
                        } else {
                            1f - depth * 0.16f
                        },
                        animationSpec = spring(dampingRatio = 0.78f, stiffness = 280f),
                        label = "stack_alpha_${card.id}"
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(198.dp)
                            .offset(y = stackOffsetY)
                            .then(
                                if (isTop) {
                                    Modifier
                                        .offset { IntOffset(dragX.value.roundToInt(), dragY.value.roundToInt()) }
                                        .graphicsLayer {
                                            scaleX = stackScale * holdScale
                                            scaleY = stackScale * holdScale
                                            alpha = stackAlpha
                                            rotationZ = if (reducedMotion) 0f else (dragX.value / 26f).coerceIn(-16f, 16f)
                                        }
                                        .pointerInput(card.id) {
                                            detectTapGestures(
                                                onPress = {
                                                    isHolding = true
                                                    tryAwaitRelease()
                                                    isHolding = false
                                                },
                                                onTap = { onTapCard(card) }
                                            )
                                        }
                                        .pointerInput(card.id) {
                                            detectDragGestures(
                                                onDragStart = { isHolding = true },
                                                onDragEnd = {
                                                    isHolding = false
                                                    scope.launch {
                                                        when {
                                                            dragX.value < -200f -> {
                                                                dragX.animateTo(
                                                                    -950f,
                                                                    androidx.compose.animation.core.tween(220, easing = androidx.compose.animation.core.FastOutSlowInEasing)
                                                                )
                                                                onSwipeLeftArchive(card)
                                                                dragX.snapTo(0f)
                                                                dragY.snapTo(0f)
                                                            }
                                                            dragX.value > 200f -> {
                                                                dragX.animateTo(
                                                                    950f,
                                                                    androidx.compose.animation.core.tween(220, easing = androidx.compose.animation.core.FastOutSlowInEasing)
                                                                )
                                                                onSwipeRightNext()
                                                                dragX.snapTo(0f)
                                                                dragY.snapTo(0f)
                                                            }
                                                            else -> {
                                                                dragX.animateTo(0f, spring(dampingRatio = 0.65f, stiffness = 320f))
                                                                dragY.animateTo(0f, spring(dampingRatio = 0.65f, stiffness = 320f))
                                                            }
                                                        }
                                                    }
                                                },
                                                onDragCancel = {
                                                    isHolding = false
                                                    scope.launch {
                                                        dragX.animateTo(0f, spring())
                                                        dragY.animateTo(0f, spring())
                                                    }
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    scope.launch {
                                                        dragX.snapTo(dragX.value + dragAmount.x)
                                                        dragY.snapTo((dragY.value + dragAmount.y * 0.35f).coerceIn(-60f, 60f))
                                                    }
                                                }
                                            )
                                        }
                                } else {
                                    Modifier.graphicsLayer {
                                        scaleX = stackScale
                                        scaleY = stackScale
                                        alpha = stackAlpha
                                    }
                                }
                            )
                    ) {
                        FintechCyberMemoryCard(
                            memory = card,
                            dateText = dateFormatter.format(Instant.ofEpochMilli(card.createdAtMillis)),
                            isElevated = isTop && isHolding
                        )
                    }
                }
            }
        }
        Text(
            text = "SWIPE LEFT TO ARCHIVE • SWIPE RIGHT FOR NEXT • TAP FOR DETAILS",
            style = MaterialTheme.typography.labelSmall,
            color = NovaColors.Muted,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
    }
}

@Composable
private fun FintechCyberMemoryCard(
    memory: MemoryEntity,
    dateText: String,
    isElevated: Boolean
) {
    val shape = RoundedCornerShape(20.dp)
    val accent = NovaColors.SignalRed
    val deep = NovaColors.DeepRed
    val end = NovaColors.GradientEnd
    val borderCol = if (isElevated) NovaColors.White.copy(alpha = 0.75f) else accent.copy(alpha = 0.65f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(shape)
            .border(if (isElevated) 1.5.dp else 1.dp, borderCol, shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(deep, end, NovaColors.Graphite)
                )
            )
    ) {
        // Halftone dot-matrix & category illustration background
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cols = 8
            val rows = 4
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.08f),
                        radius = 1.6.dp.toPx(),
                        center = Offset(size.width - (c + 1) * 14.dp.toPx(), (r + 1) * 14.dp.toPx())
                    )
                }
            }
            drawCategoryIllustration(
                category = memory.category,
                accent = accent,
                topLeft = Offset(size.width - 76.dp.toPx(), size.height - 74.dp.toPx()),
                boxSize = 58.dp.toPx()
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${memory.subjectDisplay.uppercase()} LOCATION",
                    style = MaterialTheme.typography.labelLarge,
                    color = NovaColors.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .border(1.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                        .background(NovaColors.TrueBlack.copy(alpha = 0.55f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = memory.category,
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaColors.White
                    )
                }
            }

            Text(
                text = memory.content.replaceFirstChar { it.uppercase() }.let {
                    if (it.endsWith(".")) it else "$it."
                },
                style = MaterialTheme.typography.titleLarge,
                color = NovaColors.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "CREATED: $dateText",
                    style = MaterialTheme.typography.labelSmall,
                    color = NovaColors.White.copy(alpha = 0.72f)
                )
                Text(
                    text = "TAP FOR DETAILS ↗",
                    style = MaterialTheme.typography.labelSmall,
                    color = NovaColors.White.copy(alpha = 0.88f)
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCategoryIllustration(
    category: String,
    accent: Color,
    topLeft: Offset,
    boxSize: Float
) {
    val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
    val col = Color.White.copy(alpha = 0.28f)
    val hi = accent.copy(alpha = 0.55f)
    when (category.uppercase()) {
        "PERSONAL" -> {
            // Wardrobe / drawer unit
            drawRoundRect(col, topLeft, Size(boxSize, boxSize * 0.85f), CornerRadius(6f, 6f), style = stroke)
            drawLine(col, Offset(topLeft.x, topLeft.y + boxSize * 0.42f), Offset(topLeft.x + boxSize, topLeft.y + boxSize * 0.42f), strokeWidth = 2.dp.toPx())
            drawCircle(hi, radius = 3.dp.toPx(), center = Offset(topLeft.x + boxSize * 0.5f, topLeft.y + boxSize * 0.22f))
            drawCircle(hi, radius = 3.dp.toPx(), center = Offset(topLeft.x + boxSize * 0.5f, topLeft.y + boxSize * 0.64f))
        }
        "STUDY" -> {
            // Book / notebook
            drawRoundRect(col, topLeft, Size(boxSize * 0.82f, boxSize), CornerRadius(6f, 6f), style = stroke)
            drawLine(hi, Offset(topLeft.x + boxSize * 0.22f, topLeft.y), Offset(topLeft.x + boxSize * 0.22f, topLeft.y + boxSize), strokeWidth = 2.dp.toPx())
        }
        "WORK" -> {
            // Briefcase
            drawRoundRect(col, Offset(topLeft.x, topLeft.y + boxSize * 0.22f), Size(boxSize, boxSize * 0.68f), CornerRadius(6f, 6f), style = stroke)
            drawRoundRect(hi, Offset(topLeft.x + boxSize * 0.30f, topLeft.y + boxSize * 0.06f), Size(boxSize * 0.40f, boxSize * 0.16f), CornerRadius(4f, 4f), style = stroke)
        }
        "TECH" -> {
            // Microchip / processor
            drawRoundRect(col, Offset(topLeft.x + boxSize * 0.18f, topLeft.y + boxSize * 0.18f), Size(boxSize * 0.64f, boxSize * 0.64f), CornerRadius(6f, 6f), style = stroke)
            drawCircle(hi, radius = boxSize * 0.14f, center = Offset(topLeft.x + boxSize * 0.5f, topLeft.y + boxSize * 0.5f))
        }
        "PLACES" -> {
            // Location pin
            drawCircle(col, radius = boxSize * 0.30f, center = Offset(topLeft.x + boxSize * 0.5f, topLeft.y + boxSize * 0.38f), style = stroke)
            drawCircle(hi, radius = boxSize * 0.10f, center = Offset(topLeft.x + boxSize * 0.5f, topLeft.y + boxSize * 0.38f))
        }
        else -> {
            // Abstract geometric prism
            val p = Path().apply {
                moveTo(topLeft.x + boxSize * 0.5f, topLeft.y)
                lineTo(topLeft.x + boxSize, topLeft.y + boxSize * 0.85f)
                lineTo(topLeft.x, topLeft.y + boxSize * 0.85f)
                close()
            }
            drawPath(p, col, style = stroke)
        }
    }
}
