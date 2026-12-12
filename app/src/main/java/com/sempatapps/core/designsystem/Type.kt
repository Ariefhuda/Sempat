package com.sempatapps.core.designsystem

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.sempatapps.R

val Sora = FontFamily(
    Font(R.font.sora_extrabold, FontWeight.ExtraBold),
)

val Figtree = FontFamily(
    Font(R.font.figtree_regular, FontWeight.Normal),
    Font(R.font.figtree_bold, FontWeight.Bold),
)

// Nama style mengikuti Figma. Warna default bisa ditimpa: Text(style = Heading1, color = Primary)

/** Figma "Heading 1": Sora ExtraBold 28. */
val Heading1 = TextStyle(
    fontFamily = Sora,
    fontWeight = FontWeight.ExtraBold,
    fontSize = 28.sp,
    lineHeight = 36.sp,
    color = Ink,
)

/** Figma "Heading 2": Sora ExtraBold 24. */
val Heading2 = TextStyle(
    fontFamily = Sora,
    fontWeight = FontWeight.ExtraBold,
    fontSize = 24.sp,
    lineHeight = 32.sp,
    color = Heading,
)

/** Figma "Label/Button": Figtree Bold 16. Juga dipakai untuk teks pendukung tebal. */
val BodyBold = TextStyle(
    fontFamily = Figtree,
    fontWeight = FontWeight.Bold,
    fontSize = 16.sp,
    lineHeight = 24.sp,
    color = Muted,
)

/** Figtree Regular 15: teks paling kecil di app. Jangan pakai ukuran di bawah ini. */
val Caption = TextStyle(
    fontFamily = Figtree,
    fontWeight = FontWeight.Normal,
    fontSize = 15.sp,
    lineHeight = 22.sp,
    color = Muted,
)

/** Figma "Heading 3": Figtree Bold 20. */
val Heading3 = TextStyle(
    fontFamily = Figtree,
    fontWeight = FontWeight.Bold,
    fontSize = 20.sp,
    lineHeight = 28.sp,
    color = Ink,
)

/** Figma "Title": Figtree Bold 18. */
val Title = TextStyle(
    fontFamily = Figtree,
    fontWeight = FontWeight.Bold,
    fontSize = 18.sp,
    lineHeight = 26.sp,
    color = Ink,
)

/** Teks isi: Figtree Regular 16. */
val Body = TextStyle(
    fontFamily = Figtree,
    fontWeight = FontWeight.Normal,
    fontSize = 16.sp,
    lineHeight = 24.sp,
    color = Ink,
)
