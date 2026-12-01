package com.sempatapps.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sempatapps.core.designsystem.Canvas
import com.sempatapps.core.designsystem.Muted
import com.sempatapps.core.designsystem.PaleTeal
import com.sempatapps.core.designsystem.PrimaryDarker

/** Satu tab di [SempatBottomBar]. */
data class ItemNavbar(@DrawableRes val ikon: Int, val label: String)

/**
 * Navbar bawah yang dipakai donatur dan penerima. Tampilannya sama,
 * isinya (tab apa saja) ditentukan oleh masing-masing peran:
 * lihat `DonaturApp` dan `PenerimaApp` di package navigation.
 *
 * @param aktif indeks tab yang sedang dibuka.
 */
@Composable
fun SempatBottomBar(
    items: List<ItemNavbar>,
    aktif: Int,
    onPilih: (Int) -> Unit,
    modifier: Modifier = Modifier,
    latar: Color = Canvas,
) {
    Box(
        modifier
            .fillMaxWidth()
            .background(latar)
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 6.dp),
    ) {
        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(38.dp), color = Color.White, shadowElevation = 9.dp) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(70.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEachIndexed { i, item ->
                    val dipilih = i == aktif
                    Column(
                        Modifier
                            .widthIn(min = 58.dp)
                            .clickable(role = Role.Tab) { onPilih(i) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier
                                .size(if (dipilih) 44.dp else 32.dp)
                                .background(if (dipilih) PaleTeal else Color.Transparent, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                painterResource(item.ikon),
                                contentDescription = item.label,
                                modifier = Modifier.size(if (dipilih) 29.dp else 25.dp),
                                colorFilter = ColorFilter.tint(if (dipilih) PrimaryDarker else Muted),
                            )
                        }
                        if (!dipilih) Text(item.label, color = Muted, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}
