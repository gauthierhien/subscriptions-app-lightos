package com.gauthierhien.subscriptions.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.gauthierhien.subscriptions.SubscriptionsApp
import com.gauthierhien.subscriptions.logic.Format
import com.gauthierhien.subscriptions.logic.Money
import com.gauthierhien.subscriptions.logic.Schedule
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightBottomBar
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightTopBar
import com.thelightphone.sdk.ui.LightTopBarCenter
import com.thelightphone.sdk.ui.gridUnitsAsDp

class DetailViewModel(val app: SubscriptionsApp) : LightViewModel<Unit>()

/** One subscription (spec 5.2); EDIT opens the form. */
class DetailScreen(sealedActivity: SealedLightActivity, private val id: String) :
    LightScreen<Unit, DetailViewModel>(sealedActivity) {

    override val viewModelClass = DetailViewModel::class.java
    override fun createViewModel() = DetailViewModel(SubscriptionsApp.get(lightContext.fileShare, lightContext.filesDir))

    private val repo get() = viewModel.app.repo

    @Composable
    override fun Content() {
        val items by repo.subscriptions.collectAsState()
        val settings by repo.settings.collectAsState()
        val rates by repo.rates.collectAsState()
        val today = rememberToday()
        val s = items.firstOrNull { it.id == id }

        Scaffold {
            LightTopBar(
                // A pushed screen, not a sheet: back sits top left, as in the SDK examples.
                leftButton = LightBarButton.LightIcon(icon = LightIcons.BACK, contentDescription = "Back", onClick = { goBack() }),
                center = LightTopBarCenter.Text("Subscription"),
            )
            if (s == null) {
                LightText(text = "This subscription no longer exists.", variant = LightTextVariant.Copy, modifier = Modifier.padding(1f.gridUnitsAsDp()))
                return@Scaffold
            }
            val currency = settings.displayCurrency
            val next = Schedule.nextDue(s, today)

            ScrollColumn(Modifier.weight(1f).swipeBack { goBack() }) {
                LightText(text = s.name, variant = LightTextVariant.Heading)
                LightText(text = Format.every(s), variant = LightTextVariant.Copy)

                InfoLine("Next payment", Format.dateLong(next), note = Format.inHowLong(next, today).replaceFirstChar { it.uppercase() })

                val monthly = Money.monthlyIn(s, currency, rates)
                val annual = Money.annualIn(s, currency, rates)
                if (monthly == null || annual == null) {
                    // Which of the two currencies has no rate: the subscription's, or the display one.
                    val missing = if (rates.has(s.currency)) currency else s.currency
                    InfoLine("Cost", "No exchange rate for $missing", lighten = true)
                } else {
                    InfoLine("Per month", Format.money(monthly, currency))
                    InfoLine("Per year", Format.money(annual, currency))
                }

                s.notes?.let { InfoLine("Notes", it) }
            }

            LightBottomBar(
                items = listOf(
                    null,
                    LightBarButton.Text(text = "EDIT", onClick = { edit() }),
                    null,
                ),
            )
        }
    }

    private fun edit() {
        navigateTo({ EditScreen(it, id) }) { result ->
            if (result == EditResult.DELETED) goBack()
        }
    }
}
