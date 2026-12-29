package com.nosmith.nova.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nosmith.nova.data.db.MemoryEntity
import com.nosmith.nova.ui.components.NovaDotMatrixReveal
import com.nosmith.nova.ui.components.NovaHudFrame
import com.nosmith.nova.ui.components.NovaSectionHeader
import com.nosmith.nova.ui.components.NovaStatusTag
import com.nosmith.nova.ui.theme.NovaColors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * NOVA 2.0 Local Memory Management Screen:
 * Persistent Room-backed storage for user facts & item locations.
 * Supports search, manual add, edit, individual delete, and clear all.
 */
@Composable
fun NovaMemoryScreen(
    memories: List<MemoryEntity>,
    onSaveMemory: (subject: String, content: String) -> Unit,
    onUpdateMemory: (id: Long, subject: String, content: String) -> Unit,
    onDeleteMemory: (id: Long) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var newSubject by remember { mutableStateOf("") }
    var newContent by remember { mutableStateOf("") }
    var editingMemory by remember { mutableStateOf<MemoryEntity?>(null) }

    val filtered = remember(memories, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) memories
        else memories.filter {
            it.subjectDisplay.lowercase().contains(q) ||
                it.content.lowercase().contains(q) ||
                it.keywords.lowercase().contains(q)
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
                trailing = "${memories.size} STORED"
            )
        }

        item {
            NovaHudFrame(
                borderColor = NovaColors.TechnicalCyan.copy(alpha = 0.6f),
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
                        text = "STORE NEW FACT OR LOCATION (OFFLINE ONLY)",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaColors.TechnicalCyan
                    )
                    OutlinedTextField(
                        value = newSubject,
                        onValueChange = { newSubject = it },
                        singleLine = true,
                        label = { Text("SUBJECT (e.g. socks, passport, keys)") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NovaColors.TechnicalCyan,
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
                            focusedBorderColor = NovaColors.TechnicalCyan,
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
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .border(1.dp, NovaColors.SignalRed)
                                .background(NovaColors.DeepRed.copy(alpha = 0.45f))
                                .clickable {
                                    if (newSubject.isNotBlank() && newContent.isNotBlank()) {
                                        onSaveMemory(newSubject.trim(), newContent.trim())
                                        newSubject = ""
                                        newContent = ""
                                    }
                                }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("SAVE LOCALLY", style = MaterialTheme.typography.labelLarge, color = NovaColors.White)
                        }
                        if (memories.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .border(1.dp, NovaColors.BorderDim)
                                    .background(NovaColors.TrueBlack)
                                    .clickable { onClearAll() }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("WIPE ALL", style = MaterialTheme.typography.labelSmall, color = NovaColors.Muted)
                            }
                        }
                    }
                }
            }
        }

        if (memories.isNotEmpty()) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    label = { Text("SEARCH MEMORIES") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NovaColors.ElectricBlue,
                        unfocusedBorderColor = NovaColors.BorderDim,
                        focusedTextColor = NovaColors.White,
                        unfocusedTextColor = NovaColors.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (filtered.isEmpty()) {
            item {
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
                            text = if (memories.isEmpty()) "NO LOCAL MEMORIES STORED" else "NO MATCHING MEMORIES",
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
        } else {
            items(filtered, key = { it.id }) { item ->
                NovaDotMatrixReveal(revealKey = "mem_${item.id}") {
                    NovaHudFrame(
                        borderColor = NovaColors.BorderDim,
                        containerColor = NovaColors.Graphite,
                        showScanlines = false
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    NovaStatusTag(label = item.subjectDisplay.uppercase(), active = true)
                                    val updatedLabel = Instant.ofEpochMilli(item.updatedAtMillis)
                                        .atZone(ZoneId.systemDefault())
                                        .format(DateTimeFormatter.ofPattern("MMM dd HH:mm"))
                                    Text(
                                        text = updatedLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NovaColors.Muted
                                    )
                                }
                                Text(
                                    text = item.fullStatement,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = NovaColors.White
                                )
                            }
                            IconButton(
                                onClick = { editingMemory = item },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit memory", tint = NovaColors.TechnicalCyan)
                            }
                            IconButton(
                                onClick = { onDeleteMemory(item.id) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete memory", tint = NovaColors.SignalRed)
                            }
                        }
                    }
                }
            }
        }
    }

    editingMemory?.let { target ->
        var editSubj by remember(target.id) { mutableStateOf(target.subjectDisplay) }
        var editCont by remember(target.id) { mutableStateOf(target.content) }
        AlertDialog(
            onDismissRequest = { editingMemory = null },
            containerColor = NovaColors.Graphite,
            title = { Text("EDIT MEMORY", color = NovaColors.White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editSubj,
                        onValueChange = { editSubj = it },
                        label = { Text("Subject") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = editCont,
                        onValueChange = { editCont = it },
                        label = { Text("Location / Detail") }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (editSubj.isNotBlank() && editCont.isNotBlank()) {
                            onUpdateMemory(target.id, editSubj.trim(), editCont.trim())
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
