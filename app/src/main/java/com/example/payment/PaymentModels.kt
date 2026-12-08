package com.example.payment

import androidx.annotation.Keep
import com.google.firebase.Timestamp

enum class PaymentMethodType(
    val key: String,
    val title: String,
    val transactionTypeLabel: String,
    val isMerchantPayment: Boolean
) {
    BKASH_PAYMENT(
        key = "bKash",
        title = "bKash Payment",
        transactionTypeLabel = "Payment (Merchant Payment Only)",
        isMerchantPayment = true
    ),
    NAGAD_SEND_MONEY(
        key = "Nagad",
        title = "Nagad Send Money",
        transactionTypeLabel = "Send Money (Personal Recipient Only)",
        isMerchantPayment = false
    );

    companion object {
        fun fromKey(raw: String?): PaymentMethodType {
            return when {
                raw?.contains("nagad", ignoreCase = true) == true -> NAGAD_SEND_MONEY
                else -> BKASH_PAYMENT
            }
        }
    }
}

@Keep
data class PaymentSettingsConfig(
    val configId: String = "global_config",
    val bkashMerchantNumber: String = "",
    val bkashMerchantName: String = "GUDDI",
    val nagadRecipientNumber: String = "+8801817921821",
    val nagadRecipientAccountName: String = "GUDDI",
    val updatedBy: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)
