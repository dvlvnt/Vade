package com.dvlvnt.vade.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.graphics.vector.ImageVector

fun catIcon(id: String): ImageVector = when (id) {
    "elektrik" -> Icons.Rounded.Bolt
    "su" -> Icons.Rounded.WaterDrop
    "dogalgaz" -> Icons.Rounded.LocalFireDepartment
    "internet" -> Icons.Rounded.Wifi
    "telefon" -> Icons.Rounded.PhoneIphone
    "kira" -> Icons.Rounded.Home
    "aidat" -> Icons.Rounded.Apartment
    "kart" -> Icons.Rounded.CreditCard
    "kredi" -> Icons.Rounded.AccountBalance
    "sigorta" -> Icons.Rounded.Shield
    "vergi" -> Icons.Rounded.Gavel
    "abonelik" -> Icons.Rounded.Subscriptions
    else -> Icons.Rounded.Receipt
}
