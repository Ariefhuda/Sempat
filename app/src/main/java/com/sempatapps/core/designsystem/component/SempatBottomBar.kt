package com.sempatapps.core.designsystem.component

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sempatapps.core.designsystem.Caption
import com.sempatapps.core.designsystem.GarisKartu
import com.sempatapps.core.designsystem.Muted
import com.sempatapps.core.designsystem.PrimaryDark
import com.sempatapps.core.designsystem.PrimaryLightHover

/**
 * Tinggi navbar yang melayang di atas layar ini, 0 kalau layarnya tanpa navbar.
 * Daftar menambahkan jarak setinggi ini di ujungnya, supaya isi terakhir tidak tertutup.
 */
val LocalRuangNavbar = compositionLocalOf { 0.dp }

/** Satu tab di [SempatBottomBar]. */
data class ItemNavbar(val ikon: ImageVector, val label: String)

/**
 * Navbar bawah yang dipakai donatur dan penerima. Tampilannya sama,
 * isinya (tab apa saja) ditentukan oleh masing-masing peran:
 * lihat `DonaturApp` dan `PenerimaApp` di package navigation.
 *
 * Melayang di atas isi halaman: di luar kotak putihnya tembus pandang. Lihat [LocalRuangNavbar].
 *
 * @param aktif indeks tab yang sedang dibuka.
 */
@Composable
fun SempatBottomBar(
    items: List<ItemNavbar>,
    aktif: Int,
    onPilih: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ukuranLabel = with(LocalDensity.current) { minOf(15.sp.toPx(), 17.dp.toPx()).toSp() }
    Box(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 6.dp),
    ) {
        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = Color.White, border = BorderStroke(1.dp, GarisKartu), shadowElevation = 6.dp) {
            Row(Modifier.fillMaxWidth().padding(6.dp)) {
                items.forEachIndexed { i, item ->
                    val dipilih = i == aktif
                    // Tulisan selalu tampil (bukan ikon saja) supaya tidak perlu menebak arti ikonnya.
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(22.dp))
                            .background(if (dipilih) PrimaryLightHover else Color.Transparent)
                            .selectable(selected = dipilih, role = Role.Tab) { onPilih(i) }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            item.ikon,
                            contentDescription = null,
                            tint = if (dipilih) PrimaryDark else Muted,
                            modifier = Modifier.size(26.dp),
                        )
                        Text(
                            item.label,
                            style = Caption.copy(
                                // Label sependek ini tidak boleh terpotong, jadi pembesarannya dibatasi.
                                fontSize = ukuranLabel,
                                lineHeight = 20.sp,
                                fontWeight = if (dipilih) FontWeight.Bold else FontWeight.Normal,
                                color = if (dipilih) PrimaryDark else Muted,
                            ),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
