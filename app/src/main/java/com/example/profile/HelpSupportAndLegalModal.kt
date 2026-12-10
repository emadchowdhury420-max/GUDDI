package com.example.profile

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.support.FaqCenterSection
import com.example.support.SupportFaqRecord
import com.example.support.SupportNotificationRecord
import com.example.support.SupportRepository
import com.example.support.SupportTicketRecord
import com.example.support.SupportTicketsTabContent
import com.example.support.UserTicketDetailView
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBackground
import com.example.ui.theme.GuddiBlack
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiGreen
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiSurfaceVariant
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HelpSupportAndLegalModal(
    initialTab: Int = 0,
    userId: String,
    userDisplayName: String = "GUDDI User",
    userContact: String = "",
    supportSettings: SupportSettingsConfig,
    supportTickets: List<SupportTicketRecord> = emptyList(),
    supportNotifications: List<SupportNotificationRecord> = emptyList(),
    publishedFaqs: List<SupportFaqRecord> = emptyList(),
    supportRepository: SupportRepository? = null,
    onShowMessage: (String) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val effectiveRepo = remember(supportRepository) { supportRepository ?: SupportRepository(context) }

    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    // Sub-tabs under Help & Support: 0 = Channels & Categories, 1 = Tickets, 2 = FAQs
    var supportSubTab by remember { mutableIntStateOf(0) }
    var activeTicketId by remember { mutableStateOf<String?>(null) }
    var selectedCategory by remember { mutableStateOf(SupportCategory.GENERAL_INQUIRIES) }
    var expandPrivacy by remember { mutableStateOf(false) }
    var expandTerms by remember { mutableStateOf(false) }

    val activeTicket = remember(activeTicketId, supportTickets) {
        activeTicketId?.let { id -> supportTickets.firstOrNull { it.ticketId == id } }
    }

    BackHandler {
        if (activeTicket != null) {
            activeTicketId = null
        } else {
            onClose()
        }
    }

    val officialEmail = supportSettings.supportEmail.ifBlank { GuddiCompanyInfo.SUPPORT_EMAIL }
    val validWhatsAppUrl = remember(supportSettings.whatsappLink) {
        SupportUrlHelper.sanitizeConfiguredChannelUrl(supportSettings.whatsappLink)
    }
    val validTelegramUrl = remember(supportSettings.telegramLink) {
        SupportUrlHelper.sanitizeConfiguredChannelUrl(supportSettings.telegramLink)
    }
    val visibleCategories = remember(supportSettings.enabledCategories) {
        if (supportSettings.enabledCategories.isEmpty()) {
            SupportCategory.entries
        } else {
            SupportCategory.entries.filter { cat ->
                supportSettings.enabledCategories.any { it.equals(cat.title, ignoreCase = true) }
            }.ifEmpty { SupportCategory.entries }
        }
    }
    val unreadNotifCount = remember(supportNotifications) { supportNotifications.count { !it.isRead } }

    if (activeTicket != null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(GuddiBackground)
                .statusBarsPadding()
        ) {
            UserTicketDetailView(
                ticket = activeTicket,
                userId = userId,
                userDisplayName = userDisplayName,
                supportRepository = effectiveRepo,
                onShowMessage = onShowMessage,
                onBack = { activeTicketId = null }
            )
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GuddiBackground)
            .statusBarsPadding()
            .testTag("help_support_legal_modal")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(GuddiBlack)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (selectedTab == 0) "HELP & SUPPORT CENTER" else "APP INFO & LEGAL",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 23.sp,
                    letterSpacing = 1.sp,
                    color = Color.White
                )
                Text(
                    text = "${GuddiCompanyInfo.COMPANY_NAME} • Customer Care",
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = GuddiTextMuted
                )
            }
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = GuddiSurface,
            contentColor = Color.White,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                    color = GuddiRedPrimary
                )
            }
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = {
                    Text(
                        text = if (unreadNotifCount > 0) "HELP & SUPPORT ($unreadNotifCount)" else "HELP & SUPPORT",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 15.sp
                    )
                }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("ABOUT & LEGAL", fontFamily = BebasNeueFontFamily, fontSize = 15.sp) }
            )
        }

        if (selectedTab == 0) {
            // Sub-Navigation inside Help & Support
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GuddiSurfaceVariant)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val subTabs = listOf(
                    0 to "Channels",
                    1 to if (unreadNotifCount > 0) "Tickets ($unreadNotifCount)" else "Tickets (${supportTickets.size})",
                    2 to "FAQs (${publishedFaqs.size})"
                )
                subTabs.forEach { (idx, label) ->
                    FilterChip(
                        selected = supportSubTab == idx,
                        onClick = { supportSubTab = idx },
                        label = {
                            Text(label, fontFamily = OutfitFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GuddiRedPrimary,
                            selectedLabelColor = Color.White,
                            containerColor = GuddiSurface,
                            labelColor = GuddiTextSecondary
                        ),
                        modifier = Modifier.testTag("support_subtab_$idx")
                    )
                }
            }

            when (supportSubTab) {
                1 -> {
                    SupportTicketsTabContent(
                        userId = userId,
                        userDisplayName = userDisplayName,
                        userContact = userContact,
                        enabledCategories = supportSettings.enabledCategories,
                        initialCategory = selectedCategory,
                        tickets = supportTickets,
                        notifications = supportNotifications,
                        supportRepository = effectiveRepo,
                        onSelectTicket = { activeTicketId = it.ticketId },
                        onShowMessage = onShowMessage
                    )
                }
                2 -> {
                    FaqCenterSection(
                        faqs = publishedFaqs,
                        onOpenNewTicket = { supportSubTab = 1 }
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Availability Hours Card
                        if (supportSettings.availabilityInfo.isNotBlank()) {
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(GuddiSurface)
                                        .border(1.dp, GuddiBorder, RoundedCornerShape(14.dp))
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.AccessTime, contentDescription = null, tint = GuddiGreen, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text("SUPPORT AVAILABILITY", fontFamily = BebasNeueFontFamily, fontSize = 14.sp, color = Color.White)
                                        Text(supportSettings.availabilityInfo, fontFamily = OutfitFontFamily, fontSize = 12.sp, color = GuddiTextSecondary)
                                    }
                                }
                            }
                        }

                        // 11 Categories Selector + Direct Ticket Button
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(GuddiSurface)
                                    .border(1.dp, GuddiBorder, RoundedCornerShape(16.dp))
                                    .padding(16.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(imageVector = Icons.Default.HelpOutline, contentDescription = null, tint = GuddiRedPrimary, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "SELECT SUPPORT CATEGORY",
                                        fontFamily = BebasNeueFontFamily,
                                        fontSize = 18.sp,
                                        color = Color.White
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    visibleCategories.forEach { cat ->
                                        val isSelected = cat == selectedCategory
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = { selectedCategory = cat },
                                            label = { Text(cat.title, fontFamily = OutfitFontFamily, fontSize = 11.sp) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = GuddiRedPrimary,
                                                selectedLabelColor = Color.White,
                                                containerColor = GuddiSurfaceVariant,
                                                labelColor = GuddiTextSecondary
                                            ),
                                            modifier = Modifier.testTag("support_cat_${cat.name.lowercase()}")
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(GuddiSurfaceVariant)
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        text = selectedCategory.title,
                                        fontFamily = OutfitFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = selectedCategory.hint,
                                        fontFamily = OutfitFontFamily,
                                        fontSize = 12.sp,
                                        color = GuddiTextSecondary
                                    )
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                Button(
                                    onClick = { supportSubTab = 1 },
                                    colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("open_ticket_for_category_btn")
                                ) {
                                    Icon(Icons.Default.ConfirmationNumber, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("SUBMIT TICKET FOR ${selectedCategory.title.uppercase()}", fontFamily = BebasNeueFontFamily, fontSize = 14.sp)
                                }
                            }
                        }

                        // Official Support Channels Card (WhatsApp, Telegram, Gmail)
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(GuddiSurface)
                                    .border(1.dp, GuddiBorder, RoundedCornerShape(16.dp))
                                    .padding(16.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(imageVector = Icons.Default.SupportAgent, contentDescription = null, tint = GuddiGreen, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "OFFICIAL SUPPORT CHANNELS",
                                        fontFamily = BebasNeueFontFamily,
                                        fontSize = 18.sp,
                                        color = Color.White
                                    )
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                Button(
                                    onClick = {
                                        val mailUri = SupportUrlHelper.buildGmailSupportUri(
                                            category = selectedCategory,
                                            userId = userId,
                                            email = officialEmail
                                        )
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse(mailUri)))
                                        }.onFailure {
                                            onShowMessage("No email app found. Contact: $officialEmail")
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("support_gmail_btn")
                                ) {
                                    Icon(imageVector = Icons.Default.Email, contentDescription = "Gmail Support", modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("EMAIL GUDDI SUPPORT ($officialEmail)", fontFamily = BebasNeueFontFamily, fontSize = 14.sp)
                                }

                                // Always available: GUDDI Official User Community (strictly separate from @GUDDIOfficial content channel)
                                Spacer(modifier = Modifier.height(10.dp))
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(GuddiBlack)
                                        .border(1.dp, GuddiRedPrimary.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                                        .clickable {
                                            TelegramCommunityHelper.openOfficialTelegramUrl(
                                                context = context,
                                                url = TelegramCommunityHelper.OFFICIAL_COMMUNITY_URL,
                                                onError = onShowMessage
                                            )
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp)
                                        .testTag("support_official_community_btn")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Image(
                                            painter = painterResource(id = R.drawable.ic_telegram_official),
                                            contentDescription = "Telegram Official Icon",
                                            modifier = Modifier.size(28.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = TelegramCommunityHelper.OFFICIAL_COMMUNITY_DISPLAY_NAME,
                                                fontFamily = OutfitFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                color = Color.White
                                            )
                                            Text(
                                                text = "User help, discussions & updates • @GUDDIOfficial_Community",
                                                fontFamily = OutfitFontFamily,
                                                fontSize = 11.sp,
                                                color = GuddiTextSecondary
                                            )
                                        }
                                        Text(
                                            text = "JOIN",
                                            fontFamily = BebasNeueFontFamily,
                                            fontSize = 14.sp,
                                            color = GuddiRedPrimary
                                        )
                                    }
                                }

                                // WhatsApp & Channel links ONLY appear when official HTTPS URLs are configured
                                if (validWhatsAppUrl != null) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    OutlinedButton(
                                        onClick = {
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(validWhatsAppUrl)))
                                            }.onFailure {
                                                onShowMessage("Unable to open official WhatsApp link.")
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, GuddiGreen),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("support_whatsapp_btn")
                                    ) {
                                        Icon(imageVector = Icons.AutoMirrored.Filled.Send, contentDescription = "WhatsApp Support", tint = GuddiGreen, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("OPEN OFFICIAL WHATSAPP SUPPORT", fontFamily = BebasNeueFontFamily, fontSize = 14.sp, color = GuddiGreen)
                                    }
                                }

                                if (validTelegramUrl != null) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    OutlinedButton(
                                        onClick = {
                                            TelegramCommunityHelper.openOfficialTelegramUrl(
                                                context = context,
                                                url = validTelegramUrl,
                                                onError = onShowMessage
                                            )
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF24A1DE)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("support_telegram_btn")
                                    ) {
                                        Image(
                                            painter = painterResource(id = R.drawable.ic_telegram_official),
                                            contentDescription = "Telegram Channel Icon",
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("OPEN OFFICIAL TELEGRAM CHANNEL", fontFamily = BebasNeueFontFamily, fontSize = 14.sp, color = Color(0xFF24A1DE))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(GuddiSurface)
                            .border(1.dp, GuddiBorder, RoundedCornerShape(16.dp))
                            .padding(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.Business, contentDescription = null, tint = GuddiRedPrimary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("ABOUT GUDDI", fontFamily = BebasNeueFontFamily, fontSize = 18.sp, color = Color.White)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = GuddiCompanyInfo.ABOUT_GUDDI,
                            fontFamily = OutfitFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = GuddiTextSecondary
                        )

                        Spacer(modifier = Modifier.height(14.dp))
                        Text("ABOUT ${GuddiCompanyInfo.COMPANY_NAME.uppercase()}", fontFamily = BebasNeueFontFamily, fontSize = 17.sp, color = Color.White)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = GuddiCompanyInfo.ABOUT_COMPANY,
                            fontFamily = OutfitFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = GuddiTextSecondary
                        )
                    }
                }

                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(GuddiSurface)
                            .border(1.dp, GuddiBorder, RoundedCornerShape(16.dp))
                            .clickable { expandPrivacy = !expandPrivacy }
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(imageVector = Icons.Default.PrivacyTip, contentDescription = null, tint = GuddiRedPrimary, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("PRIVACY POLICY", fontFamily = BebasNeueFontFamily, fontSize = 18.sp, color = Color.White)
                            }
                            Icon(
                                imageVector = if (expandPrivacy) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = "Toggle Privacy Policy",
                                tint = GuddiTextMuted
                            )
                        }

                        if (expandPrivacy) {
                            Spacer(modifier = Modifier.height(10.dp))
                            GuddiCompanyInfo.PRIVACY_POLICY_SECTIONS.forEach { (heading, body) ->
                                Text(heading, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White)
                                Text(body, fontFamily = OutfitFontFamily, fontSize = 11.sp, lineHeight = 16.sp, color = GuddiTextSecondary, modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
                            }
                        } else {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Tap to read GUDDI's full Privacy Policy.", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextMuted)
                        }
                    }
                }

                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(GuddiSurface)
                            .border(1.dp, GuddiBorder, RoundedCornerShape(16.dp))
                            .clickable { expandTerms = !expandTerms }
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(imageVector = Icons.Default.Gavel, contentDescription = null, tint = GuddiRedPrimary, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("TERMS & CONDITIONS", fontFamily = BebasNeueFontFamily, fontSize = 18.sp, color = Color.White)
                            }
                            Icon(
                                imageVector = if (expandTerms) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = "Toggle Terms & Conditions",
                                tint = GuddiTextMuted
                            )
                        }

                        if (expandTerms) {
                            Spacer(modifier = Modifier.height(10.dp))
                            GuddiCompanyInfo.TERMS_CONDITIONS_SECTIONS.forEach { (heading, body) ->
                                Text(heading, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White)
                                Text(body, fontFamily = OutfitFontFamily, fontSize = 11.sp, lineHeight = 16.sp, color = GuddiTextSecondary, modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
                            }
                        } else {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Tap to read GUDDI's full Terms & Conditions.", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextMuted)
                        }
                    }
                }

                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(GuddiSurface)
                            .border(1.dp, GuddiBorder, RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.LocationOn, contentDescription = null, tint = GuddiRedPrimary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("DEVELOPER & LEGAL CONTACT", fontFamily = BebasNeueFontFamily, fontSize = 18.sp, color = Color.White)
                        }

                        LegalInfoRow("App Version", "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})")
                        LegalInfoRow("Developer / Company", GuddiCompanyInfo.COMPANY_NAME)
                        LegalInfoRow("Owner", GuddiCompanyInfo.OWNER_NAME)
                        LegalInfoRow("Support Email", GuddiCompanyInfo.SUPPORT_EMAIL)
                        LegalInfoRow("Official Address", GuddiCompanyInfo.COMPANY_ADDRESS)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = GuddiCompanyInfo.COPYRIGHT_NOTICE,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            color = GuddiTextMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegalInfoRow(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(text = label, fontFamily = OutfitFontFamily, fontSize = 10.sp, color = GuddiTextMuted)
        Text(text = value, fontFamily = OutfitFontFamily, fontSize = 12.sp, color = Color.White)
    }
}
