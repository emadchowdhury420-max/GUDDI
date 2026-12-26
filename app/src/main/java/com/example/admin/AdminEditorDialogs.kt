package com.example.admin

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiSurfaceVariant
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ContentEditorDialog(
    item: AdminContentModel,
    onDismiss: () -> Unit,
    onSave: (AdminContentModel) -> Unit
) {
    var title by remember { mutableStateOf(item.title) }
    var originalTitle by remember { mutableStateOf(item.originalTitle) }
    var synopsis by remember { mutableStateOf(item.synopsis) }
    var contentType by remember { mutableStateOf(item.contentType.ifBlank { "MOVIE" }) }
    var selectedGenres by remember { mutableStateOf(item.genres.toSet()) }
    var customGenres by remember { mutableStateOf("") }
    var languages by remember { mutableStateOf(item.languages.joinToString(", ")) }
    var countries by remember { mutableStateOf(item.countries.joinToString(", ")) }
    var industries by remember { mutableStateOf(item.industries.joinToString(", ")) }
    var cast by remember { mutableStateOf(item.cast.joinToString(", ")) }
    var director by remember { mutableStateOf(item.director) }
    var releaseYear by remember { mutableStateOf(item.releaseYear.toString()) }
    var duration by remember { mutableStateOf(item.durationMinutes.toString()) }
    var quality by remember { mutableStateOf(item.quality) }
    var audioLanguage by remember { mutableStateOf(item.audioLanguage) }
    var category by remember { mutableStateOf(item.category) }
    var imdbRating by remember { mutableStateOf(if (item.imdbRating > 0.0) item.imdbRating.toString() else "") }
    var posterUrl by remember { mutableStateOf(item.posterUrl) }
    var bannerUrl by remember { mutableStateOf(item.bannerUrl) }
    var videoUrl by remember { mutableStateOf(item.videoUrl) }
    var downloadUrl by remember { mutableStateOf(item.downloadUrl) }
    var trailerUrl by remember { mutableStateOf(item.trailerUrl) }
    var isPublished by remember { mutableStateOf(item.isPublished) }
    var isFeatured by remember { mutableStateOf(item.isFeatured) }
    var isGuddiOriginal by remember { mutableStateOf(item.isGuddiOriginal) }
    var isAdult18Plus by remember { mutableStateOf(item.isAdult18Plus) }

    var pickingTarget by remember { mutableStateOf("poster") }
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            if (pickingTarget == "poster") posterUrl = uri.toString() else bannerUrl = uri.toString()
        }
    }

    val presetGenres = listOf("Action", "Drama", "Thriller", "Comedy", "Crime", "Romance", "Horror", "Sci-Fi", "Historical", "War")
    val contentTypes = listOf("MOVIE", "SERIES", "DRAMA", "SHORT")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GuddiSurface,
        shape = RoundedCornerShape(16.dp),
        title = {
            Text(
                text = if (item.contentId.isBlank()) "ADD NEW CONTENT" else "EDIT CONTENT",
                fontFamily = BebasNeueFontFamily,
                fontSize = 20.sp,
                color = Color.White
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CmsField("Title *", title) { title = it }
                CmsField("Original / Localized Title", originalTitle) { originalTitle = it }
                CmsField("Synopsis", synopsis, singleLine = false) { synopsis = it }

                Text("Content Type", fontFamily = OutfitFontFamily, fontSize = 12.sp, color = GuddiTextSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    contentTypes.forEach { type ->
                        FilterChip(
                            selected = contentType == type,
                            onClick = { contentType = type },
                            label = { Text(type, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = GuddiRedPrimary,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }

                Text("Genres (Select Multiple)", fontFamily = OutfitFontFamily, fontSize = 12.sp, color = GuddiTextSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    presetGenres.forEach { g ->
                        val selected = selectedGenres.any { it.equals(g, ignoreCase = true) }
                        FilterChip(
                            selected = selected,
                            onClick = {
                                selectedGenres = if (selected) {
                                    selectedGenres.filterNot { it.equals(g, ignoreCase = true) }.toSet()
                                } else {
                                    selectedGenres + g
                                }
                            },
                            label = { Text(g, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = GuddiRedPrimary,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
                CmsField("Additional Genres (comma separated)", customGenres) { customGenres = it }
                CmsField("Languages (comma separated)", languages) { languages = it }
                CmsField("Countries (comma separated)", countries) { countries = it }
                CmsField("Industries (comma separated)", industries) { industries = it }
                CmsField("Cast (comma separated)", cast) { cast = it }
                CmsField("Director", director) { director = it }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CmsField("Year", releaseYear, modifier = Modifier.weight(1f)) { releaseYear = it }
                    CmsField("Duration (m)", duration, modifier = Modifier.weight(1f)) { duration = it }
                }
                CmsField("Quality Tag (e.g. 4K UHD, 1080p)", quality) { quality = it }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CmsField("Audio Language", audioLanguage, modifier = Modifier.weight(1f)) { audioLanguage = it }
                    CmsField("IMDb Rating", imdbRating, modifier = Modifier.weight(1f)) { imdbRating = it }
                }
                CmsField("Category", category) { category = it }

                CmsField("Poster URL (HTTPS or Pick Image)", posterUrl) { posterUrl = it }
                OutlinedButton(
                    onClick = {
                        pickingTarget = "poster"
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Select Poster from Photo Picker", fontFamily = OutfitFontFamily, fontSize = 12.sp)
                }

                CmsField("Banner / Backdrop URL", bannerUrl) { bannerUrl = it }
                OutlinedButton(
                    onClick = {
                        pickingTarget = "banner"
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Select Banner from Photo Picker", fontFamily = OutfitFontFamily, fontSize = 12.sp)
                }

                CmsField("Authorized Video Stream URL (MP4/HLS)", videoUrl) { videoUrl = it }
                CmsField("Download URL (Optional)", downloadUrl) { downloadUrl = it }
                CmsField("Trailer URL (MP4/HLS)", trailerUrl) { trailerUrl = it }

                CmsSwitchRow("Published (Visible to users; off = Draft)", isPublished) { isPublished = it }
                CmsSwitchRow("Featured Title", isFeatured) { isFeatured = it }
                CmsSwitchRow("GUDDI Original", isGuddiOriginal) { isGuddiOriginal = it }
                CmsSwitchRow("18+ Mature Content", isAdult18Plus) { isAdult18Plus = it }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val extra = customGenres.split(",").map { it.trim() }.filter { it.isNotBlank() }
                    val mergedGenres = (selectedGenres.toList() + extra).distinct().ifEmpty { listOf("Drama") }
                    val updated = item.copy(
                        title = title.trim().ifBlank { "Untitled" },
                        originalTitle = originalTitle.trim(),
                        synopsis = synopsis.trim(),
                        contentType = contentType,
                        genres = mergedGenres,
                        languages = languages.split(",").map { it.trim() }.filter { it.isNotBlank() }.ifEmpty { listOf("Bangla") },
                        countries = countries.split(",").map { it.trim() }.filter { it.isNotBlank() }.ifEmpty { listOf("Bangladesh") },
                        industries = industries.split(",").map { it.trim() }.filter { it.isNotBlank() }.ifEmpty { listOf("Dhallywood") },
                        cast = cast.split(",").map { it.trim() }.filter { it.isNotBlank() },
                        director = director.trim(),
                        releaseYear = releaseYear.toIntOrNull() ?: 2026,
                        durationMinutes = duration.toIntOrNull() ?: 120,
                        quality = quality.trim().ifBlank { "4K UHD" },
                        audioLanguage = audioLanguage.trim(),
                        category = category.trim(),
                        imdbRating = (imdbRating.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 10.0),
                        posterUrl = posterUrl.trim(),
                        bannerUrl = bannerUrl.trim(),
                        videoUrl = videoUrl.trim(),
                        downloadUrl = downloadUrl.trim(),
                        trailerUrl = trailerUrl.trim(),
                        isPublished = isPublished,
                        isFeatured = isFeatured,
                        isGuddiOriginal = isGuddiOriginal,
                        isAdult18Plus = isAdult18Plus
                    )
                    onSave(updated)
                },
                colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)
            ) {
                Text(if (isPublished) "SAVE & PUBLISH" else "SAVE AS DRAFT", fontFamily = BebasNeueFontFamily, fontSize = 14.sp)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", fontFamily = OutfitFontFamily, color = GuddiTextMuted)
            }
        }
    )
}

@Composable
fun SeasonEditorDialog(
    contentId: String,
    existing: AdminSeasonModel?,
    onDismiss: () -> Unit,
    onSave: (AdminSeasonModel) -> Unit
) {
    var seasonNum by remember { mutableStateOf((existing?.seasonNumber ?: 1).toString()) }
    var title by remember { mutableStateOf(existing?.title ?: "Season ${existing?.seasonNumber ?: 1}") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GuddiSurface,
        title = { Text(if (existing == null) "ADD SEASON" else "EDIT SEASON", fontFamily = BebasNeueFontFamily, color = Color.White) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CmsField("Season Number", seasonNum) { seasonNum = it }
                CmsField("Season Title", title) { title = it }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val num = seasonNum.toIntOrNull() ?: 1
                    onSave(
                        AdminSeasonModel(
                            seasonId = existing?.seasonId ?: "",
                            contentId = contentId,
                            seasonNumber = num,
                            title = title.ifBlank { "Season $num" }
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)
            ) {
                Text("SAVE SEASON", fontFamily = BebasNeueFontFamily)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL", color = GuddiTextMuted) }
        }
    )
}

@Composable
fun EpisodeEditorDialog(
    contentId: String,
    seasons: List<AdminSeasonModel>,
    existing: AdminEpisodeModel?,
    onDismiss: () -> Unit,
    onSave: (AdminEpisodeModel) -> Unit
) {
    var selectedSeasonId by remember { mutableStateOf(existing?.seasonId ?: seasons.firstOrNull()?.seasonId ?: "") }
    var episodeNumber by remember { mutableStateOf((existing?.episodeNumber ?: 1).toString()) }
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var durationMinutes by remember { mutableStateOf((existing?.durationMinutes ?: 45).toString()) }
    var releaseDate by remember { mutableStateOf(existing?.releaseDate ?: "2026") }
    var thumbnailUrl by remember { mutableStateOf(existing?.thumbnailUrl ?: "") }
    var videoUrl by remember { mutableStateOf(existing?.videoUrl ?: "") }
    var downloadUrl by remember { mutableStateOf(existing?.downloadUrl ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GuddiSurface,
        title = { Text(if (existing == null) "ADD EPISODE" else "EDIT EPISODE", fontFamily = BebasNeueFontFamily, color = Color.White) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (seasons.isNotEmpty()) {
                    Text("Season", fontFamily = OutfitFontFamily, fontSize = 12.sp, color = GuddiTextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        seasons.forEach { s ->
                            FilterChip(
                                selected = selectedSeasonId == s.seasonId,
                                onClick = { selectedSeasonId = s.seasonId },
                                label = { Text("S${s.seasonNumber}", fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = GuddiRedPrimary, selectedLabelColor = Color.White)
                            )
                        }
                    }
                }
                CmsField("Episode Number", episodeNumber) { episodeNumber = it }
                CmsField("Episode Title *", title) { title = it }
                CmsField("Description", description, singleLine = false) { description = it }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CmsField("Duration (m)", durationMinutes, modifier = Modifier.weight(1f)) { durationMinutes = it }
                    CmsField("Release Date", releaseDate, modifier = Modifier.weight(1f)) { releaseDate = it }
                }
                CmsField("Thumbnail URL", thumbnailUrl) { thumbnailUrl = it }
                CmsField("Authorized Video URL (MP4/HLS)", videoUrl) { videoUrl = it }
                CmsField("Download URL (Optional)", downloadUrl) { downloadUrl = it }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val num = episodeNumber.toIntOrNull() ?: 1
                    onSave(
                        AdminEpisodeModel(
                            episodeId = existing?.episodeId ?: "",
                            seasonId = selectedSeasonId.ifBlank { "default_season" },
                            contentId = contentId,
                            episodeNumber = num,
                            title = title.ifBlank { "Episode $num" },
                            description = description,
                            thumbnailUrl = thumbnailUrl,
                            durationMinutes = durationMinutes.toIntOrNull() ?: 45,
                            releaseDate = releaseDate,
                            videoUrl = videoUrl,
                            downloadUrl = downloadUrl.trim()
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)
            ) {
                Text("SAVE EPISODE", fontFamily = BebasNeueFontFamily)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL", color = GuddiTextMuted) }
        }
    )
}

@Composable
fun TaxonomyEditorDialog(
    collection: String,
    existing: AdminTaxonomyModel?,
    onDismiss: () -> Unit,
    onSave: (AdminTaxonomyModel) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var extra by remember { mutableStateOf(existing?.secondaryValue ?: "") }
    var coverUrl by remember { mutableStateOf(existing?.coverUrl ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GuddiSurface,
        title = { Text("EDIT ${collection.uppercase()}", fontFamily = BebasNeueFontFamily, color = Color.White) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CmsField("Name *", name) { name = it }
                if (collection == "genres" || collection == "languages" || collection == "countries") {
                    CmsField(
                        if (collection == "countries") "Country Code (e.g. BD)" else "Emoji / Icon",
                        extra
                    ) { extra = it }
                }
                if (collection == "genres") {
                    CmsField("Genre Cover Image URL", coverUrl) { coverUrl = it }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(
                            AdminTaxonomyModel(
                                id = existing?.id ?: "",
                                name = name.trim(),
                                secondaryValue = extra.trim(),
                                coverUrl = coverUrl.trim()
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)
            ) {
                Text("SAVE", fontFamily = BebasNeueFontFamily)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL", color = GuddiTextMuted) }
        }
    )
}

@Composable
fun BannerEditorDialog(
    existing: AdminBannerModel?,
    onDismiss: () -> Unit,
    onSave: (AdminBannerModel) -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var subtitle by remember { mutableStateOf(existing?.subtitle ?: "") }
    var contentId by remember { mutableStateOf(existing?.contentId ?: "") }
    var imageUrl by remember { mutableStateOf(existing?.imageUrl ?: "") }
    var priority by remember { mutableStateOf((existing?.priority ?: 1).toString()) }
    var isActive by remember { mutableStateOf(existing?.isActive ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GuddiSurface,
        title = { Text(if (existing == null) "ADD BANNER" else "EDIT BANNER", fontFamily = BebasNeueFontFamily, color = Color.White) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CmsField("Banner Title *", title) { title = it }
                CmsField("Subtitle", subtitle) { subtitle = it }
                CmsField("Linked Content ID", contentId) { contentId = it }
                CmsField("Banner Image URL *", imageUrl) { imageUrl = it }
                CmsField("Display Order", priority) { priority = it }
                CmsSwitchRow("Active on Home Carousel", isActive) { isActive = it }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank() && imageUrl.isNotBlank()) {
                        onSave(
                            AdminBannerModel(
                                bannerId = existing?.bannerId ?: "",
                                contentId = contentId,
                                title = title,
                                subtitle = subtitle,
                                imageUrl = imageUrl,
                                isActive = isActive,
                                priority = priority.toIntOrNull() ?: 1
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)
            ) {
                Text("SAVE BANNER", fontFamily = BebasNeueFontFamily)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL", color = GuddiTextMuted) }
        }
    )
}

@Composable
private fun CmsField(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontFamily = OutfitFontFamily, fontSize = 12.sp) },
        singleLine = singleLine,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = GuddiRedPrimary,
            unfocusedBorderColor = GuddiBorder,
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White
        ),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
private fun CmsSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(GuddiSurfaceVariant)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, fontFamily = OutfitFontFamily, fontSize = 12.sp, color = Color.White, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = GuddiRedPrimary)
        )
    }
}
