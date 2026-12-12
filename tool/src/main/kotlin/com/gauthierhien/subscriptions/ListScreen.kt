package com.gauthierhien.subscriptions

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.thelightphone.sdk.InitialScreen
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightTheme
import com.thelightphone.sdk.ui.LightThemeController
import com.thelightphone.sdk.ui.LightThemeTokens

class ListViewModel : LightViewModel<Unit>()

/** Placeholder for the subscriptions list (GAU tickets of the Linear project build it out). */
@InitialScreen
class ListScreen(sealedActivity: SealedLightActivity) : LightScreen<Unit, ListViewModel>(sealedActivity) {
    override val viewModelClass: Class<ListViewModel>
        get() = ListViewModel::class.java

    override fun createViewModel() = ListViewModel()

    @Composable
    override fun Content() {
        val themeColors by LightThemeController.colors.collectAsState()
        LightTheme(colors = themeColors) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LightThemeTokens.colors.background)
                    .padding(32.dp)
            ) {
                LightText(text = "Subscriptions", variant = LightTextVariant.Heading)
                LightText(
                    text = "No subscriptions yet.",
                    variant = LightTextVariant.Copy,
                    lighten = true,
                    modifier = Modifier.padding(top = 16.dp),
                )
            }
        }
    }
}
