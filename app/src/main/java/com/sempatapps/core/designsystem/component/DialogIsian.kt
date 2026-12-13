package com.sempatapps.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.sempatapps.core.designsystem.Body
import com.sempatapps.core.designsystem.BodyBold
import com.sempatapps.core.designsystem.Caption
import com.sempatapps.core.designsystem.ErrorText
import com.sempatapps.core.designsystem.GarisKartu
import com.sempatapps.core.designsystem.Heading3
import com.sempatapps.core.designsystem.Ink
import com.sempatapps.core.designsystem.Primary
import com.sempatapps.core.designsystem.SurfaceLight

/**
 * Pesan yang harus ditutup sendiri oleh orangnya. Dipakai untuk kesalahan dan kabar penting,
 * menggantikan tulisan kecil yang hilang dalam tiga detik sebelum sempat dibaca.
 */
@Composable
fun PesanDialog(pesan: String, onTutup: () -> Unit, judul: String = "Belum berhasil") {
    KotakDialog(onTutup) {
        Text(judul, style = Heading3, modifier = Modifier.semantics { heading() })
        Text(pesan, style = Body)
        PrimaryButton("Mengerti", onTutup)
    }
}

/** Satu kolom isian di dalam pop-up, mis. ganti nama atau patokan alamat. */
@Composable
fun IsianDialog(
    judul: String,
    penjelasan: String,
    awal: String,
    contoh: String,
    tombol: String,
    onSimpan: (String) -> Unit,
    onTutup: () -> Unit,
    maks: Int = 100,
    kapital: KeyboardCapitalization = KeyboardCapitalization.Sentences,
    /** Pesan kalau isinya belum boleh disimpan, atau null kalau sudah benar. */
    periksa: (String) -> String? = { null },
) {
    var isi by rememberSaveable { mutableStateOf(awal) }
    var ditekan by rememberSaveable { mutableStateOf(false) }
    val salah = if (ditekan) periksa(isi) else null
    val simpan = {
        ditekan = true
        if (periksa(isi) == null) onSimpan(isi.trim())
    }
    KotakDialog(onTutup) {
        Text(judul, style = Heading3, modifier = Modifier.semantics { heading() })
        Text(penjelasan, style = Body)
        SempatTextField(
            value = isi,
            onValueChange = { isi = it.take(maks) },
            placeholder = contoh,
            isError = salah != null,
            onSelesai = simpan,
            keyboardOptions = KeyboardOptions(capitalization = kapital, imeAction = ImeAction.Done),
        )
        if (salah != null) Text(salah, style = Caption, color = ErrorText)
        PrimaryButton(tombol, simpan)
        SecondaryButton("Tidak jadi", onTutup)
    }
}

/** Kotak putih untuk pop-up tanpa ilustrasi. Isinya bisa digulir kalau tulisannya dibesarkan. */
@Composable
fun KotakDialog(onTutup: () -> Unit, isi: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onTutup) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(SurfaceLight)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = isi,
        )
    }
}

/** "Langkah 2 dari 3: pengambilannya" dengan garis kemajuan, supaya orang tahu masih berapa lama lagi. */
@Composable
fun PetunjukLangkah(sekarang: Int, total: Int, nama: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Langkah $sekarang dari $total: $nama", style = BodyBold, color = Ink)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(total) { i ->
                Box(Modifier.weight(1f).height(8.dp).clip(CircleShape).background(if (i < sekarang) Primary else GarisKartu))
            }
        }
    }
}
