package com.gauthierhien.subscriptions.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.gauthierhien.subscriptions.SubscriptionsApp
import com.gauthierhien.subscriptions.logic.Format
import com.gauthierhien.subscriptions.logic.Schedule
import com.gauthierhien.subscriptions.logic.Sorting
import com.gauthierhien.subscriptions.logic.Totals
import com.gauthierhien.subscriptions.model.SortOrder
import com.gauthierhien.subscriptions.model.Subscription
import com.thelightphone.sdk.InitialScreen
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
import com.thelightphone.sdk.ui.lightClickable
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ListViewModel(val app: SubscriptionsApp) : LightViewModel<Unit>()

/** Active subscriptions with their totals (spec 5.1). */
@InitialScreen
class ListScreen(sealedActivity: SealedLightActivity) : LightScreen<Unit, ListViewModel>(sealedActivity) {
    override val viewModelClass = ListViewModel::class.java
    override fun createViewModel() = ListViewModel(SubscriptionsApp.get(lightContext.fileShare, lightContext.filesDir))

    private val repo get() = viewModel.app.repo

    @Composable
    override fun Content() {
        val items by repo.subscriptions.collectAsState()
        val settings by repo.settings.collectAsState()
        val rates by repo.rates.collectAsState()
        val today = rememberToday()

        // At most one request a day, and nothing happens when offline (spec 4).
        LaunchedEffect(today) {
            withContext(Dispatchers.IO) { repo.refreshRates(LocalDate.now()) }
        }

        val currency = settings.displayCurrency
        val sorted = Sorting.sort(items, settings.sortOrder, today, currency, rates)
        val totals = Totals.of(items, currency, rates)

        Scaffold {
            LightTopBar(center = LightTopBarCenter.Text("Subscriptions"))

            ScrollColumn(Modifier.weight(1f)) {
                if (items.isEmpty()) {
                    LightText(
                        text = "No subscriptions yet.",
                        variant = LightTextVariant.Copy,
                        lighten = true,
                        modifier = Modifier.padding(top = 1f.gridUnitsAsDp()),
                    )
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = 1.5f.gridUnitsAsDp(), bottom = 2f.gridUnitsAsDp()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        // The yearly total leads, one step below Title (Subtitle, 52 sp).
                        val annual = Format.money(totals.annual, currency)
                        LightText(
                            text = annual,
                            variant = LightTextVariant.Subtitle,
                            align = TextAlign.Center,
                            maxLines = 1,
                        )
                        LightText(
                            text = "per year, ${Format.money(totals.monthly, currency)} per month",
                            variant = LightTextVariant.Copy,
                            align = TextAlign.Center,
                            maxLines = 1,
                        )
                        if (totals.excluded > 0) {
                            LightText(text = Format.excluded(totals.excluded), variant = LightTextVariant.Fine, align = TextAlign.Center, lighten = true)
                        }
                    }
                    sorted.forEach { Row(it, today) }
                }
            }

            LightBottomBar(
                // Icon, text, icon: the SDK's mixed bottom bar layout.
                items = listOf(
                    LightBarButton.LightIcon(icon = LightIcons.SETTINGS, contentDescription = "Settings", onClick = ::openSettings),
                    LightBarButton.Text(text = "SORT", contentDescription = "Sort by", onClick = { openSort(settings.sortOrder) }),
                    LightBarButton.LightIcon(icon = LightIcons.ADD, contentDescription = "Add", onClick = { navigateTo({ EditScreen(it, null) }) }),
                ),
            )
        }
    }

    @Composable
    private fun Row(s: Subscription, today: LocalDate) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .lightClickable { navigateTo({ DetailScreen(it, s.id) }) }
                .padding(vertical = 0.6f.gridUnitsAsDp()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(1f.gridUnitsAsDp()),
        ) {
            Column(Modifier.weight(1f)) {
                LightText(text = s.name, variant = LightTextVariant.Copy, maxLines = 1, overflow = TextOverflow.Ellipsis)
                LightText(text = Format.dueShort(Schedule.nextDue(s, today), today), variant = LightTextVariant.Fine, lighten = true, maxLines = 1)
            }
            LightText(text = Format.perPeriod(s), variant = LightTextVariant.Copy, maxLines = 1)
        }
    }

    private fun openSort(current: SortOrder) {
        val options = SortOrder.entries.map { Option(it.key, it.label) }
        navigateTo({ ChoiceScreen(it, "Sort by", options, current.key) }) { picked ->
            if (picked != null) repo.updateSettings { it.copy(sort = picked) }
        }
    }

    private fun openSettings() {
        navigateTo({ SettingsScreen(it) })
    }
}
