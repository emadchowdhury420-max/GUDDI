package com.example.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Unpublished
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.audio.BhootArtist
import com.example.audio.BhootAudioHelper
import com.example.audio.BhootAudioRepository
import com.example.audio.BhootAudioStory
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiGold
import com.example.ui.theme.GuddiGreen
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiSurfaceVariant
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Owner/Admin CMS controls strictly for Bhoot.com Horror Audio Stories & Narrators.
 * Syncs live with /bhoot_audio_stories and /bhoot_artists across Android and Web.
 */
@Composable
fun AdminBhootAudioSection(
    repository: BhootAudioRepository,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val stories by repository.observeAllStoriesForAdmin().collectAsStateWithLifecycle(initialValue = emptyList())
    val artists by repository.observeArtists().collectAsStateWithLifecycle(initialValue = emptyList())

    var activeTab by remember { mutableIntStateOf(0) } // 0 = Stories, 1 = Narrators
    var editingStory by remember { mutableStateOf<BhootAudioStory?>(null) }
    var editingArtist by remember { mutableStateOf<BhootArtist?>(null) }
    var confirmDeleteStory by remember { mutableStateOf<BhootAudioStory?>(null) }
    var confirmDeleteArtist by remember { mutableStateOf<BhootArtist?>(null) }
    var statusBanner by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("admin_bhoot_audio_section")
    ) {
        statusBanner?.let { (isError, msg) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (isError) Color(0xFF330C10) else Color(0xFF0F2E1E))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = msg,
                    fontFamily = OutfitFontFamily,
                    fontSize = 12.sp,
                    color = if (isError) Color(0xFFFFCDD2) else Color(0xFFC8E6C9),
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { statusBanner = null }) {
                    Text("OK", color = Color.White, fontSize = 11.sp)
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Headphones, contentDescription = null, tint = GuddiRedPrimary)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "BHOOT.COM AUDIO CMS",
                                fontFamily = BebasNeueFontFamily,
                                fontSize = 20.sp,
                                color = Color.White
                            )
                            Text(
                                text = "${stories.count { it.isPublished }} published • ${stories.count { !it.isPublished }} drafts • ${artists.size} narrators",
                                fontFamily = OutfitFontFamily,
                                fontSize = 11.sp,
                                color = GuddiTextMuted
                            )
                        }
                    }
                    Button(
                        onClick = {
                            if (activeTab == 0) {
                                val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                                editingStory = BhootAudioStory(releaseDate = today, isPublished = true)
                            } else {
                                editingArtist = BhootArtist()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("admin_bhoot_add_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (activeTab == 0) "ADD STORY" else "ADD NARRATOR", fontFamily = BebasNeueFontFamily, fontSize = 13.sp)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        leadingIcon = { Icon(Icons.Default.Headphones, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Stories (${stories.size})", fontFamily = OutfitFontFamily, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GuddiRedPrimary,
                            selectedLabelColor = Color.White,
                            containerColor = GuddiSurfaceVariant,
                            labelColor = GuddiTextSecondary
                        ),
                        modifier = Modifier.testTag("admin_bhoot_tab_stories")
                    )
                    FilterChip(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        leadingIcon = { Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Narrators (${artists.size})", fontFamily = OutfitFontFamily, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GuddiRedPrimary,
                            selectedLabelColor = Color.White,
                            containerColor = GuddiSurfaceVariant,
                            labelColor = GuddiTextSecondary
                        ),
                        modifier = Modifier.testTag("admin_bhoot_tab_artists")
                    )
                }
            }

            if (activeTab == 0) {
                if (stories.isEmpty()) {
                    item {
                        Text(
                            text = "No horror audio stories yet. Tap ADD STORY to publish one to both Android and Web.",
                            fontFamily = OutfitFontFamily,
                            fontSize = 12.sp,
                            color = GuddiTextMuted
                        )
                    }
                } else {
                    items(stories, key = { it.storyId }) { story ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(GuddiSurface)
                                .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = story.title,
                                        fontFamily = OutfitFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${story.artistName.ifBlank { "No narrator" }} • ${BhootAudioHelper.formatDurationSeconds(story.durationSeconds)} • ${if (story.isPublished) "Published" else "Draft"}${if (story.isFeatured) " • Featured" else ""}",
                                        fontFamily = OutfitFontFamily,
                                        fontSize = 11.sp,
                                        color = if (story.isPublished) GuddiGreen else GuddiGold
                                    )
                                    Text(
                                        text = story.audioUrl,
                                        fontFamily = OutfitFontFamily,
                                        fontSize = 10.sp,
                                        color = GuddiTextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                IconButton(onClick = {
                                    scope.launch {
                                        repository.togglePublishStory(story)
                                            .onSuccess { statusBanner = false to "Updated publish state for '${story.title}'." }
                                            .onFailure { statusBanner = true to (it.localizedMessage ?: "Update failed.") }
                                    }
                                }) {
                                    Icon(
                                        imageVector = if (story.isPublished) Icons.Default.Unpublished else Icons.Default.Publish,
                                        contentDescription = if (story.isPublished) "Unpublish" else "Publish",
                                        tint = if (story.isPublished) GuddiGold else GuddiGreen
                                    )
                                }
                                IconButton(onClick = { editingStory = story }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit Story", tint = Color.White)
                                }
                                IconButton(onClick = { confirmDeleteStory = story }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete Story", tint = Color(0xFFFF6E6E))
                                }
                            }
                        }
                    }
                }
            } else {
                if (artists.isEmpty()) {
                    item {
                        Text(
                            text = "No narrators added yet. Tap ADD NARRATOR to create one.",
                            fontFamily = OutfitFontFamily,
                            fontSize = 12.sp,
                            color = GuddiTextMuted
                        )
                    }
                } else {
                    items(artists, key = { it.artistId }) { artist ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(GuddiSurface)
                                .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (artist.imageUrl.isNotBlank()) {
                                AsyncImage(
                                    model = artist.imageUrl,
                                    contentDescription = artist.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(44.dp).clip(CircleShape)
                                )
                            } else {
                                Icon(Icons.Default.Mic, contentDescription = null, tint = GuddiRedPrimary, modifier = Modifier.size(28.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(artist.name, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White)
                                if (artist.bio.isNotBlank()) {
                                    Text(artist.bio, fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            IconButton(onClick = { editingArtist = artist }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit Narrator", tint = Color.White)
                            }
                            IconButton(onClick = { confirmDeleteArtist = artist }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete Narrator", tint = Color(0xFFFF6E6E))
                            }
                        }
                    }
                }
            }
        }
    }

    editingStory?.let { initial ->
        BhootStoryEditorDialog(
            initial = initial,
            onDismiss = { editingStory = null },
            onSave = { updated ->
                editingStory = null
                scope.launch {
                    repository.saveStory(updated)
                        .onSuccess { statusBanner = false to "Saved '${updated.title}' to shared database." }
                        .onFailure { statusBanner = true to (it.localizedMessage ?: "Failed to save story.") }
                }
            }
        )
    }

    editingArtist?.let { initial ->
        BhootArtistEditorDialog(
            initial = initial,
            onDismiss = { editingArtist = null },
            onSave = { updated ->
                editingArtist = null
                scope.launch {
                    repository.saveArtist(updated)
                        .onSuccess { statusBanner = false to "Saved narrator '${updated.name}'." }
                        .onFailure { statusBanner = true to (it.localizedMessage ?: "Failed to save narrator.") }
                }
            }
        )
    }

    confirmDeleteStory?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmDeleteStory = null },
            containerColor = GuddiSurface,
            title = { Text("DELETE AUDIO STORY?", fontFamily = BebasNeueFontFamily, color = Color.White) },
            text = { Text("Permanently remove '${target.title}' from Android and Web?", fontFamily = OutfitFontFamily, color = GuddiTextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDeleteStory = null
                        scope.launch {
                            repository.deleteStory(target.storyId)
                                .onSuccess { statusBanner = false to "Deleted '${target.title}'." }
                                .onFailure { statusBanner = true to (it.localizedMessage ?: "Delete failed.") }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)
                ) {
                    Text("DELETE", fontFamily = BebasNeueFontFamily)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteStory = null }) { Text("CANCEL", color = GuddiTextMuted) }
            }
        )
    }

    confirmDeleteArtist?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmDeleteArtist = null },
            containerColor = GuddiSurface,
            title = { Text("DELETE NARRATOR?", fontFamily = BebasNeueFontFamily, color = Color.White) },
            text = { Text("Remove narrator '${target.name}' from the directory?", fontFamily = OutfitFontFamily, color = GuddiTextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDeleteArtist = null
                        scope.launch {
                            repository.deleteArtist(target.artistId)
                                .onSuccess { statusBanner = false to "Deleted '${target.name}'." }
                                .onFailure { statusBanner = true to (it.localizedMessage ?: "Delete failed.") }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)
                ) {
                    Text("DELETE", fontFamily = BebasNeueFontFamily)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteArtist = null }) { Text("CANCEL", color = GuddiTextMuted) }
            }
        )
    }
}

@Composable
private fun BhootStoryEditorDialog(
    initial: BhootAudioStory,
    onDismiss: () -> Unit,
    onSave: (BhootAudioStory) -> Unit
) {
    var title by remember { mutableStateOf(initial.title) }
    var artistName by remember { mutableStateOf(initial.artistName) }
    var audioUrl by remember { mutableStateOf(initial.audioUrl) }
    var coverUrl by remember { mutableStateOf(initial.coverUrl) }
    var durationInput by remember { mutableStateOf(if (initial.durationSeconds > 0) initial.durationSeconds.toString() else "600") }
    var releaseDate by remember { mutableStateOf(initial.releaseDate) }
    var synopsis by remember { mutableStateOf(initial.synopsis) }
    var copyrightInfo by remember { mutableStateOf(initial.copyrightInfo) }
    var isFeatured by remember { mutableStateOf(initial.isFeatured) }
    var isPublished by remember { mutableStateOf(initial.isPublished) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = GuddiRedPrimary,
        unfocusedBorderColor = GuddiBorder,
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White
    )

    val valid = title.trim().isNotEmpty() && BhootAudioHelper.isValidStreamUrl(audioUrl)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GuddiSurface,
        title = {
            Text(
                text = if (initial.storyId.isBlank()) "ADD AUDIO STORY" else "EDIT AUDIO STORY",
                fontFamily = BebasNeueFontFamily,
                color = Color.White
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Story Title *") }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = artistName, onValueChange = { artistName = it }, label = { Text("Narrator Name") }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = audioUrl, onValueChange = { audioUrl = it }, label = { Text("Audio Stream URL (https://...) *") }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = coverUrl, onValueChange = { coverUrl = it }, label = { Text("Cover Image URL (optional)") }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = durationInput, onValueChange = { durationInput = it }, label = { Text("Duration (seconds)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = releaseDate, onValueChange = { releaseDate = it }, label = { Text("Release Date (YYYY-MM-DD)") }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = synopsis, onValueChange = { synopsis = it }, label = { Text("Synopsis") }, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = copyrightInfo, onValueChange = { copyrightInfo = it }, label = { Text("Copyright Notice") }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Published (visible to all users)", fontFamily = OutfitFontFamily, fontSize = 12.sp, color = Color.White)
                    Switch(checked = isPublished, onCheckedChange = { isPublished = it }, colors = SwitchDefaults.colors(checkedTrackColor = GuddiGreen))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Featured Story", fontFamily = OutfitFontFamily, fontSize = 12.sp, color = Color.White)
                    Switch(checked = isFeatured, onCheckedChange = { isFeatured = it }, colors = SwitchDefaults.colors(checkedTrackColor = GuddiGold))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initial.copy(
                            title = title.trim(),
                            artistName = artistName.trim(),
                            audioUrl = audioUrl.trim(),
                            coverUrl = coverUrl.trim(),
                            durationSeconds = durationInput.trim().toIntOrNull()?.coerceIn(0, 86400) ?: 0,
                            releaseDate = releaseDate.trim(),
                            synopsis = synopsis.trim(),
                            copyrightInfo = copyrightInfo.trim().ifBlank { "© Bhoot.com & GUDDI" },
                            isFeatured = isFeatured,
                            isPublished = isPublished
                        )
                    )
                },
                enabled = valid,
                colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)
            ) {
                Text("SAVE STORY", fontFamily = BebasNeueFontFamily)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL", color = GuddiTextMuted) }
        }
    )
}

@Composable
private fun BhootArtistEditorDialog(
    initial: BhootArtist,
    onDismiss: () -> Unit,
    onSave: (BhootArtist) -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var imageUrl by remember { mutableStateOf(initial.imageUrl) }
    var bio by remember { mutableStateOf(initial.bio) }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = GuddiRedPrimary,
        unfocusedBorderColor = GuddiBorder,
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GuddiSurface,
        title = { Text(if (initial.artistId.isBlank()) "ADD NARRATOR" else "EDIT NARRATOR", fontFamily = BebasNeueFontFamily, color = Color.White) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Narrator Name *") }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = imageUrl, onValueChange = { imageUrl = it }, label = { Text("Avatar Image URL (optional)") }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = bio, onValueChange = { bio = it }, label = { Text("Short Bio") }, colors = fieldColors, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(initial.copy(name = name.trim(), imageUrl = imageUrl.trim(), bio = bio.trim())) },
                enabled = name.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)
            ) {
                Text("SAVE NARRATOR", fontFamily = BebasNeueFontFamily)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL", color = GuddiTextMuted) }
        }
    )
}
