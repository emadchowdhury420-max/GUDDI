package com.example.auth

import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBlack
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiBorderRed
import com.example.ui.theme.GuddiRedDark
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiSurfaceVariant
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily

/**
 * Non-blocking Gmail Login & Sign Up modal popup displayed on HomeScreen appearance
 * or whenever an unauthenticated user taps Play / Watch / My GUDDI.
 */
@Composable
fun GmailAuthPopupDialog(
    viewModel: AuthViewModel,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val focusManager = LocalFocusManager.current

    var showTermsModal by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF1A1014),
                                GuddiSurface,
                                GuddiBlack
                            )
                        )
                    )
                    .border(1.dp, GuddiBorderRed, RoundedCornerShape(22.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 18.dp)
                    .testTag("gmail_auth_popup_dialog"),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Row: Brand Pill + Visible Close (X) Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(GuddiRedDark.copy(alpha = 0.5f))
                            .border(1.dp, GuddiBorderRed, RoundedCornerShape(20.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.guddi_logo_mark),
                            contentDescription = "GUDDI Mark",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "GMAIL ACCOUNT",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 12.sp,
                            letterSpacing = 1.sp,
                            color = Color.White
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(GuddiSurfaceVariant)
                            .border(1.dp, GuddiBorder, CircleShape)
                            .testTag("auth_popup_close_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Login Popup",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Official GUDDI Logo
                Image(
                    painter = painterResource(id = R.drawable.guddi_logo_full),
                    contentDescription = "GUDDI Logo",
                    modifier = Modifier
                        .fillMaxWidth(0.46f)
                        .height(72.dp)
                        .testTag("auth_logo_image"),
                    contentScale = ContentScale.Fit
                )

                Text(
                    text = if (state.authMode == AuthMode.GMAIL_SIGN_IN) {
                        "SIGN IN TO WATCH & SYNC"
                    } else {
                        "CREATE YOUR GUDDI ACCOUNT"
                    },
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 22.sp,
                    letterSpacing = 1.2.sp,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Contextual Trigger Reason or Subtitle
                val subtitleText = state.authPromptReason ?: if (state.authMode == AuthMode.GMAIL_SIGN_IN) {
                    "Browse freely anytime. Sign in with Gmail to stream movies, series, and access My GUDDI."
                } else {
                    "Register instantly with your Google (Gmail) account. Free access to all GUDDI entertainment."
                }

                if (state.authPromptReason != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(GuddiRedPrimary.copy(alpha = 0.14f))
                            .border(1.dp, GuddiBorderRed, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Authentication Required",
                            tint = GuddiRedPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = subtitleText,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Text(
                        text = subtitleText,
                        fontFamily = OutfitFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = GuddiTextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Mode Switcher: Sign In vs Sign Up (Gmail Only)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(GuddiBlack)
                        .border(1.dp, GuddiBorder, RoundedCornerShape(14.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    val isSignIn = state.authMode == AuthMode.GMAIL_SIGN_IN
                    val isSignUp = state.authMode == AuthMode.GMAIL_SIGN_UP

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSignIn) GuddiRedPrimary else Color.Transparent)
                            .clickable { viewModel.setAuthMode(AuthMode.GMAIL_SIGN_IN) }
                            .testTag("tab_signin"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "SIGN IN",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 15.sp,
                            letterSpacing = 0.8.sp,
                            color = if (isSignIn) Color.White else GuddiTextMuted
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSignUp) GuddiRedPrimary else Color.Transparent)
                            .clickable { viewModel.setAuthMode(AuthMode.GMAIL_SIGN_UP) }
                            .testTag("tab_register"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "SIGN UP",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 15.sp,
                            letterSpacing = 0.8.sp,
                            color = if (isSignUp) Color.White else GuddiTextMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Status Alerts
                if (state.errorMessage != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF330C10))
                            .border(1.dp, GuddiRedPrimary, RoundedCornerShape(10.dp))
                            .padding(12.dp)
                            .testTag("auth_error_banner"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Error,
                            contentDescription = "Error",
                            tint = Color(0xFFFF5252),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = state.errorMessage.orEmpty(),
                            fontFamily = OutfitFontFamily,
                            fontSize = 12.sp,
                            color = Color(0xFFFFCDD2)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                if (state.successMessage != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF0F2E1E))
                            .border(1.dp, Color(0xFF00E676), RoundedCornerShape(10.dp))
                            .padding(12.dp)
                            .testTag("auth_success_banner"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Success",
                            tint = Color(0xFF00E676),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = state.successMessage.orEmpty(),
                            fontFamily = OutfitFontFamily,
                            fontSize = 12.sp,
                            color = Color(0xFFC8E6C9)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                // Sign Up Extra Optional Fields (Name + Referral Code)
                if (state.authMode == AuthMode.GMAIL_SIGN_UP) {
                    OutlinedTextField(
                        value = state.fullName,
                        onValueChange = { viewModel.updateFullName(it) },
                        label = { Text("Display Name (Optional)", fontFamily = OutfitFontFamily) },
                        placeholder = { Text("Uses Gmail name if blank", fontFamily = OutfitFontFamily) },
                        leadingIcon = {
                            Icon(Icons.Default.Person, contentDescription = "Display Name", tint = GuddiRedPrimary)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = GuddiSurfaceVariant,
                            unfocusedContainerColor = GuddiBlack,
                            focusedBorderColor = GuddiRedPrimary,
                            unfocusedBorderColor = GuddiBorder,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_name_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = state.referralCode,
                        onValueChange = { viewModel.updateReferralCode(it) },
                        label = { Text("Referral Code (Optional)", fontFamily = OutfitFontFamily) },
                        placeholder = { Text("e.g. GUDDI7A2K9", fontFamily = OutfitFontFamily) },
                        leadingIcon = {
                            Icon(Icons.Default.CardGiftcard, contentDescription = "Referral Code", tint = GuddiRedPrimary)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = GuddiSurfaceVariant,
                            unfocusedContainerColor = GuddiBlack,
                            focusedBorderColor = GuddiRedPrimary,
                            unfocusedBorderColor = GuddiBorder,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_referral_code_input")
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                }

                // Terms & Privacy Checkbox
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Checkbox(
                        checked = state.agreedToTerms,
                        onCheckedChange = { viewModel.toggleTerms(it) },
                        colors = CheckboxDefaults.colors(
                            checkedColor = GuddiRedPrimary,
                            uncheckedColor = GuddiTextMuted
                        ),
                        modifier = Modifier.testTag("auth_terms_checkbox")
                    )
                    Text(
                        text = "I agree to GUDDI ",
                        fontFamily = OutfitFontFamily,
                        fontSize = 12.sp,
                        color = GuddiTextSecondary
                    )
                    Text(
                        text = "Terms & Privacy Policy",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = GuddiRedPrimary,
                        modifier = Modifier
                            .clickable { showTermsModal = true }
                            .testTag("auth_terms_link")
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Official Google Sign-In / Sign-Up Branded Button
                Button(
                    onClick = {
                        focusManager.clearFocus()
                        if (activity != null) {
                            viewModel.signInWithGoogle(activity)
                        }
                    },
                    enabled = !state.isLoading && activity != null,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Color(0xFFE0E0E0)),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF1F1F1F),
                        disabledContainerColor = Color(0xFFE0E0E0),
                        disabledContentColor = Color(0xFF666666)
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag(
                            if (state.authMode == AuthMode.GMAIL_SIGN_IN) {
                                "auth_google_signin_btn"
                            } else {
                                "auth_google_signup_btn"
                            }
                        )
                ) {
                    if (state.isLoading) {
                        CircularProgressIndicator(
                            color = GuddiRedPrimary,
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Connecting Google Account...",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = Color(0xFF1F1F1F)
                        )
                    } else {
                        Image(
                            painter = painterResource(id = R.drawable.ic_google_g_logo),
                            contentDescription = "Google",
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = if (state.authMode == AuthMode.GMAIL_SIGN_IN) {
                                "Continue with Google"
                            } else {
                                "Sign up with Google"
                            },
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            color = Color(0xFF1F1F1F)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Helper Mode Switch Link
                TextButton(
                    onClick = {
                        viewModel.setAuthMode(
                            if (state.authMode == AuthMode.GMAIL_SIGN_IN) {
                                AuthMode.GMAIL_SIGN_UP
                            } else {
                                AuthMode.GMAIL_SIGN_IN
                            }
                        )
                    },
                    modifier = Modifier.testTag("auth_mode_switch_link")
                ) {
                    Text(
                        text = if (state.authMode == AuthMode.GMAIL_SIGN_IN) {
                            "New to GUDDI? Create an account with Gmail"
                        } else {
                            "Already have an account? Sign in with Gmail"
                        },
                        fontFamily = OutfitFontFamily,
                        fontSize = 12.sp,
                        color = GuddiTextSecondary
                    )
                }

                HorizontalDivider(color = GuddiBorder, modifier = Modifier.padding(vertical = 4.dp))

                // Clear Browse Without Login Option
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("auth_continue_guest_btn")
                ) {
                    Text(
                        text = "BROWSE GUDDI WITHOUT SIGNING IN",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 14.sp,
                        letterSpacing = 0.8.sp,
                        color = GuddiTextMuted
                    )
                }

                Text(
                    text = "Secured by Google Credential Manager & Firebase Authentication",
                    fontFamily = OutfitFontFamily,
                    fontSize = 10.sp,
                    color = GuddiTextMuted,
                    textAlign = TextAlign.Center
                )
            }
        }

        if (showTermsModal) {
            TermsAndPrivacyModal(onDismiss = { showTermsModal = false })
        }
    }
}
