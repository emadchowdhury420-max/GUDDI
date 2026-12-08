package com.example.admin

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.profile.SupportCategory
import com.example.support.SupportFaqRecord
import com.example.support.supportFieldColors
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.OutfitFontFamily

@Composable
fun AdminFaqEditorDialog(
    existing: SupportFaqRecord,
    onDismiss: () -> Unit,
    onSave: (SupportFaqRecord) -> Unit
) {
    var category by remember(existing) { mutableStateOf(existing.category) }
    var question by remember(existing) { mutableStateOf(existing.question) }
    var answer by remember(existing) { mutableStateOf(existing.answer) }
    var orderText by remember(existing) { mutableStateOf(existing.displayOrder.toString()) }
    var isPublished by remember(existing) { mutableStateOf(existing.isPublished) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GuddiSurface,
        title = {
            Text(
                text = if (existing.faqId.isBlank()) "ADD NEW FAQ" else "EDIT FAQ",
                fontFamily = BebasNeueFontFamily,
                color = Color.White
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SupportCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat.title,
                            onClick = { category = cat.title },
                            label = { Text(cat.title, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = GuddiRedPrimary, selectedLabelColor = Color.White)
                        )
                    }
                }
                OutlinedTextField(
                    value = question,
                    onValueChange = { if (it.length <= 300) question = it },
                    label = { Text("Question", fontFamily = OutfitFontFamily) },
                    colors = supportFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = answer,
                    onValueChange = { if (it.length <= 4000) answer = it },
                    label = { Text("Answer", fontFamily = OutfitFontFamily) },
                    minLines = 3,
                    colors = supportFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = orderText,
                        onValueChange = { orderText = it.filter { ch -> ch.isDigit() }.take(3) },
                        label = { Text("Order", fontFamily = OutfitFontFamily) },
                        singleLine = true,
                        colors = supportFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    Text("Published", fontFamily = OutfitFontFamily, fontSize = 12.sp, color = Color.White)
                    Switch(checked = isPublished, onCheckedChange = { isPublished = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        existing.copy(
                            category = category,
                            question = question.trim(),
                            answer = answer.trim(),
                            displayOrder = orderText.toIntOrNull() ?: 99,
                            isPublished = isPublished
                        )
                    )
                },
                enabled = question.trim().length >= 3 && answer.trim().length >= 3,
                colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)
            ) {
                Text("SAVE FAQ", fontFamily = BebasNeueFontFamily)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", color = GuddiTextMuted)
            }
        }
    )
}
