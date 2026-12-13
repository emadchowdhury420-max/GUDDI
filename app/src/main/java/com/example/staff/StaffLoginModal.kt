package com.example.staff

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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

@Composable
fun StaffLoginModal(
    staffList: List<StaffMember>,
    isOwner: Boolean = false,
    currentOwnerEmail: String = com.example.admin.OwnerAccounts.PRIMARY_OWNER_EMAIL,
    onLogin: (email: String, role: String, staffId: String) -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(GuddiSurface)
            .padding(20.dp)
            .testTag("staff_login_modal")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "GUDDI STAFF PORTAL LOGIN",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 22.sp,
                    color = Color.White
                )
                Text(
                    text = "ChowdhuryShaheb Technologies • Phase 22",
                    fontFamily = OutfitFontFamily,
                    fontSize = 12.sp,
                    color = GuddiRedPrimary
                )
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
            }
        }

        Spacer(Modifier.height(14.dp))

        // Owner/Admin Quick Login (Visible only to authenticated Owner)
        if (isOwner) {
            val resolvedOwnerEmail = if (com.example.admin.OwnerAccounts.isOwnerEmail(currentOwnerEmail)) {
                currentOwnerEmail.trim()
            } else {
                com.example.admin.OwnerAccounts.PRIMARY_OWNER_EMAIL
            }
            Surface(
                onClick = { onLogin(resolvedOwnerEmail, "OWNER", "owner_admin") },
                shape = RoundedCornerShape(10.dp),
                color = GuddiRedPrimary.copy(alpha = 0.2f),
                border = androidx.compose.foundation.BorderStroke(1.dp, GuddiRedPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("login_owner_btn")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = GuddiRedPrimary, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "Owner / Administrator", fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White)
                        Text(text = "Full system control, salary approval & direct payouts", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextMuted)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        Text(
            text = "SELECT PART-TIME STAFF ACCOUNT:",
            fontFamily = BebasNeueFontFamily,
            fontSize = 14.sp,
            color = Color.White
        )
        Spacer(Modifier.height(8.dp))

        val listToDisplay = staffList.ifEmpty { StaffRepository.seedDefaultStaffMembers() }

        LazyColumn(
            modifier = Modifier.height(300.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(listToDisplay) { staff ->
                Surface(
                    onClick = {
                        val roleStr = if (staff.role == StaffRole.MANAGER) "MANAGER" else "STAFF_${staff.role.name}"
                        onLogin(staff.email, roleStr, staff.staffId)
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = GuddiSurfaceVariant,
                    border = androidx.compose.foundation.BorderStroke(0.5.dp, GuddiBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("staff_login_item_${staff.staffId}")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(GuddiRedPrimary.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Person, contentDescription = null, tint = GuddiRedPrimary, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = staff.name, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                            Text(text = "${staff.role.title} • Schedule: ${staff.workingHours}", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextSecondary)
                        }
                    }
                }
            }
        }
    }
}
