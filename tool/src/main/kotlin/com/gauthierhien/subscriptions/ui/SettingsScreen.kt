package com.gauthierhien.subscriptions.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewModelScope
import com.gauthierhien.subscriptions.SubscriptionsApp
import com.gauthierhien.subscriptions.SubscriptionsEntryPoint
import com.gauthierhien.subscriptions.logic.Currencies
import com.gauthierhien.subscriptions.logic.Format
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
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SettingsViewModel(val app: SubscriptionsApp) : LightViewModel<Unit>() {
    enum class Refresh { IDLE, RUNNING, FAILED }

    private val _refresh = MutableStateFlow(Refresh.IDLE)
    val refresh = _refresh.asStateFlow()

    fun refreshNow() {
        if (_refresh.value == Refresh.RUNNING) return
        _refresh.value = Refresh.RUNNING
        viewModelScope.launch(Dispatchers.IO) {
            val ok = app.repo.refreshRates(LocalDate.now(), force = true)
            _refresh.value = if (ok) Refresh.IDLE else Refresh.FAILED
        }
    }
}

/** Display currency, exchange rates and About (spec 5.4). */
class SettingsScreen(sealedActivity: SealedLightActivity) : LightScreen<Unit, SettingsViewModel>(sealedActivity) {
    override val viewModelClass = SettingsViewModel::class.java
    override fun createViewModel() = SettingsViewModel(SubscriptionsApp.get(lightContext.fileShare, lightContext.filesDir))

    private val repo get() = viewModel.app.repo

    @Composable
    override fun Content() {
        val settings by repo.settings.collectAsState()
        val rates by repo.rates.collectAsState()
        val refresh by viewModel.refresh.collectAsState()
        val currency = settings.displayCurrency

        Scaffold {
            LightTopBar(
                // A pushed screen, not a sheet: back sits top left, as in the SDK examples.
                leftButton = LightBarButton.LightIcon(icon = LightIcons.BACK, contentDescription = "Back", onClick = { goBack() }),
                center = LightTopBarCenter.Text("Settings"),
            )
            ScrollColumn(Modifier.weight(1f).swipeBack { goBack() }) {
                Column(verticalArrangement = Arrangement.spacedBy(0.4f.gridUnitsAsDp())) {
                    ValueField("Display currency", Currencies.label(currency)) { pickCurrency(currency) }
                    LightText(
                        text = "Totals and converted amounts use this currency.",
                        variant = LightTextVariant.Fine,
                        lighten = true,
                    )
                }

                InfoLine(
                    "Exchange rates",
                    when (refresh) {
                        SettingsViewModel.Refresh.RUNNING -> "Updating…"
                        SettingsViewModel.Refresh.FAILED -> "Could not update. Rates of ${Format.dateMedium(rates.date)}."
                        SettingsViewModel.Refresh.IDLE -> "European Central Bank, ${Format.dateMedium(rates.date)}"
                    },
                )
                LightText(
                    text = "Updated once a day when online. Nothing about you is sent.",
                    variant = LightTextVariant.Fine,
                    lighten = true,
                )

                InfoLine("About", "Subscriptions ${SubscriptionsEntryPoint.VERSION}")
                LightText(
                    text = SubscriptionsEntryPoint.SOURCE_URL,
                    variant = LightTextVariant.Fine,
                    lighten = true,
                    modifier = Modifier.padding(bottom = 1f.gridUnitsAsDp()),
                )
            }
            LightBottomBar(
                items = listOf(
                    null,
                    LightBarButton.Text(
                        text = "UPDATE RATES",
                        enabled = refresh != SettingsViewModel.Refresh.RUNNING,
                        onClick = viewModel::refreshNow,
                    ),
                    null,
                ),
            )
        }
    }

    private fun pickCurrency(current: String) {
        // Only currencies with a rate can hold a total.
        val options = Currencies.all(repo.rates.value).filter { it.hasRate }.map { Option(it.code, it.name, hint = it.code) }
        navigateTo({ ChoiceScreen(it, "Display currency", options, current) }) { picked ->
            if (picked != null) repo.updateSettings { it.copy(displayCurrency = picked) }
        }
    }
}
