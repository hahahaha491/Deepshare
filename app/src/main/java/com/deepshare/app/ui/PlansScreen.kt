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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.deepshare.app.data.Plan
import com.deepshare.app.data.StripeApi
import com.stripe.android.paymentsheet.PaymentSheet
import com.stripe.android.paymentsheet.PaymentSheetResult
import com.stripe.android.paymentsheet.rememberPaymentSheet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PlansScreen(vm: AppViewModel) {
    val scope = rememberCoroutineScope()
    var paying by remember { mutableStateOf(false) }
    var pendingPlan by remember { mutableStateOf<Plan?>(null) }

    val paymentSheet = rememberPaymentSheet { result ->
        paying = false
        when (result) {
            is PaymentSheetResult.Completed -> {
                pendingPlan?.let { vm.activatePlan(it, isTrial = false) }
                pendingPlan = null
            }
            is PaymentSheetResult.Canceled -> vm.error = "Pembayaran dibatalkan"
            is PaymentSheetResult.Failed -> vm.error = result.error.message
        }
    }

    fun buy(plan: Plan) {
        paying = true
        pendingPlan = plan
        vm.error = null
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    StripeApi.createPaymentIntent(plan.amountCents, "DeepShare ${plan.title}")
                }
            }.onSuccess { pi ->
                paymentSheet.presentWithPaymentIntent(
                    pi.clientSecret,
                    PaymentSheet.Configuration(merchantDisplayName = "DeepShare"),
                )
            }.onFailure {
                paying = false
                vm.error = it.message
            }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Paket Langganan", style = MaterialTheme.typography.titleLarge)
        val current = vm.activePlan
        if (current != Plan.FREE) {
            Text("Paket aktif: ${current.title} (${current.badge})",
                fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
        vm.info?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (paying || vm.loading) CircularProgressIndicator()

        listOf(Plan.STANDARD, Plan.MODEL, Plan.PRO, Plan.RICH).forEach { plan ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(plan.title, style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(8.dp))
                        PlanBadge(plan)
                        Spacer(Modifier.weight(1f))
                        Text(
                            "$" + "%.2f".format(plan.amountCents / 100.0),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(plan.desc, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { buy(plan) },
                            enabled = !paying && current != plan,
                        ) {
                            Text(if (current == plan) "Aktif ✓" else "Beli")
                        }
                        if (plan.trialDays > 0 && vm.currentUser?.trialUsed != true && current != plan) {
                            OutlinedButton(
                                onClick = { vm.activatePlan(plan, isTrial = true) },
                                enabled = !paying,
                            ) {
                                Text("Free trial ${plan.trialDays} hari")
                            }
                        }
                    }
                }
            }
        }
        Text(
            "Pembayaran diproses oleh Stripe (mode test). Paket berlaku 30 hari. " +
                "Catatan: minimum tagihan Stripe adalah \$0.50, jadi paket Standard (\$0.23) ditagih \$0.50.",
            style = MaterialTheme.typography.labelSmall,
        )
    }
}
