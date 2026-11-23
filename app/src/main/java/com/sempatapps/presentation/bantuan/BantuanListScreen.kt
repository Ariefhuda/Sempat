package com.sempatapps.presentation.bantuan

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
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
import com.sempatapps.core.designsystem.Canvas
import com.sempatapps.core.designsystem.Caption
import com.sempatapps.core.designsystem.DarkTeal
import com.sempatapps.core.designsystem.FieldBorder
import com.sempatapps.core.designsystem.Figtree
import com.sempatapps.core.designsystem.Heading2
import com.sempatapps.core.designsystem.Ink
import com.sempatapps.core.designsystem.Muted
import com.sempatapps.core.designsystem.Orange
import com.sempatapps.core.designsystem.PaleTeal
import com.sempatapps.core.designsystem.PrimaryDark
import com.sempatapps.core.designsystem.PrimaryDarker
import com.sempatapps.core.designsystem.PrimaryLightActive
import com.sempatapps.core.designsystem.PrimaryLightHover
import com.sempatapps.core.designsystem.SecondaryDark
import com.sempatapps.core.designsystem.SecondaryLight
import com.sempatapps.core.designsystem.Teal
import com.sempatapps.core.designsystem.Title
import com.sempatapps.core.designsystem.component.BackButton
import com.sempatapps.core.designsystem.component.SecondaryButton
import com.sempatapps.data.repository.DummyBantuanRepository
import com.sempatapps.domain.model.BantuanPenerima
import com.sempatapps.domain.model.StatusBantuan

@Composable
fun BantuanListScreen(
    viewModel: BantuanViewModel = viewModel(),
    onBackClick: (() -> Unit)? = null,
    onBantuanClick: (BantuanPenerima) -> Unit = {
        // TODO Milestone 3: buka BantuanDetailScreen
    },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    BantuanListContent(
        uiState = uiState,
        onBackClick = onBackClick,
        onTabSelected = viewModel::pilihTab,
        onCategorySelected = viewModel::pilihKategori,
        onResetFilter = viewModel::resetFilter,
        onBantuanClick = onBantuanClick,
    )
}

@Composable
internal fun BantuanListContent(
    uiState: BantuanUiState,
    onBackClick: (() -> Unit)?,
    onTabSelected: (BantuanTab) -> Unit,
    onCategorySelected: (String?) -> Unit,
    onResetFilter: () -> Unit,
    onBantuanClick: (BantuanPenerima) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Canvas)
            .statusBarsPadding()
    ) {
        BantuanHeader(onBackClick = onBackClick)

        Spacer(Modifier.height(14.dp))

        BantuanStatusTabs(
            tabAktif = uiState.tabAktif,
            jumlahProses = uiState.jumlahProses,
            jumlahSelesai = uiState.jumlahSelesai,
            onTabSelected = onTabSelected,
            modifier = Modifier.padding(horizontal = 20.dp),
        )

        Spacer(Modifier.height(14.dp))

        CategoryFilterRow(
            kategoriList = uiState.daftarKategori,
            kategoriTerpilih = uiState.kategoriTerpilih,
            onCategorySelected = onCategorySelected,
        )

        Spacer(Modifier.height(14.dp))

        if (uiState.daftarBantuanTampil.isEmpty()) {
            BantuanEmptyState(
                tabAktif = uiState.tabAktif,
                adaFilterKategori = uiState.kategoriTerpilih != null,
                onResetFilter = onResetFilter,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(
                    items = uiState.daftarBantuanTampil,
                    key = { it.id },
                ) { bantuan ->
                    BantuanAidCard(
                        bantuan = bantuan,
                        onClick = { onBantuanClick(bantuan) },
                    )
                }
            }
        }
    }
}

@Composable
private fun BantuanHeader(onBackClick: (() -> Unit)?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBackClick != null) {
            BackButton(onBackClick = onBackClick)
            Spacer(Modifier.width(14.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Bantuan Saya",
                style = Heading2,
                color = Ink,
            )
            Text(
                text = "Pantau proses pengambilan dan riwayat bantuan panganmu",
                style = Caption,
                color = Muted,
            )
        }
    }
}

@Composable
private fun BantuanStatusTabs(
    tabAktif: BantuanTab,
    jumlahProses: Int,
    jumlahSelesai: Int,
    onTabSelected: (BantuanTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = PaleTeal,
        border = BorderStroke(1.dp, FieldBorder),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            BantuanTab.entries.forEach { tab ->
                val aktif = tab == tabAktif
                val jumlah = if (tab == BantuanTab.PROSES) jumlahProses else jumlahSelesai
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onTabSelected(tab) },
                    shape = RoundedCornerShape(20.dp),
                    color = if (aktif) Teal else Color.Transparent,
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${tab.label} ($jumlah)",
                            fontFamily = Figtree,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = if (aktif) Color.White else PrimaryDark,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryFilterRow(
    kategoriList: List<String>,
    kategoriTerpilih: String?,
    onCategorySelected: (String?) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CategoryChip(
            label = "Semua",
            selected = kategoriTerpilih == null,
            onClick = { onCategorySelected(null) },
        )
        kategoriList.forEach { kategori ->
            CategoryChip(
                label = kategori,
                selected = kategoriTerpilih == kategori,
                onClick = { onCategorySelected(kategori) },
            )
        }
    }
}

@Composable
private fun CategoryChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = if (selected) DarkTeal else Color.White,
        border = if (selected) null else BorderStroke(1.dp, FieldBorder),
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            fontFamily = Figtree,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            fontSize = 12.sp,
            color = if (selected) Color.White else Ink,
        )
    }
}

@Composable
private fun BantuanAidCard(
    bantuan: BantuanPenerima,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, PrimaryLightHover),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painter = painterResource(bantuanPhotoRes(bantuan.imageName)),
                    contentDescription = bantuan.namaPangan,
                    modifier = Modifier
                        .size(92.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(PaleTeal),
                    contentScale = ContentScale.Crop,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = bantuan.kategori,
                            style = Caption,
                            color = Muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(Modifier.width(8.dp))
                        StatusBadge(status = bantuan.status)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = bantuan.namaPangan,
                        style = Title,
                        fontSize = 16.sp,
                        color = Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${bantuan.namaDonatur} · ${bantuan.jumlah}",
                        fontFamily = Figtree,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = DarkTeal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${bantuan.jarak} · ${bantuan.alamatPengambilan}",
                        style = Caption,
                        color = Muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = PrimaryLightHover, thickness = 1.dp)
            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val infoWaktu = if (bantuan.status == StatusBantuan.SELESAI) {
                    "Diterima: ${bantuan.tanggalDiterima ?: bantuan.tanggalPengajuan}"
                } else {
                    "Batas ambil: ${bantuan.batasPengambilan}"
                }
                val warnaWaktu = when (bantuan.status) {
                    StatusBantuan.SIAP_DIAMBIL -> Orange
                    StatusBantuan.DISIAPKAN -> SecondaryDark
                    StatusBantuan.SELESAI -> Muted
                }
                Text(
                    text = infoWaktu,
                    fontFamily = Figtree,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = warnaWaktu,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Lihat Detail ›",
                    fontFamily = Figtree,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = DarkTeal,
                )
            }
        }
    }
}

@Composable
private fun StatusBadge(status: StatusBantuan) {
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
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
            fontFamily = Figtree,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            color = textColor,
        )
    }
}

@Composable
private fun BantuanEmptyState(
    tabAktif: BantuanTab,
    adaFilterKategori: Boolean,
    onResetFilter: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val judul = when {
        adaFilterKategori -> "Belum ada bantuan di kategori ini"
        tabAktif == BantuanTab.PROSES -> "Belum ada bantuan yang diproses"
        else -> "Belum ada riwayat bantuan selesai"
    }
    val deskripsi = when {
        adaFilterKategori -> "Coba pilih kategori lain atau tampilkan semua bantuan panganmu."
        tabAktif == BantuanTab.PROSES -> "Bantuan pangan yang sedang disiapkan atau siap diambil akan muncul di sini."
        else -> "Bantuan pangan yang sudah kamu konfirmasi diterima akan tersimpan di sini."
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.donation_illustration),
            contentDescription = null,
            modifier = Modifier.size(136.dp),
            contentScale = ContentScale.Fit,
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = judul,
            style = Title,
            color = Ink,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = deskripsi,
            style = Body,
            color = Muted,
            textAlign = TextAlign.Center,
        )
        if (adaFilterKategori) {
            Spacer(Modifier.height(20.dp))
            SecondaryButton(
                text = "Tampilkan Semua Kategori",
                onClick = onResetFilter,
            )
        }
    }
}

private fun bantuanPhotoRes(imageName: String): Int = when (imageName) {
    "bread_photo" -> R.drawable.bread_photo
    "bread_photo_alt" -> R.drawable.bread_photo_alt
    "kategori_makanan_siap_saji" -> R.drawable.kategori_makanan_siap_saji
    "kategori_sayur_buah" -> R.drawable.kategori_sayur_buah
    "kategori_kebutuhan_pokok" -> R.drawable.kategori_kebutuhan_pokok
    "kategori_roti_kue" -> R.drawable.kategori_roti_kue
    "kategori_lainnya" -> R.drawable.kategori_lainnya
    else -> R.drawable.bread_photo
}

@Preview(showBackground = true, widthDp = 402, heightDp = 874)
@Composable
private fun BantuanListPreview() {
    val dummyItems = DummyBantuanRepository().observeDaftarBantuan().value
    BantuanListContent(
        uiState = BantuanUiState(semuaBantuan = dummyItems),
        onBackClick = null,
        onTabSelected = {},
        onCategorySelected = {},
        onResetFilter = {},
        onBantuanClick = {},
    )
}

@Preview(showBackground = true, widthDp = 402, heightDp = 874)
@Composable
private fun BantuanListEmptyPreview() {
    BantuanListContent(
        uiState = BantuanUiState(
            semuaBantuan = emptyList(),
            tabAktif = BantuanTab.PROSES,
            kategoriTerpilih = "Kebutuhan Pokok",
        ),
        onBackClick = {},
        onTabSelected = {},
        onCategorySelected = {},
        onResetFilter = {},
        onBantuanClick = {},
    )
}
