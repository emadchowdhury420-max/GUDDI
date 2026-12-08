package com.example.bhoot

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.OutfitFontFamily
import kotlinx.coroutines.launch

@Composable
fun BhootAdminPanelScreen(
    onBack: () -> Unit,
    repository: BhootRepository,
    stories: List<BhootAudioStory>,
    artists: List<BhootArtist>,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableStateOf(0) } // 0: Stories CMS, 1: Artist Library

    // Story Form state
    var editStoryId by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var synopsis by remember { mutableStateOf("") }
    var selectedArtistName by remember { mutableStateOf("") }
    var selectedArtistAvatar by remember { mutableStateOf("") }
    var coverUrl by remember { mutableStateOf("") }
    var audioUrl by remember { mutableStateOf("") }
    var durationSeconds by remember { mutableStateOf(180) }
    var releaseDate by remember { mutableStateOf("2026-12-06") }
    var copyrightInfo by remember { mutableStateOf("© Bhoot.com & GUDDI OTT. All rights reserved.") }
    var isFeatured by remember { mutableStateOf(false) }
    var isPublished by remember { mutableStateOf(true) }
    var statusMessage by remember { mutableStateOf("") }

    // Artist Form state
    var editArtistId by remember { mutableStateOf("") }
    var artistName by remember { mutableStateOf("") }
    var artistImageUrl by remember { mutableStateOf("") }
    var artistBio by remember { mutableStateOf("") }

    // Audio file picker for automatic duration detection
    val audioPicker = rememberLauncherFilePicker { uri ->
        if (uri != null) {
            audioUrl = uri.toString()
            durationSeconds = repository.detectAudioDurationSeconds(context, uri)
            statusMessage = "Audio selected! Duration automatically detected: ${durationSeconds / 60}m ${durationSeconds % 60}s"
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BhootBackground)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Column {
                        Text(
                            text = "BHOOT.COM ADMIN CMS",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 22.sp,
                            letterSpacing = 1.5.sp,
                            color = BhootBloodRed
                        )
                        Text(
                            text = "Secure Audio & Narrator Library Management",
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp,
                            color = BhootGhostGray
                        )
                    }
                }
            }

            // Tabs: 0 = Stories CMS, 1 = Artist Library
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = BhootSurface,
                contentColor = Color.White,
                indicator = { tabPositions ->
                    if (selectedTab < tabPositions.size) {
                        Box(
                            modifier = Modifier
                                .tabIndicatorOffset(tabPositions[selectedTab])
                                .height(3.dp)
                                .background(BhootBloodRed)
                        )
                    }
                }
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Audio Stories (${stories.size})", fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Narrator Library (${artists.size})", fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold) }
                )
            }

            if (statusMessage.isNotBlank()) {
                Surface(
                    color = BhootSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BhootBloodRed)
                ) {
                    Text(
                        text = statusMessage,
                        fontFamily = OutfitFontFamily,
                        fontSize = 12.sp,
                        color = Color.White,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (selectedTab == 0) {
                    // --- AUDIO STORIES CMS FORM ---
                    item {
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = BhootSurface),
                            border = androidx.compose.foundation.BorderStroke(1.dp, BhootSurfaceVariant)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = if (editStoryId.isBlank()) "🎙️ Upload New Bengali Horror Story" else "✏️ Edit Audio Story",
                                    fontFamily = BebasNeueFontFamily,
                                    fontSize = 18.sp,
                                    color = Color.White
                                )

                                BhootTextField("Story Title (e.g., শ্মশানঘাট)", title) { title = it }
                                BhootTextField("Synopsis / Description", synopsis) { synopsis = it }

                                // Artist Picker from Library
                                Column {
                                    Text("Select Narrator / Artist from Library:", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = BhootGhostGray)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(artists) { artist ->
                                            val isSelected = selectedArtistName == artist.name
                                            Surface(
                                                onClick = {
                                                    selectedArtistName = artist.name
                                                    selectedArtistAvatar = artist.imageUrl
                                                },
                                                shape = RoundedCornerShape(16.dp),
                                                color = if (isSelected) BhootBloodRed else BhootSurfaceVariant,
                                                border = androidx.compose.foundation.BorderStroke(1.dp, if (isSelected) Color.White else BhootGhostGray)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                ) {
                                                    AsyncImage(
                                                        model = artist.imageUrl,
                                                        contentDescription = artist.name,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.size(20.dp).clip(CircleShape)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(text = artist.name, fontFamily = OutfitFontFamily, fontSize = 11.sp, color = Color.White)
                                                }
                                            }
                                        }
                                    }
                                }

                                BhootTextField("Selected Narrator Name", selectedArtistName) { selectedArtistName = it }
                                BhootTextField("Cover Image URL", coverUrl) { coverUrl = it }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = audioUrl,
                                        onValueChange = { audioUrl = it },
                                        label = { Text("Audio File URL", fontFamily = OutfitFontFamily) },
                                        modifier = Modifier.weight(1f),
                                        colors = bhootTextFieldColors()
                                    )
                                    Button(
                                        onClick = { audioPicker.launch(arrayOf("audio/*")) },
                                        colors = ButtonDefaults.buttonColors(containerColor = BhootBloodRed),
                                        modifier = Modifier.height(56.dp)
                                    ) {
                                        Icon(imageVector = Icons.Default.CloudUpload, contentDescription = "Upload", tint = Color.White)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Detect", fontFamily = OutfitFontFamily)
                                    }
                                }

                                Text(
                                    text = "Detected Duration: ${durationSeconds / 60}m ${durationSeconds % 60}s ($durationSeconds seconds)",
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 11.sp,
                                    color = BhootGhostGray
                                )

                                BhootTextField("Release Date (YYYY-MM-DD)", releaseDate) { releaseDate = it }
                                BhootTextField("Copyright & Licensing Info", copyrightInfo) { copyrightInfo = it }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(
                                            checked = isFeatured,
                                            onCheckedChange = { isFeatured = it },
                                            colors = CheckboxDefaults.colors(checkedColor = BhootBloodRed)
                                        )
                                        Text("Featured Audio", fontFamily = OutfitFontFamily, fontSize = 12.sp, color = Color.White)
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(
                                            checked = isPublished,
                                            onCheckedChange = { isPublished = it },
                                            colors = CheckboxDefaults.colors(checkedColor = BhootBloodRed)
                                        )
                                        Text("Published", fontFamily = OutfitFontFamily, fontSize = 12.sp, color = Color.White)
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (editStoryId.isNotBlank()) {
                                        Button(
                                            onClick = {
                                                editStoryId = ""
                                                title = ""
                                                synopsis = ""
                                                coverUrl = ""
                                                audioUrl = ""
                                                statusMessage = "Edit cancelled."
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = BhootSurfaceVariant),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("Cancel", fontFamily = OutfitFontFamily)
                                        }
                                    }

                                    Button(
                                        onClick = {
                                            if (title.isBlank() || audioUrl.isBlank()) {
                                                statusMessage = "Error: Title and Audio URL are required."
                                                return@Button
                                            }
                                            scope.launch {
                                                val res = repository.saveAudioStory(
                                                    storyId = editStoryId,
                                                    title = title,
                                                    synopsis = synopsis,
                                                    artistName = selectedArtistName.ifBlank { "Unassigned" },
                                                    artistAvatarUrl = selectedArtistAvatar,
                                                    coverUrl = coverUrl.ifBlank { "https://images.unsplash.com/photo-1509198397868-475647b2a1e5?w=800" },
                                                    audioUrl = audioUrl,
                                                    durationSeconds = durationSeconds,
                                                    releaseDate = releaseDate,
                                                    copyrightInfo = copyrightInfo,
                                                    isFeatured = isFeatured,
                                                    isPublished = isPublished
                                                )
                                                if (res.isSuccess) {
                                                    statusMessage = "Successfully saved horror audio story!"
                                                    editStoryId = ""
                                                    title = ""
                                                    synopsis = ""
                                                    audioUrl = ""
                                                    coverUrl = ""
                                                } else {
                                                    statusMessage = "Failed: ${res.exceptionOrNull()?.message}"
                                                }
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = BhootBloodRed),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(if (editStoryId.isBlank()) "Publish Audio Story" else "Update Audio Story", fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    // Existing Stories List
                    items(stories) { story ->
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = BhootSurface),
                            border = androidx.compose.foundation.BorderStroke(1.dp, BhootSurfaceVariant)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AsyncImage(
                                    model = story.coverUrl,
                                    contentDescription = story.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(8.dp))
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = story.title, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                                    Text(text = "Narrator: ${story.artistName} • ${story.durationSeconds / 60}m", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = BhootBloodRed)
                                    Text(text = if (story.isPublished) "Published" else "Draft", fontFamily = OutfitFontFamily, fontSize = 10.sp, color = if (story.isPublished) Color.Green else Color.Yellow)
                                }
                                IconButton(onClick = {
                                    editStoryId = story.storyId
                                    title = story.title
                                    synopsis = story.synopsis
                                    selectedArtistName = story.artistName
                                    selectedArtistAvatar = story.artistAvatarUrl
                                    coverUrl = story.coverUrl
                                    audioUrl = story.audioUrl
                                    durationSeconds = story.durationSeconds
                                    releaseDate = story.releaseDate
                                    copyrightInfo = story.copyrightInfo
                                    isFeatured = story.isFeatured
                                    isPublished = story.isPublished
                                    statusMessage = "Loaded story for editing."
                                }) {
                                    Icon(imageVector = Icons.Default.Edit, contentDescription = "Edit", tint = Color.White)
                                }
                                IconButton(onClick = {
                                    scope.launch {
                                        val res = repository.deleteAudioStory(story.storyId)
                                        statusMessage = if (res.isSuccess) {
                                            "Deleted story."
                                        } else {
                                            "Failed to delete: ${res.exceptionOrNull()?.message}"
                                        }
                                    }
                                }) {
                                    Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete", tint = Color.Red)
                                }
                            }
                        }
                    }

                } else {
                    // --- ARTIST / NARRATOR LIBRARY FORM ---
                    item {
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = BhootSurface),
                            border = androidx.compose.foundation.BorderStroke(1.dp, BhootSurfaceVariant)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = if (editArtistId.isBlank()) "👤 Add New Narrator / Artist Profile" else "✏️ Edit Narrator Profile",
                                    fontFamily = BebasNeueFontFamily,
                                    fontSize = 18.sp,
                                    color = Color.White
                                )

                                BhootTextField("Artist Name (e.g., আর্য সেন)", artistName) { artistName = it }
                                BhootTextField("Artist Image URL", artistImageUrl) { artistImageUrl = it }
                                BhootTextField("Artist Bio / Description", artistBio) { artistBio = it }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (editArtistId.isNotBlank()) {
                                        Button(
                                            onClick = {
                                                editArtistId = ""
                                                artistName = ""
                                                artistImageUrl = ""
                                                artistBio = ""
                                                statusMessage = "Artist edit cancelled."
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = BhootSurfaceVariant),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("Cancel", fontFamily = OutfitFontFamily)
                                        }
                                    }

                                    Button(
                                        onClick = {
                                            if (artistName.isBlank()) {
                                                statusMessage = "Error: Artist name is required."
                                                return@Button
                                            }
                                            scope.launch {
                                                val res = repository.saveArtist(
                                                    artistId = editArtistId,
                                                    name = artistName,
                                                    imageUrl = artistImageUrl.ifBlank { "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=400" },
                                                    bio = artistBio
                                                )
                                                if (res.isSuccess) {
                                                    statusMessage = "Successfully saved narrator profile!"
                                                    editArtistId = ""
                                                    artistName = ""
                                                    artistImageUrl = ""
                                                    artistBio = ""
                                                } else {
                                                    statusMessage = "Failed: ${res.exceptionOrNull()?.message}"
                                                }
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = BhootBloodRed),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(if (editArtistId.isBlank()) "Save Narrator Profile" else "Update Narrator", fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    // Existing Artists List
                    items(artists) { artist ->
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = BhootSurface),
                            border = androidx.compose.foundation.BorderStroke(1.dp, BhootSurfaceVariant)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AsyncImage(
                                    model = artist.imageUrl,
                                    contentDescription = artist.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(52.dp).clip(CircleShape).border(1.dp, BhootBloodRed, CircleShape)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = artist.name, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                                    Text(text = artist.bio, fontFamily = OutfitFontFamily, fontSize = 11.sp, color = BhootGhostGray, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = {
                                    editArtistId = artist.artistId
                                    artistName = artist.name
                                    artistImageUrl = artist.imageUrl
                                    artistBio = artist.bio
                                    statusMessage = "Loaded artist for editing."
                                }) {
                                    Icon(imageVector = Icons.Default.Edit, contentDescription = "Edit", tint = Color.White)
                                }
                                IconButton(onClick = {
                                    scope.launch {
                                        val res = repository.deleteArtist(artist.artistId)
                                        statusMessage = if (res.isSuccess) {
                                            "Deleted narrator profile."
                                        } else {
                                            "Failed to delete narrator: ${res.exceptionOrNull()?.message}"
                                        }
                                    }
                                }) {
                                    Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete Narrator", tint = Color.Red)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BhootTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontFamily = OutfitFontFamily) },
        singleLine = true,
        colors = bhootTextFieldColors(),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun bhootTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = BhootSurfaceVariant,
    unfocusedContainerColor = BhootSurfaceVariant,
    focusedBorderColor = BhootBloodRed,
    unfocusedBorderColor = BhootGhostGray.copy(alpha = 0.4f),
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedLabelColor = BhootBloodRed,
    unfocusedLabelColor = BhootGhostGray
)

@Composable
private fun rememberLauncherFilePicker(onFileSelected: (Uri?) -> Unit) =
    rememberLauncherForActivityResult(contract = ActivityResultContracts.OpenDocument()) { uri ->
        onFileSelected(uri)
    }
