package com.sempatapps.core.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.core.graphics.scale
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Baca foto dari galeri/kamera, tegakkan sesuai EXIF, perkecil ke sisi terpanjang [sisiMaks] px, lalu jadikan JPEG.
 * Hasilnya bitmap baru, jadi data tersembunyi di foto asli (lokasi GPS, jenis HP) tidak ikut terkirim.
 * null = foto tidak bisa dibuka.
 */
suspend fun perkecilFoto(context: Context, uri: Uri, sisiMaks: Int): ByteArray? = withContext(Dispatchers.IO) {
    runCatching {
        val resolver = context.contentResolver
        val ukuran = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, ukuran) }
        var sampel = 1
        while (maxOf(ukuran.outWidth, ukuran.outHeight) / (sampel * 2) >= sisiMaks) sampel *= 2
        val asli = resolver.openInputStream(uri)!!.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sampel })
        }!!
        val putar = resolver.openInputStream(uri)!!.use { ExifInterface(it).rotationDegrees }
        val tegak = if (putar == 0) {
            asli
        } else {
            Bitmap.createBitmap(asli, 0, 0, asli.width, asli.height, Matrix().apply { postRotate(putar.toFloat()) }, true)
        }
        val sisi = maxOf(tegak.width, tegak.height)
        val kecil = if (sisi <= sisiMaks) {
            tegak
        } else {
            tegak.scale(tegak.width * sisiMaks / sisi, tegak.height * sisiMaks / sisi)
        }
        ByteArrayOutputStream().use {
            kecil.compress(Bitmap.CompressFormat.JPEG, 85, it)
            it.toByteArray()
        }
    }.getOrNull()
}

/** Tempat sementara untuk foto pangan dari aplikasi kamera. */
fun uriFotoPangan(context: Context): Uri {
    val folder = File(context.cacheDir, "pangan").apply { mkdirs() }
    folder.listFiles()?.forEach { it.delete() }
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(folder, "pangan_${System.currentTimeMillis()}.jpg"))
}
