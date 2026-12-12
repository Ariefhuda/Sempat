package com.sempatapps.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sempatapps.core.designsystem.BahayaTua
import com.sempatapps.core.designsystem.DisabledContent
import com.sempatapps.core.designsystem.DisabledSurface
import com.sempatapps.core.designsystem.Primary
import com.sempatapps.core.designsystem.PrimaryDark
import com.sempatapps.core.designsystem.Title

private val ButtonShape = RoundedCornerShape(28.dp)

/** Tombol utama: hijau solid, satu per layar. Contoh: "Masuk", "Lanjut". */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    ikon: ImageVector? = null,
) = SempatButton(text, onClick, modifier, enabled, Primary, Color.White, ikon)

/** Tombol kedua: putih dengan garis tepi. Contoh: "Daftar/Buat Akun", "Chat". */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    ikon: ImageVector? = null,
) = SempatButton(text, onClick, modifier, enabled, Color.White, PrimaryDark, ikon, BorderStroke(1.5.dp, Primary))

/** Tombol untuk membatalkan atau keluar: tulisan merah tanpa kotak, supaya tidak tertekan tanpa sengaja. */
@Composable
fun TombolBahaya(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) = SempatButton(text, onClick, modifier, enabled, Color.Transparent, BahayaTua, null)

@Composable
private fun SempatButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    containerColor: Color,
    contentColor: Color,
    ikon: ImageVector?,
    border: BorderStroke? = null,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
        shape = ButtonShape,
        border = border.takeIf { enabled },
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = DisabledSurface,
            disabledContentColor = DisabledContent,
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    ) {
        if (ikon != null) {
            Icon(ikon, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text = text, style = Title.copy(color = Color.Unspecified), textAlign = TextAlign.Center)
    }
}

@Preview(showBackground = true)
@Composable
private fun ButtonsPreview() {
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PrimaryButton(text = "Masuk", onClick = {})
        SecondaryButton(text = "Daftar/Buat Akun", onClick = {})
        PrimaryButton(text = "Lanjut", onClick = {}, enabled = false)
        TombolBahaya(text = "Keluar dari akun", onClick = {})
    }
}
