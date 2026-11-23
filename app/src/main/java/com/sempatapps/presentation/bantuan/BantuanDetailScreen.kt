package com.sempatapps.presentation.bantuan

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sempatapps.R
import com.sempatapps.core.designsystem.Body
import com.sempatapps.core.designsystem.BodyBold
import com.sempatapps.core.designsystem.Canvas
import com.sempatapps.core.designsystem.Caption
import com.sempatapps.core.designsystem.DarkTeal
import com.sempatapps.core.designsystem.FieldBorder
import com.sempatapps.core.designsystem.Figtree
import com.sempatapps.core.designsystem.Heading3
import com.sempatapps.core.designsystem.IndicatorInactive
import com.sempatapps.core.designsystem.InfoText
import com.sempatapps.core.designsystem.Ink
import com.sempatapps.core.designsystem.Muted
import com.sempatapps.core.designsystem.Orange
import com.sempatapps.core.designsystem.PaleTeal
import com.sempatapps.core.designsystem.Primary
import com.sempatapps.core.designsystem.PrimaryDark
import com.sempatapps.core.designsystem.PrimaryDarker
import com.sempatapps.core.designsystem.PrimaryLightActive
import com.sempatapps.core.designsystem.PrimaryLightHover
import com.sempatapps.core.designsystem.SecondaryDark
import com.sempatapps.core.designsystem.SecondaryLight
import com.sempatapps.core.designsystem.Teal
import com.sempatapps.core.designsystem.Title
import com.sempatapps.core.designsystem.component.BackButton
import com.sempatapps.core.designsystem.component.LokasiDefault
import com.sempatapps.core.designsystem.component.PetaOsm
import com.sempatapps.core.designsystem.component.PrimaryButton
import com.sempatapps.core.designsystem.component.SempatDialog
import com.sempatapps.data.repository.DummyBantuanRepository
import com.sempatapps.domain.model.BantuanPenerima
import com.sempatapps.domain.model.StatusBantuan
import org.osmdroid.util.GeoPoint

@Composable
fun BantuanDetailScreen(
    bantuanId: String,
    viewModel: BantuanViewModel = viewModel(),
    onBackClick: () -> Unit,
    onChatClick: (BantuanPenerima) -> Unit = {
        // TODO Milestone 4: buka BantuanChatScreen
    },
    onCallClick: (BantuanPenerima) -> Unit = {
        // TODO Milestone 4: buka layar panggilan suara
    },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val bantuan = uiState.semuaBantuan.firstOrNull { it.id == bantuanId }

    var showConfirmDialog by remember { mutableStateOf(false) }
    var showSuccessDialog by remember { mutableStateOf(false) }

    if (bantuan == null) {
        BantuanNotFoundContent(onBackClick = onBackClick)
        return
    }

    BantuanDetailContent(
        bantuan = bantuan,
        onBackClick = onBackClick,
        onChatClick = { onChatClick(bantuan) },
        onCallClick = { onCallClick(bantuan) },
        onKonfirmasiClick = { showConfirmDialog = true },
    )

    if (showConfirmDialog) {
        SempatDialog(
            illustrationRes = R.drawable.ilustrasi_konfirmasi_data,
            title = "Konfirmasi Pangan Diterima?",
            message = "Pastikan kamu sudah menerima ${bantuan.namaPangan} dari ${bantuan.namaDonatur} dalam kondisi baik.",
            primaryText = "Ya, Diterima",
            onPrimary = {
                showConfirmDialog = false
                viewModel.konfirmasiDiterima(bantuan.id)
                showSuccessDialog = true
            },
            secondaryText = "Batal",
            onSecondary = { showConfirmDialog = false },
            onDismiss = { showConfirmDialog = false },
        )
    }

    if (showSuccessDialog) {
        SempatDialog(
            illustrationRes = R.drawable.ilustrasi_berhasil,
            title = "Bantuan Diterima!",
            message = "Terima kasih telah mengonfirmasi. Status bantuan kini berubah menjadi Selesai.",
            primaryText = "Selesai",
            onPrimary = { showSuccessDialog = false },
            onDismiss = { showSuccessDialog = false },
        )
    }
}

@Composable
internal fun BantuanDetailContent(
    bantuan: BantuanPenerima,
    onBackClick: () -> Unit,
    onChatClick: () -> Unit,
    onCallClick: () -> Unit,
    onKonfirmasiClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Canvas)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            BantuanMapHeader(
                bantuan = bantuan,
                onBackClick = onBackClick,
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                StatusProgressCard(bantuan = bantuan)
                DetailPanganCard(bantuan = bantuan)
                InfoDonaturCard(
                    bantuan = bantuan,
                    onChatClick = onChatClick,
                    onCallClick = onCallClick,
                )
            }
        }

        BantuanBottomActionBar(
            status = bantuan.status,
            onKonfirmasiClick = onKonfirmasiClick,
        )
    }
}

@Composable
private fun BantuanMapHeader(
    bantuan: BantuanPenerima,
    onBackClick: () -> Unit,
) {
    val inPreview = LocalInspectionMode.current

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(250.dp)
            .background(PaleTeal)
    ) {
        if (inPreview) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PrimaryLightHover),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Pratinjau Peta Lokasi Pengambilan",
                    style = Caption,
                    color = PrimaryDark,
                )
            }
        } else {
            PetaOsm(
                pusat = lokasiBantuan(bantuan.id),
                zoom = 16.0,
                bisaDigeser = false,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Image(
            painter = painterResource(R.drawable.ic_location_pin),
            contentDescription = "Titik pengambilan",
            modifier = Modifier
                .align(Alignment.Center)
                .padding(bottom = 24.dp)
                .size(40.dp),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BackButton(onBackClick = onBackClick)

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Orange,
                shadowElevation = 3.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = bantuan.jarak,
                        fontFamily = Figtree,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = Color.White,
                    )
                }
            }
        }

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            shape = RoundedCornerShape(14.dp),
            color = Color.White,
            shadowElevation = 4.dp,
            border = BorderStroke(1.dp, FieldBorder),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(PaleTeal),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = DarkTeal,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Lokasi Pengambilan",
                        fontFamily = Figtree,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = DarkTeal,
                    )
                    Text(
                        text = bantuan.alamatPengambilan,
                        style = Caption,
                        color = Ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusProgressCard(bantuan: BantuanPenerima) {
    val steps = listOf(
        StatusBantuan.DISIAPKAN,
        StatusBantuan.SIAP_DIAMBIL,
        StatusBantuan.SELESAI,
    )
    val activeIndex = steps.indexOf(bantuan.status).coerceAtLeast(0)

    val keterangan = when (bantuan.status) {
        StatusBantuan.DISIAPKAN -> "Donatur sedang menyiapkan dan mengemas panganmu. Mohon tunggu hingga status siap diambil."
        StatusBantuan.SIAP_DIAMBIL -> "Pangan sudah siap diambil di lokasi donatur sebelum ${bantuan.batasPengambilan}."
        StatusBantuan.SELESAI -> "Bantuan pangan telah diterima pada ${bantuan.tanggalDiterima ?: bantuan.tanggalPengajuan}."
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, PrimaryLightHover),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Status Bantuan",
                    style = Title,
                    fontSize = 16.sp,
                    color = Ink,
                )
                DetailStatusBadge(status = bantuan.status)
            }

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                steps.forEachIndexed { index, step ->
                    val reached = index <= activeIndex
                    val completed = index < activeIndex || bantuan.status == StatusBantuan.SELESAI

                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(if (reached) Teal else Color.White)
                            .border(
                                width = 2.dp,
                                color = if (reached) Teal else IndicatorInactive,
                                shape = CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (completed) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = step.label,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                        } else if (reached) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                            )
                        }
                    }

                    if (index < steps.lastIndex) {
                        val lineReached = index < activeIndex
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .background(if (lineReached) Teal else IndicatorInactive)
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                steps.forEachIndexed { index, step ->
                    val reached = index <= activeIndex
                    val alignment = when (index) {
                        0 -> TextAlign.Start
                        steps.lastIndex -> TextAlign.End
                        else -> TextAlign.Center
                    }
                    Text(
                        text = step.label,
                        modifier = Modifier.weight(1f),
                        textAlign = alignment,
                        fontFamily = Figtree,
                        fontWeight = if (reached) FontWeight.Bold else FontWeight.Normal,
                        fontSize = 11.sp,
                        color = if (reached) PrimaryDark else Muted,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = if (bantuan.status == StatusBantuan.SIAP_DIAMBIL) SecondaryLight else PaleTeal,
            ) {
                Text(
                    text = keterangan,
                    modifier = Modifier.padding(12.dp),
                    style = Caption,
                    color = if (bantuan.status == StatusBantuan.SIAP_DIAMBIL) SecondaryDark else InfoText,
                )
            }
        }
    }
}

@Composable
private fun DetailPanganCard(bantuan: BantuanPenerima) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, PrimaryLightHover),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Detail Pangan",
                style = Title,
                fontSize = 16.sp,
                color = Ink,
            )
            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painter = painterResource(bantuanPhotoRes(bantuan.imageName)),
                    contentDescription = bantuan.namaPangan,
                    modifier = Modifier
                        .size(84.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(PaleTeal),
                    contentScale = ContentScale.Crop,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = bantuan.kategori,
                        style = Caption,
                        color = Muted,
                    )
                    Text(
                        text = bantuan.namaPangan,
                        style = Heading3,
                        fontSize = 18.sp,
                        color = Ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${bantuan.jumlah} · Gratis (Ambil sendiri)",
                        fontFamily = Figtree,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = DarkTeal,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = PrimaryLightHover, thickness = 1.dp)
            Spacer(Modifier.height(12.dp))

            DetailInfoRow(label = "Tanggal Pengajuan", value = bantuan.tanggalPengajuan)
            Spacer(Modifier.height(8.dp))
            DetailInfoRow(
                label = "Batas Pengambilan",
                value = bantuan.batasPengambilan,
                valueColor = if (bantuan.status == StatusBantuan.SIAP_DIAMBIL) Orange else Ink,
            )
            if (bantuan.tanggalDiterima != null) {
                Spacer(Modifier.height(8.dp))
                DetailInfoRow(
                    label = "Waktu Diterima",
                    value = bantuan.tanggalDiterima,
                    valueColor = PrimaryDark,
                )
            }

            if (bantuan.catatanDonatur.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = PaleTeal,
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Catatan Donatur",
                            fontFamily = Figtree,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = PrimaryDark,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = bantuan.catatanDonatur,
                            style = Caption,
                            color = InfoText,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailInfoRow(
    label: String,
    value: String,
    valueColor: Color = Ink,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = Caption,
            color = Muted,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            fontFamily = Figtree,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = valueColor,
            textAlign = TextAlign.End,
        )
    }
}

@Composable
private fun InfoDonaturCard(
    bantuan: BantuanPenerima,
    onChatClick: () -> Unit,
    onCallClick: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, PrimaryLightHover),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Informasi Donatur",
                style = Title,
                fontSize = 16.sp,
                color = Ink,
            )
            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painter = painterResource(R.drawable.avatar_donatur),
                    contentDescription = bantuan.namaDonatur,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(PaleTeal),
                    contentScale = ContentScale.Crop,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = bantuan.namaDonatur,
                        fontFamily = Figtree,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = Ink,
                    )
                    Text(
                        text = "Donatur Terverifikasi · ${bantuan.jarak}",
                        style = Caption,
                        color = Muted,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onChatClick,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                    shape = RoundedCornerShape(22.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PaleTeal,
                        contentColor = PrimaryDark,
                    ),
                    border = BorderStroke(1.dp, PrimaryDark),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.ChatBubbleOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Chat",
                        fontFamily = Figtree,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                    )
                }

                Button(
                    onClick = onCallClick,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                    shape = RoundedCornerShape(22.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SecondaryLight,
                        contentColor = SecondaryDark,
                    ),
                    border = BorderStroke(1.dp, Orange),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Call,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Telepon",
                        fontFamily = Figtree,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun BantuanBottomActionBar(
    status: StatusBantuan,
    onKonfirmasiClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color.White,
        shadowElevation = 8.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            when (status) {
                StatusBantuan.SIAP_DIAMBIL -> {
                    PrimaryButton(
                        text = "Konfirmasi Diterima",
                        onClick = onKonfirmasiClick,
                    )
                }
                StatusBantuan.DISIAPKAN -> {
                    PrimaryButton(
                        text = "Menunggu Siap Diambil",
                        onClick = {},
                        enabled = false,
                    )
                }
                StatusBantuan.SELESAI -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        color = PrimaryLightActive,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 14.dp, horizontal = 16.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = PrimaryDarker,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Bantuan Telah Diterima",
                                style = BodyBold,
                                color = PrimaryDarker,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailStatusBadge(status: StatusBantuan) {
    val (bgColor, textColor) = when (status) {
        StatusBantuan.DISIAPKAN -> SecondaryLight to SecondaryDark
        StatusBantuan.SIAP_DIAMBIL -> PaleTeal to PrimaryDark
        StatusBantuan.SELESAI -> PrimaryLightActive to PrimaryDarker
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
    ) {
        Text(
            text = status.label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            fontFamily = Figtree,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            color = textColor,
        )
    }
}

@Composable
private fun BantuanNotFoundContent(onBackClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Canvas)
            .statusBarsPadding()
            .padding(20.dp),
    ) {
        BackButton(onBackClick = onBackClick)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = "Data bantuan tidak ditemukan",
                style = Title,
                color = Ink,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Kembali ke daftar bantuan untuk memilih item lain.",
                style = Body,
                color = Muted,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun lokasiBantuan(bantuanId: String): GeoPoint = when (bantuanId) {
    "b1", "b4" -> GeoPoint(3.5689, 98.6455)
    "b2" -> GeoPoint(3.5912, 98.6601)
    "b3" -> GeoPoint(3.5825, 98.6288)
    else -> LokasiDefault
}

@Preview(showBackground = true, widthDp = 402, heightDp = 874)
@Composable
private fun BantuanDetailSiapDiambilPreview() {
    val sample = DummyBantuanRepository().observeDaftarBantuan().value.first()
    BantuanDetailContent(
        bantuan = sample,
        onBackClick = {},
        onChatClick = {},
        onCallClick = {},
        onKonfirmasiClick = {},
    )
}

@Preview(showBackground = true, widthDp = 402, heightDp = 874)
@Composable
private fun BantuanDetailSelesaiPreview() {
    val sample = DummyBantuanRepository().observeDaftarBantuan().value.last()
    BantuanDetailContent(
        bantuan = sample,
        onBackClick = {},
        onChatClick = {},
        onCallClick = {},
        onKonfirmasiClick = {},
    )
}
