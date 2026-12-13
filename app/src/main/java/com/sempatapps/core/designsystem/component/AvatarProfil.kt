package com.sempatapps.core.designsystem.component

import com.sempatapps.core.util.rememberKamera
import androidx.compose.runtime.saveable.rememberSaveable
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.sempatapps.core.designsystem.BahayaTua
import com.sempatapps.core.designsystem.Body
import com.sempatapps.core.designsystem.Title
import com.sempatapps.core.designsystem.Ink
import com.sempatapps.core.designsystem.Primary
import com.sempatapps.core.designsystem.Teal

/**
 * Foto profil bulat (Figma: Profil Donatur / Profil Penerima). Disentuh → pilih foto dari galeri
 * atau hapus foto. Tanpa foto, yang tampil ilustrasi [bawaan].
 *
 * @param foto File (salinan di HP), String (alamat foto server), atau null.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AvatarProfil(
    foto: Any?,
    @DrawableRes bawaan: Int,
    sedangProses: Boolean,
    /** Foto yang sudah diatur letaknya dan dipotong persegi (JPEG); null = fotonya tidak bisa dibuka. */
    onPilihFoto: (ByteArray?) -> Unit,
    onHapusFoto: () -> Unit,
    modifier: Modifier = Modifier,
    ukuran: Dp = 110.dp,
) {
    var tampilPilihan by remember { mutableStateOf(false) }
    var diatur by rememberSaveable { mutableStateOf<Uri?>(null) }
    val pilihFoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) diatur = uri
    }
    val kamera = rememberKamera { diatur = it }
    diatur?.let { uri ->
        AturFotoDialog(
            uri,
            onPakai = {
                diatur = null
                onPilihFoto(it)
            },
            onTutup = { diatur = null },
        )
    }

    Box(modifier.size(ukuran)) {
        AsyncImage(
            model = foto ?: bawaan,
            contentDescription = "Foto profil",
            placeholder = painterResource(bawaan),
            error = painterResource(bawaan),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(ukuran)
                .clip(CircleShape)
                .background(Color.White)
                .border(3.dp, Teal, CircleShape)
                .clickable(enabled = !sedangProses, role = Role.Button, onClickLabel = "Ganti foto profil") {
                    tampilPilihan = true
                },
        )
        if (sedangProses) {
            Box(
                Modifier
                    .size(ukuran)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.35f)),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 3.dp, modifier = Modifier.size(32.dp))
            }
        }
        // Lencana kamera di kanan bawah, tanda foto bisa diganti.
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .size(34.dp)
                .clip(CircleShape)
                .background(Primary)
                .border(2.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Default.PhotoCamera, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
    }

    if (tampilPilihan) {
        ModalBottomSheet(onDismissRequest = { tampilPilihan = false }, containerColor = Color.White) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp),
            ) {
                Text(
                    "Foto profil",
                    style = Title,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                )
                PilihanFoto(Icons.Default.PhotoCamera, "Foto sekarang") {
                    tampilPilihan = false
                    kamera()
                }
                PilihanFoto(Icons.Default.PhotoLibrary, "Pilih dari galeri") {
                    tampilPilihan = false
                    pilihFoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                if (foto != null) {
                    PilihanFoto(Icons.Default.DeleteOutline, "Hapus foto", warna = BahayaTua) {
                        tampilPilihan = false
                        onHapusFoto()
                    }
                }
            }
        }
    }
}

@Composable
private fun PilihanFoto(ikon: ImageVector, teks: String, warna: Color = Ink, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(ikon, contentDescription = null, tint = warna, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(16.dp))
        Text(teks, style = Body, color = warna)
    }
    Spacer(Modifier.height(2.dp))
}
