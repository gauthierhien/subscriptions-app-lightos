package com.gauthierhien.subscriptions.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.gauthierhien.subscriptions.SubscriptionsApp
import com.gauthierhien.subscriptions.logic.Currencies
import com.gauthierhien.subscriptions.logic.Draft
import com.gauthierhien.subscriptions.logic.Format
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.textentry.LightTextEditResult
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightBottomBar
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightTopBar
import com.thelightphone.sdk.ui.LightTopBarCenter
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class EditResult { SAVED, DELETED }

class EditViewModel(val app: SubscriptionsApp, id: String?) : LightViewModel<EditResult?>() {
    private val repo = app.repo
    private val _draft = MutableStateFlow(
        id?.let(repo::find)?.let { Draft.of(it, LocalDate.now()) } ?: Draft.blank(repo.defaultCurrency(), LocalDate.now()),
    )
    val draft = _draft.asStateFlow()

    fun update(transform: (Draft) -> Draft) {
        _draft.value = transform(_draft.value)
    }

    fun save(): Boolean {
        val s = _draft.value.toSubscription(Instant.now()) ?: return false
        repo.upsert(s)
        return true
    }

    fun delete() {
        _draft.value.original?.let { repo.delete(it.id) }
    }
}

/**
 * Add or edit (spec 5.3). Each field opens its own screen; nothing is written until SAVE.
 * DELETE sits at the bottom of the form when editing, behind a confirmation screen.
 */
class EditScreen(sealedActivity: SealedLightActivity, private val id: String?) :
    LightScreen<EditResult?, EditViewModel>(sealedActivity) {

    override val viewModelClass = EditViewModel::class.java
    override fun createViewModel() = EditViewModel(SubscriptionsApp.get(lightContext.fileShare, lightContext.filesDir), id)

    @Composable
    override fun Content() {
        val d by viewModel.draft.collectAsState()

        Scaffold {
            LightTopBar(center = LightTopBarCenter.Text(if (d.isNew) "Add Subscription" else "Edit Subscription"))

            ScrollColumn(Modifier.weight(1f)) {
                Column(verticalArrangement = Arrangement.spacedBy(0.4f.gridUnitsAsDp())) {
                    ValueField("Name", d.name) {
                        editText(title = "Name", text = d.name, singleLine = true) { result ->
                            if (result is LightTextEditResult.Submitted) viewModel.update { it.copy(name = result.text.trim()) }
                        }
                    }
                    ValueField("Amount", d.amountValue?.let { Format.money(it, d.currency) } ?: "") {
                        navigateTo({ AmountScreen(it, d.currency, d.amount) }) { value ->
                            if (value != null) viewModel.update { it.copy(amount = value.stripTrailingZeros().toPlainString()) }
                        }
                    }
                    ValueField("Currency", Currencies.label(d.currency)) { pickCurrency(d.currency) }
                    ValueField("Every", d.unit.words(d.count)) {
                        navigateTo({ IntervalScreen(it, Interval(d.unit, d.count)) }) { picked ->
                            if (picked != null) viewModel.update { it.copy(unit = picked.unit, count = picked.count) }
                        }
                    }
                    ValueField("Next payment", Format.dateMedium(d.nextPayment)) {
                        navigateTo({ DatePickerScreen(it, d.nextPayment) }) { date ->
                            if (date != null) viewModel.update { it.copy(nextPayment = date) }
                        }
                    }
                    ValueField("Notes", d.notes) {
                        editText(title = "Notes", text = d.notes) { result ->
                            if (result is LightTextEditResult.Submitted) viewModel.update { it.copy(notes = result.text) }
                        }
                    }
                    if (!d.isNew) {
                        LightText(
                            text = "DELETE",
                            variant = LightTextVariant.Button,
                            align = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2f.gridUnitsAsDp())
                                .lightClickable { confirmDelete(d) }
                                .padding(vertical = 0.6f.gridUnitsAsDp()),
                        )
                    }
                }
            }

            LightBottomBar(
                items = listOf(
                    LightBarButton.LightIcon(icon = LightIcons.CLOSE, contentDescription = "Cancel", onClick = { goBack(null) }),
                    null,
                    LightBarButton.Text(text = "SAVE", enabled = d.canSave, onClick = { if (viewModel.save()) goBack(EditResult.SAVED) }),
                ),
            )
        }
    }

    private fun pickCurrency(current: String) {
        val entries = Currencies.all(viewModel.app.repo.rates.value)
        val options = entries.flatMapIndexed { i, e ->
            val header = if (!e.hasRate && (i == 0 || entries[i - 1].hasRate)) listOf(Option("", "Not included in totals", header = true)) else emptyList()
            header + Option(e.code, e.name, hint = e.code)
        }
        navigateTo({ ChoiceScreen(it, "Currency", options, current) }) { picked ->
            if (picked != null) viewModel.update { it.copy(currency = picked, amount = trimTo(it.amount, picked)) }
        }
    }

    /** Drops decimals the new currency doesn't have (e.g. switching to JPY). */
    private fun trimTo(amount: String, currency: String): String {
        val value = amount.toBigDecimalOrNull() ?: return amount
        val digits = Format.fractionDigits(currency)
        return if (value.scale() > digits) value.setScale(digits, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString() else amount
    }

    private fun confirmDelete(d: Draft) {
        val name = d.original?.name ?: return
        navigateTo({ DeleteScreen(it, "Delete “$name”?") }) { yes ->
            if (yes == true) {
                viewModel.delete()
                goBack(EditResult.DELETED)
            }
        }
    }
}
