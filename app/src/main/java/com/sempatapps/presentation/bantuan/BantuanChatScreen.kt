package com.sempatapps.presentation.bantuan

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sempatapps.domain.model.StatusBantuan
import com.sempatapps.presentation.donation.PesanChatDonatur
import com.sempatapps.presentation.donation.RuangPesan

/**
 * Chat penerima dengan donatur dari detail Bantuan (Figma: 5. Bantuan saya / Pesan Donatur).
 * Tampilannya sama dengan chat donatur ([RuangPesan]); pesannya disimpan di [BantuanViewModel].
 */
@Composable
fun BantuanChatScreen(
    bantuanId: String,
    viewModel: BantuanViewModel,
    onBackClick: () -> Unit,
    onTelpClick: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val bantuan = uiState.semuaBantuan.firstOrNull { it.id == bantuanId }
    if (bantuan == null) {
        LaunchedEffect(Unit) { onBackClick() }
        return
    }
    RuangPesan(
        namaLawan = bantuan.namaDonatur,
        gambarPangan = bantuanPhotoRes(bantuan.imageName),
        namaPangan = bantuan.namaPangan,
        beratPangan = bantuan.jumlah,
        pesan = bantuan.pesanChat.map { PesanChatDonatur(it.id, it.teks, dariDonatur = it.dariPenerima) },
        sesiBerakhir = bantuan.status == StatusBantuan.SELESAI,
        onKirim = { viewModel.kirimPesan(bantuanId, it) },
        onBackClick = onBackClick,
        onTelpClick = onTelpClick,
        onRincianClick = onBackClick,
    )
}
