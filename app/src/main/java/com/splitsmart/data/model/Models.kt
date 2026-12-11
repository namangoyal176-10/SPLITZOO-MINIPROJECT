package com.splitsmart.data.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
data class Transaction(
    val id: Long = System.currentTimeMillis(),
    val type: TransactionType,   // CR or DB
    val amount: Double,
    val description: String,
    val method: PaymentMethod,
    val upiId: String = "",
    val timestamp: String = ""
) : Parcelable

enum class TransactionType { CR, DB }

enum class PaymentMethod { GPAY, PHONEPE, PAYTM, BHIM, UPI, QR, CARD, NETBANKING, WALLET }

@Parcelize
data class Place(
    val name: String,
    val category: String,
    val distance: String,
    val rating: Double,
    val status: String,
    val emoji: String,
    val badgeType: BadgeType
) : Parcelable

enum class BadgeType { RESTAURANT, HOTEL, MONUMENT, MALL, LANDMARK }

data class CurrencyRate(
    val code: String,
    val rate: Double
)

data class ExchangeRateResponse(
    val result: String,
    val rates: Map<String, Double>
)
