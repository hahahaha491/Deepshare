package com.deepshare.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun CommunityScreen(vm: AppViewModel) {
    val canCreate = vm.activePlan.canCommunity
    var name by rememberSaveable { mutableStateOf("") }
    var isGroup by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) { vm.loadCommunities() }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Komunitas & Grup", style = MaterialTheme.typography.titleLarge)
        if (canCreate) {
            OutlinedTextField(
                value = name, onValueChange = { name = it },
                label = { Text("Nama komunitas/grup baru") },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = isGroup, onCheckedChange = { isGroup = it })
                Text(if (isGroup) "  Grup" else "  Komunitas")
                androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                Button(
                    onClick = { vm.createCommunity(name.trim(), isGroup); name = "" },
                    enabled = name.isNotBlank() && !vm.loading,
                ) {
                    Text("Buat")
                }
            }
        } else {
            Card(Modifier.fillMaxWidth()) {
                Text(
                    "Membuat komunitas & grup hanya untuk paket Pro (Platinum) dan Rich (Golden). " +
                        "Upgrade di tab Profil.",
                    modifier = Modifier.padding(12.dp),
                )
            }
        }
        vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(vm.communities, key = { it.id }) { c ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(c.name, fontWeight = FontWeight.Bold)
                        Text(
                            (if (c.isGroup) "Grup" else "Komunitas") + " • oleh @${c.owner}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }
}
