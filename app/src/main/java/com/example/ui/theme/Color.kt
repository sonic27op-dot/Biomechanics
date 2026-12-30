package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import com.example.data.MuscleStateType

// Core Black / Ivory / Gold Atlas Palette
val VoidBlack = Color(0xFF000000)
val SheetObsidian = Color(0xFF0E0D0A)
val CardEspresso = Color(0xFF1A160E)
val CardBorderGold = Color(0xFF5C4B28)
val CardHighlightBg = Color(0xFF241E13)

val IvoryPrimary = Color(0xFFF7F3EA)
val IvoryMuted = Color(0xFFB8B0A0)
val IvorySubtle = Color(0xFF8A8273)

val BurnishedGold = Color(0xFFD9AF52)
val GoldSoft = Color(0xFF9C7D3A)
val GoldGlow = Color(0xFFEAC873)

// Clinical & Biomechanical State Colors
val StateActive = Color(0xFFD44D3E)
val StateSelected = Color(0xFFFF6E5A)
val StateLengthening = Color(0xFF8D857C)
val StateWeak = Color(0xFF698CB2)
val StateTension = Color(0xFFE08A3C)
val StateCompression = Color(0xFFB82E2E)
val TealGhost = Color(0xFF4ECDC4)

val PillBorderCoral = Color(0xFF7A3E36)
val AuditCheckGreen = Color(0xFF6BBF7A)

fun MuscleStateType.uiColor(): Color = when (this) {
    MuscleStateType.CONTRACTING -> StateActive
    MuscleStateType.LENGTHENING -> StateLengthening
    MuscleStateType.WEAK -> StateWeak
    MuscleStateType.UNDER_TENSION -> StateTension
    MuscleStateType.UNDER_COMPRESSION -> StateCompression
}
