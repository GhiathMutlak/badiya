package com.perfecta.badiya.android.ui.rain

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.perfecta.badiya.android.R
import com.perfecta.badiya.android.ui.components.Card
import com.perfecta.badiya.android.ui.components.ChipRow
import com.perfecta.badiya.android.ui.components.ScreenHeader
import com.perfecta.badiya.android.ui.theme.Badiya
import com.perfecta.badiya.android.ui.theme.Type
import com.perfecta.badiya.domain.rain.RainPeriod

/**
 * Rain (WX-01..03). The satellite rain grids arrive with release 1.1 (SRS 8.1);
 * until then the screen says so plainly instead of showing invented data.
 */
@Composable
fun RainScreen(@Suppress("UNUSED_PARAMETER") nav: NavController) {
    var period by rememberSaveable { mutableStateOf(RainPeriod.WEEK) }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        ScreenHeader(stringResource(R.string.tab_rain))
        ChipRow(listOf(RainPeriod.DAY to stringResource(R.string.last_24h), RainPeriod.WEEK to stringResource(R.string.last_week),
            RainPeriod.SEASON to stringResource(R.string.last_84_days)), period, { period = it })
        Card(Modifier.fillMaxWidth().padding(16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.rain_coming_title), style = Type.name)
                Text(stringResource(R.string.rain_coming_body), style = Type.body.copy(color = Badiya.AshLight))
            }
        }
        Text(stringResource(R.string.rain_disclaimer), style = Type.caption, modifier = Modifier.padding(horizontal = 20.dp))
    }
}
