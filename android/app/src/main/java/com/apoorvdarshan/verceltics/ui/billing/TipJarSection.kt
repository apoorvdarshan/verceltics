package com.apoorvdarshan.verceltics.ui.billing

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.billing.BillingProducts
import com.apoorvdarshan.verceltics.billing.TipJarUiState
import com.apoorvdarshan.verceltics.billing.TipProduct
import com.apoorvdarshan.verceltics.ui.components.lines.GroupDivider
import com.apoorvdarshan.verceltics.ui.components.lines.GroupRow
import com.apoorvdarshan.verceltics.ui.components.lines.LineProgress
import com.apoorvdarshan.verceltics.ui.components.lines.TextAction
import com.apoorvdarshan.verceltics.ui.theme.Lines

private data class TipMeta(val icon: ImageVector, val title: String, val blurb: String)

private fun tipMeta(id: String): TipMeta = when (id) {
    BillingProducts.TIP_COFFEE_ID -> TipMeta(Icons.Rounded.LocalCafe, "Coffee", "A little caffeine")
    BillingProducts.TIP_LUNCH_ID -> TipMeta(Icons.Rounded.Restaurant, "Lunch", "The popular one")
    BillingProducts.TIP_BIG_ID -> TipMeta(Icons.AutoMirrored.Rounded.Send, "Big tip", "Really generous")
    BillingProducts.TIP_HUGE_ID -> TipMeta(Icons.Rounded.Diamond, "Huge supporter", "You’re amazing")
    else -> TipMeta(Icons.Rounded.Favorite, "Tip", "Support development")
}

/** Inline tip jar for About, matching the iOS tiers. Tips are optional and unlock nothing. */
@Composable
fun TipJarContent(
    state: TipJarUiState,
    onTip: (String) -> Unit,
    onRetry: () -> Unit,
    onDone: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().testTag("about.tipJar")) {
        if (state.didTip) {
            TipNote("Thank you. Your tip supports continued development of Verceltics.") {
                TextAction("Done", onClick = onDone, testTag = "about.tipJar.done")
            }
            return@Column
        }
        when {
            state.isLoading -> TipNote("Loading tip options") { LineProgress(Modifier.padding(top = 12.dp), Lines.colors.textSecondary) }

            state.loadFailed -> TipNote("Couldn’t load tip options right now.") {
                TextAction("Try again", onClick = onRetry, testTag = "about.tipJar.retry")
            }

            else -> {
                TipNote("A one-time tip. It’s completely optional and unlocks nothing.")
                state.products.forEach { product ->
                    GroupDivider(hasIcon = true)
                    TipRow(
                        product = product,
                        isBusy = state.purchasingId == product.id,
                        enabled = state.purchasingId == null,
                        onTip = onTip,
                    )
                }
            }
        }
        state.errorMessage?.let { message ->
            Text(
                message,
                modifier = Modifier.padding(start = 18.dp, end = 18.dp, bottom = 16.dp),
                style = Lines.type.supporting,
                color = Lines.colors.danger,
            )
        }
    }
}

@Composable
private fun TipNote(text: String, content: @Composable () -> Unit = {}) {
    Column(Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
        Text(text, style = Lines.type.supporting, color = Lines.colors.textSecondary)
        content()
    }
}

@Composable
private fun TipRow(
    product: TipProduct,
    isBusy: Boolean,
    enabled: Boolean,
    onTip: (String) -> Unit,
) {
    val meta = tipMeta(product.id)
    GroupRow(
        title = meta.title,
        subtitle = meta.blurb,
        icon = meta.icon,
        enabled = enabled,
        modifier = Modifier.semantics { contentDescription = "${meta.title}, ${meta.blurb}, ${product.price}" },
        testTag = "about.tipJar.${product.id.substringAfterLast('.')}",
        trailing = {
            if (isBusy) {
                LineProgress(color = Lines.colors.textSecondary)
            } else {
                Text(product.price, style = Lines.type.button, color = Lines.colors.lineHosting)
            }
        },
        onClick = { onTip(product.id) },
    )
}
