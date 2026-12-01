package com.sempatapps.presentation.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import kotlinx.coroutines.launch
import com.sempatapps.R
import com.sempatapps.core.designsystem.*
import com.sempatapps.data.repository.DummyHomeRepository
import com.sempatapps.data.repository.HomeRepository
import com.sempatapps.domain.model.*
import com.sempatapps.presentation.donation.DonationFlowScreen

// Layar dan pop-up beranda donatur yang dipakai DonaturApp (navigation/DonaturNavGraph.kt).

@Composable
internal fun NoticesPage(data: HomeData, onBack: () -> Unit, onRead: (String) -> Unit) {
    var expandedId by rememberSaveable { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp)) {
        PageTitle("Notifikasi", onBack)
        Spacer(Modifier.height(18.dp))
        data.notices.groupBy { it.day }.forEach { (day, notices) ->
            Text(day, color = Muted, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            notices.forEach { notice ->
                NoticeCard(notice, expanded = expandedId == notice.id) {
                    expandedId = if (expandedId == notice.id) null else notice.id
                    onRead(notice.id)
                }
                Spacer(Modifier.height(10.dp))
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun NoticeCard(notice: HomeNotice, expanded: Boolean, onClick: () -> Unit) {
    val iconRes = when (notice.iconName) {
        "picked_up" -> R.drawable.ic_notif_picked_up
        "donated" -> R.drawable.ic_notif_donated
        else -> null
    }
    Surface(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (notice.isRead) FieldBorder else Primary),
        color = Canvas,
        shadowElevation = 2.dp
    ) {
        Row(Modifier.padding(horizontal = 18.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
            if (iconRes != null) {
                Image(
                    painter = painterResource(iconRes),
                    contentDescription = notice.title,
                    modifier = Modifier.size(width = 61.dp, height = 67.dp),
                    contentScale = ContentScale.Fit
                )
            } else {
                Text("♡", color = Teal, fontSize = 31.sp)
            }
            Spacer(Modifier.width(20.dp))
            Column(Modifier.weight(1f)) {
                Text(notice.title, color = PrimaryDark, fontFamily = Figtree, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.height(2.dp))
                val formattedBody = buildAnnotatedString {
                    val hl = notice.highlightText
                    val idx = if (hl.isNotEmpty()) notice.message.indexOf(hl) else -1
                    if (idx >= 0) {
                        append(notice.message.substring(0, idx))
                        withStyle(SpanStyle(color = Primary, fontWeight = FontWeight.Medium)) {
                            append(hl)
                        }
                        append(notice.message.substring(idx + hl.length))
                    } else {
                        append(notice.message)
                    }
                }
                Text(
                    text = formattedBody,
                    color = Ink,
                    fontFamily = Figtree,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    maxLines = if (expanded || iconRes != null) Int.MAX_VALUE else 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun DonationDialog(donation: Donation, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.padding(18.dp)) {
                DonationThumbnail(
                    donation = donation,
                    modifier = Modifier.fillMaxWidth().height(168.dp).clip(RoundedCornerShape(12.dp))
                )
                Spacer(Modifier.height(13.dp))
                Text(donation.name, fontWeight = FontWeight.Bold, fontSize = 21.sp)
                Text("${donation.category} · ${donation.quantity}", color = Muted)
                Spacer(Modifier.height(9.dp))
                Text("Gratis · Ambil sendiri", color = DarkTeal, fontWeight = FontWeight.Bold)
                Text("Lokasi: ${donation.pickupAddress}", color = Ink, fontSize = 13.sp)
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("Tutup", color = DarkTeal) }
            }
        }
    }
}
