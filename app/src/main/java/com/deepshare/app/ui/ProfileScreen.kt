package com.deepshare.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.deepshare.app.data.Plan
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProfileScreen(vm: AppViewModel, onPlans: () -> Unit, onLogout: () -> Unit) {
    val user = vm.currentUser ?: return
    val plan = user.activePlan

    Column(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Profil", style = MaterialTheme.typography.titleLarge)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("@${user.username}", style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(8.dp))
                    PlanBadge(plan)
                }
                Spacer(Modifier.height(8.dp))
                Text("Paket: ${plan.title}")
                if (plan != Plan.FREE) {
                    Text(
                        "Berlaku sampai: " + SimpleDateFormat("dd MMM yyyy HH:mm", Locale.getDefault())
                            .format(Date(user.planExpiresAt)),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text("Boost rekomendasi: ${plan.recommendMultiplier.toLong()}x",
                        style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    when {
                        plan.adsRemoved -> "Iklan: tanpa iklan 🎉"
                        plan == Plan.MODEL -> "Iklan: 3 iklan/jam dihapus"
                        plan == Plan.STANDARD -> "Iklan: 1 iklan/hari dihapus"
                        else -> "Iklan: penuh"
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        Button(onClick = onPlans, modifier = Modifier.fillMaxWidth()) {
            Text("Upgrade / Kelola Paket")
        }
        OutlinedButton(
            onClick = { vm.logout(); onLogout() },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Keluar")
        }
    }
}
