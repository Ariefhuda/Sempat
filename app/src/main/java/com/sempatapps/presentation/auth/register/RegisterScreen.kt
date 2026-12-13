package com.sempatapps.presentation.auth.register

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sempatapps.R
import com.sempatapps.core.designsystem.Body
import com.sempatapps.core.designsystem.Heading1
import com.sempatapps.core.designsystem.Primary
import com.sempatapps.core.designsystem.component.LayarSempat
import com.sempatapps.core.designsystem.component.PrimaryButton
import com.sempatapps.core.designsystem.component.RoleCard
import com.sempatapps.domain.model.HomeRole

/**
 * Layar "Daftar": pengguna memilih peran sebelum lanjut mendaftar.
 * Figma: section "1. Akun & KTP / Register", frame "Daftar".
 */
@Composable
fun RegisterScreen(
    onBackClick: () -> Unit,
    onContinue: (HomeRole) -> Unit,
) {
    // rememberSaveable: pilihan tetap ada walau layar diputar / activity dibuat ulang.
    var selectedRole by rememberSaveable { mutableStateOf<HomeRole?>(null) }

    RegisterContent(
        selectedRole = selectedRole,
        onRoleSelect = { selectedRole = it },
        onBackClick = onBackClick,
        onContinueClick = { selectedRole?.let(onContinue) },
    )
}

@Composable
private fun RegisterContent(
    selectedRole: HomeRole?,
    onRoleSelect: (HomeRole) -> Unit,
    onBackClick: () -> Unit,
    onContinueClick: () -> Unit,
) {
    LayarSempat(
        judul = "Daftar",
        onKembali = onBackClick,
        bawah = { PrimaryButton(text = "Lanjut", onClick = onContinueClick, enabled = selectedRole != null) },
    ) {
        item { LangkahDaftar(1) }
        item {
            Image(
                painter = painterResource(R.drawable.register_illustration),
                contentDescription = null,
                modifier = Modifier.fillMaxWidth().height(190.dp),
            )
        }
        item {
            Text("Kamu mau apa?", style = Heading1, color = Primary)
            Text("Pilih salah satu. Satu nomor HP untuk satu peran.", style = Body)
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                RoleCard(
                    title = "Donatur",
                    description = "Bagikan pangan berlebihmu",
                    isSelected = selectedRole == HomeRole.DONOR,
                    onClick = { onRoleSelect(HomeRole.DONOR) },
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f),
                ) {
                    Image(
                        painter = painterResource(R.drawable.role_donatur),
                        contentDescription = null,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 7.dp),
                    )
                }
                RoleCard(
                    title = "Penerima",
                    description = "Cari pangan gratis di sekitarmu",
                    isSelected = selectedRole == HomeRole.RECIPIENT,
                    onClick = { onRoleSelect(HomeRole.RECIPIENT) },
                    modifier = Modifier.weight(1f),
                ) {
                    Image(
                        painter = painterResource(R.drawable.role_penerima),
                        contentDescription = null,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 18.dp),
                    )
                }
            }
        }
    }
}

@Preview(name = "Belum memilih", showBackground = true, widthDp = 402, heightDp = 820)
@Composable
private fun RegisterNoSelectionPreview() {
    RegisterContent(selectedRole = null, onRoleSelect = {}, onBackClick = {}, onContinueClick = {})
}

@Preview(name = "Donatur dipilih", showBackground = true, widthDp = 402, heightDp = 820)
@Composable
private fun RegisterDonorPreview() {
    RegisterContent(selectedRole = HomeRole.DONOR, onRoleSelect = {}, onBackClick = {}, onContinueClick = {})
}

@Preview(name = "Penerima dipilih", showBackground = true, widthDp = 402, heightDp = 820)
@Composable
private fun RegisterRecipientPreview() {
    RegisterContent(selectedRole = HomeRole.RECIPIENT, onRoleSelect = {}, onBackClick = {}, onContinueClick = {})
}
