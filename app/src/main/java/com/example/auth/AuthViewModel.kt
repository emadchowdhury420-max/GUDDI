package com.example.auth

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.model.UserProfile
import com.example.referral.PendingReferralStore
import com.example.referral.ReferralAttributionResult
import com.example.referral.ReferralCodeGenerator
import com.example.referral.ReferralRepository
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthUiState(
    val authMode: AuthMode = AuthMode.GMAIL_SIGN_IN,
    val fullName: String = "",
    val referralCode: String = "",
    val referralStatusBanner: String? = null,
    val agreedToTerms: Boolean = true,
    val isLoading: Boolean = false,
    val isProfileLoading: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val isAuthenticated: Boolean = false,
    val currentUserUid: String? = null,
    val currentUserEmail: String? = null,
    val currentUserProfile: UserProfile? = null,
    val showAuthPopup: Boolean = false,
    val hasShownStartupPopup: Boolean = false,
    val authPromptReason: String? = null,
    val pendingAuthAction: PendingAuthAction? = null
)

class AuthViewModel(
    private val repository: AuthRepository,
    private val referralRepository: ReferralRepository? = null,
    private val pendingReferralStore: PendingReferralStore? = null
) : ViewModel() {

    private val initialUser = repository.currentUser

    private val _uiState = MutableStateFlow(
        AuthUiState(
            referralCode = pendingReferralStore?.getPendingCode().orEmpty(),
            isAuthenticated = initialUser != null,
            currentUserUid = initialUser?.uid,
            currentUserEmail = initialUser?.email,
            isProfileLoading = initialUser != null
        )
    )
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private var activeProfileUid: String? = null
    private var hasAttemptedSilentSignIn = false
    private var inFlightSignInCount = 0

    init {
        observeAuthState()
    }

    private fun observeAuthState() {
        viewModelScope.launch {
            repository.authStateFlow().collect { user ->
                if (inFlightSignInCount > 0) {
                    // Explicit sign-in callback delivers exact isNewUser metadata and triggers profile load
                    return@collect
                }
                if (user != null) {
                    onFirebaseUserAuthenticated(user, isNewAuthUser = false)
                } else {
                    activeProfileUid = null
                    _uiState.update {
                        it.copy(
                            isAuthenticated = false,
                            currentUserUid = null,
                            currentUserEmail = null,
                            isProfileLoading = false,
                            currentUserProfile = null
                        )
                    }
                }
            }
        }
    }

    /**
     * Automatically triggers the Gmail Login / Sign Up popup when HomeScreen first appears
     * for an unauthenticated user. Does not block browsing if dismissed.
     */
    fun onHomeScreenAppeared() {
        _uiState.update { state ->
            if (state.isAuthenticated || state.hasShownStartupPopup) {
                state
            } else {
                state.copy(
                    showAuthPopup = true,
                    hasShownStartupPopup = true,
                    authPromptReason = null,
                    errorMessage = null
                )
            }
        }
    }

    /**
     * Attempts silent Credential Manager Google sign-in once using Activity context when available.
     */
    fun attemptSilentAutoSignIn(activity: Activity? = null) {
        if (repository.currentUser != null || hasAttemptedSilentSignIn || inFlightSignInCount > 0) return
        hasAttemptedSilentSignIn = true
        viewModelScope.launch {
            inFlightSignInCount++
            try {
                val result = if (activity != null) {
                    repository.attemptSilentGoogleSignIn(activity)
                } else {
                    repository.attemptSilentGoogleSignIn()
                }
                val signInResult = result.getOrNull()
                if (signInResult != null) {
                    onFirebaseUserAuthenticated(signInResult.user, isNewAuthUser = signInResult.isNewUser)
                }
            } finally {
                inFlightSignInCount = (inFlightSignInCount - 1).coerceAtLeast(0)
            }
        }
    }

    fun openAuthPopup(
        mode: AuthMode = AuthMode.GMAIL_SIGN_IN,
        reason: String? = null
    ) {
        _uiState.update {
            it.copy(
                showAuthPopup = true,
                authMode = mode,
                authPromptReason = reason,
                errorMessage = null,
                successMessage = null
            )
        }
    }

    fun requestAuthForAction(
        action: PendingAuthAction,
        reason: String,
        preferredMode: AuthMode = AuthMode.GMAIL_SIGN_IN
    ) {
        _uiState.update {
            it.copy(
                pendingAuthAction = action,
                authPromptReason = reason,
                showAuthPopup = true,
                authMode = preferredMode,
                errorMessage = null,
                successMessage = null
            )
        }
    }

    fun dismissAuthPopup() {
        _uiState.update {
            it.copy(
                showAuthPopup = false,
                pendingAuthAction = null,
                authPromptReason = null,
                errorMessage = null,
                isLoading = false
            )
        }
    }

    fun consumePendingAction(): PendingAuthAction? {
        val action = _uiState.value.pendingAuthAction
        if (action != null) {
            _uiState.update { it.copy(pendingAuthAction = null, authPromptReason = null) }
        }
        return action
    }

    private fun onFirebaseUserAuthenticated(
        user: FirebaseUser,
        isNewAuthUser: Boolean
    ) {
        val immediateFallback = UserProfile(
            id = user.uid,
            userId = user.uid,
            phoneNumber = "",
            email = user.email,
            displayName = user.displayName?.takeIf { it.isNotBlank() }
                ?: _uiState.value.fullName.takeIf { it.isNotBlank() }
                ?: user.email?.substringBefore("@")
                ?: "GUDDI Streamer",
            countryCode = "+880",
            isPhoneVerified = false,
            agreedToTerms = true
        )

        _uiState.update {
            it.copy(
                isAuthenticated = true,
                currentUserUid = user.uid,
                currentUserEmail = user.email,
                isLoading = false,
                showAuthPopup = false,
                errorMessage = null,
                isProfileLoading = activeProfileUid != user.uid,
                currentUserProfile = it.currentUserProfile?.takeIf { p -> p.userId == user.uid } ?: immediateFallback
            )
        }

        if (activeProfileUid == user.uid) return
        activeProfileUid = user.uid

        viewModelScope.launch {
            val result = repository.loadOrCreateUserProfile(
                user = user,
                fallbackName = _uiState.value.fullName
            )
            val profile = result.profile

            referralRepository?.ensureUserReferralCode(user.uid)

            val pendingCode = _uiState.value.referralCode.ifBlank {
                pendingReferralStore?.getPendingCode().orEmpty()
            }
            var referralNotice: String? = null
            val isFirstRegistration = result.isNewlyCreated || isNewAuthUser
            if (isFirstRegistration && pendingCode.isNotBlank() && referralRepository != null) {
                val contact = profile.email?.takeIf { it.isNotBlank() } ?: user.uid
                when (val attr = referralRepository.attributeNewUserWithReferral(
                    referredUserId = user.uid,
                    referredDisplayName = profile.displayName,
                    referredContact = contact,
                    rawCodeOrLink = pendingCode
                )) {
                    is ReferralAttributionResult.Applied -> {
                        pendingReferralStore?.clearPendingCode()
                        referralNotice = "Referral ${attr.code} applied (Pending qualification)."
                    }
                    is ReferralAttributionResult.Rejected -> {
                        pendingReferralStore?.clearPendingCode()
                        referralNotice = attr.reason
                    }
                    ReferralAttributionResult.NoCodeProvided -> Unit
                }
            } else if (!isFirstRegistration && pendingCode.isNotBlank()) {
                pendingReferralStore?.clearPendingCode()
            }

            referralRepository?.recordDailyLoginActivity(user.uid)

            if (repository.currentUser?.uid == user.uid) {
                _uiState.update {
                    it.copy(
                        isAuthenticated = true,
                        currentUserUid = user.uid,
                        currentUserEmail = user.email,
                        isProfileLoading = false,
                        currentUserProfile = profile,
                        referralStatusBanner = referralNotice,
                        successMessage = if (isFirstRegistration) {
                            "Welcome to GUDDI! Your Gmail account is registered."
                        } else {
                            "Signed in with Gmail (${profile.email ?: profile.displayName})."
                        }
                    )
                }
            }
        }
    }

    fun setAuthMode(mode: AuthMode) {
        _uiState.update {
            it.copy(
                authMode = mode,
                errorMessage = null,
                successMessage = null
            )
        }
    }

    fun updateFullName(name: String) {
        _uiState.update { it.copy(fullName = name.take(100), errorMessage = null) }
    }

    fun updateReferralCode(code: String) {
        val cleaned = ReferralCodeGenerator.normalizeCode(code).take(32)
        _uiState.update { it.copy(referralCode = cleaned, errorMessage = null) }
    }

    fun applyPendingDeepLinkCode(rawCodeOrUri: String?) {
        val extracted = ReferralCodeGenerator.extractCodeFromDeepLink(rawCodeOrUri)
            ?: ReferralCodeGenerator.normalizeCode(rawCodeOrUri).takeIf { ReferralCodeGenerator.isValidCodeFormat(it) }
        if (!extracted.isNullOrBlank()) {
            pendingReferralStore?.savePendingCode(extracted)
            _uiState.update {
                it.copy(
                    referralCode = extracted,
                    authMode = AuthMode.GMAIL_SIGN_UP,
                    showAuthPopup = if (!it.isAuthenticated) true else it.showAuthPopup,
                    successMessage = "Referral code $extracted detected! Sign up with Gmail to link it."
                )
            }
        }
    }

    fun toggleTerms(agreed: Boolean) {
        _uiState.update { it.copy(agreedToTerms = agreed, errorMessage = null) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, successMessage = null, referralStatusBanner = null) }
    }

    /**
     * Unified Gmail / Google Sign-In & Sign-Up entry point via Credential Manager.
     * Supports both existing user login and first-time account registration.
     */
    fun signInWithGoogle(activity: Activity) {
        if (!_uiState.value.agreedToTerms) {
            _uiState.update {
                it.copy(errorMessage = "Please agree to the Terms of Service & Privacy Policy before continuing.")
            }
            return
        }

        _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
        viewModelScope.launch {
            inFlightSignInCount++
            try {
                val result = repository.signInWithGoogleInteractive(activity)
                result.onSuccess { signInResult ->
                    onFirebaseUserAuthenticated(signInResult.user, isNewAuthUser = signInResult.isNewUser)
                }.onFailure { error ->
                    if (error is GoogleSignInCancelledException) {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = "Google Sign-In was cancelled. Please select a Google account to continue."
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = error.localizedMessage ?: "Google Sign-In failed. Please try again."
                            )
                        }
                    }
                }
            } finally {
                inFlightSignInCount = (inFlightSignInCount - 1).coerceAtLeast(0)
            }
        }
    }

    fun refreshProfile() {
        val user = repository.currentUser ?: return
        viewModelScope.launch {
            val loaded = repository.loadOrCreateUserProfile(
                user = user,
                fallbackName = _uiState.value.fullName
            )
            _uiState.update { it.copy(currentUserProfile = loaded.profile, isProfileLoading = false) }
        }
    }

    fun signOut() {
        activeProfileUid = null
        hasAttemptedSilentSignIn = true
        viewModelScope.launch {
            repository.signOut()
            _uiState.update {
                AuthUiState(
                    isAuthenticated = false,
                    currentUserUid = null,
                    currentUserEmail = null,
                    currentUserProfile = null,
                    authMode = AuthMode.GMAIL_SIGN_IN,
                    hasShownStartupPopup = true,
                    showAuthPopup = false,
                    pendingAuthAction = null
                )
            }
        }
    }
}
