package com.sempatapps.domain.model

import androidx.annotation.DrawableRes
import com.sempatapps.R

/** Jenis pangan. [nama] disimpan apa adanya di server, jadi jangan diubah sembarangan. */
enum class Kategori(val nama: String, @DrawableRes val gambar: Int) {
    SIAP_SAJI("Makanan Siap Saji", R.drawable.kategori_makanan_siap_saji),
    ROTI_KUE("Roti & Kue", R.drawable.kategori_roti_kue),
    SAYUR_BUAH("Sayur & Buah", R.drawable.kategori_sayur_buah),
    POKOK("Kebutuhan Pokok", R.drawable.kategori_kebutuhan_pokok),
    LAINNYA("Lainnya", R.drawable.kategori_lainnya),
    ;

    companion object {
        fun dari(nama: String): Kategori = entries.firstOrNull { it.nama.equals(nama, ignoreCase = true) } ?: LAINNYA
    }
}
