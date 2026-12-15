package com.perfecta.badiya.android.ui.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.perfecta.badiya.android.R
import com.perfecta.badiya.android.ui.Routes
import com.perfecta.badiya.android.ui.clock12
import com.perfecta.badiya.android.ui.compass.CompassViewModel
import com.perfecta.badiya.android.ui.components.Card
import com.perfecta.badiya.android.ui.components.ChipRow
import com.perfecta.badiya.android.ui.components.Hairline
import com.perfecta.badiya.android.ui.components.Icon24
import com.perfecta.badiya.android.ui.components.LtrText
import com.perfecta.badiya.android.ui.components.ProgressLine
import com.perfecta.badiya.android.ui.components.RoundIconButton
import com.perfecta.badiya.android.ui.components.SectionLabel
import com.perfecta.badiya.android.ui.components.ltr
import com.perfecta.badiya.android.ui.gregorian
import com.perfecta.badiya.android.ui.hijri
import com.perfecta.badiya.android.ui.label
import com.perfecta.badiya.android.ui.lang
import com.perfecta.badiya.android.ui.theme.Badiya
import com.perfecta.badiya.android.ui.theme.Type
import com.perfecta.badiya.android.ui.weekday
import com.perfecta.badiya.domain.almanac.Anwa
import com.perfecta.badiya.domain.almanac.MoonPhase
import com.perfecta.badiya.domain.almanac.Prayer
import com.perfecta.badiya.domain.almanac.SpanPosition
import com.perfecta.badiya.domain.almanac.Today
import com.perfecta.badiya.domain.almanac.YearCycle
import com.perfecta.badiya.domain.navigation.Language
import org.koin.compose.viewmodel.koinViewModel

private enum class CalTab { TODAY, SEASONS, TAWALI, DURUR }

/** Calendar: today, seasons, the 28 tawali' and the durur (SKY-01..05). */
@Composable
fun CalendarScreen(nav: NavController, vm: CompassViewModel = koinViewModel()) {
    val today by vm.today.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(CalTab.TODAY) }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(64.dp).padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.tab_calendar), style = Type.screenTitle, modifier = Modifier.weight(1f))
            RoundIconButton(Icon24.Sky, stringResource(R.string.sky_tonight), { nav.navigate(Routes.SKY) }, tint = Badiya.Sand)
        }
        ChipRow(listOf(CalTab.TODAY to stringResource(R.string.today), CalTab.SEASONS to stringResource(R.string.seasons),
            CalTab.TAWALI to stringResource(R.string.tawali), CalTab.DURUR to stringResource(R.string.durur)), tab, { tab = it })
        val t = today ?: return@Column
        when (tab) {
            CalTab.TODAY -> TodayTab(t)
            CalTab.SEASONS -> CycleList(Anwa.SEASONS, t.season, R.string.season_note)
            CalTab.TAWALI -> CycleList(Anwa.TAWALI, t.tali, null)
            CalTab.DURUR -> DururTab(t)
        }
    }
}

@Composable
private fun TodayTab(t: Today) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column {
            Text(weekday(t), style = Type.screenTitle.copy(fontSize = 52.sp, lineHeight = 60.sp))
            Text(hijri(t.hijri), style = Type.name.copy(fontWeight = FontWeight.Medium))
            Text(gregorian(t.date), style = Type.body.copy(color = Badiya.Ash))
        }
        SpanCard(stringResource(R.string.tali), t.tali, stringResource(R.string.next_in_days, t.tali.next.label(), ltr("${t.tali.daysUntilNext}")))
        SpanCard(stringResource(R.string.season), t.season, seasonAdvice(t.season.span.nameEn))
        SpanCard(stringResource(R.string.astronomical_season), t.astronomicalSeason,
            stringResource(R.string.next_in_days, t.astronomicalSeason.next.label(), ltr("${t.astronomicalSeason.daysUntilNext}")))
        Card(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(moonLabel(t.moon.phase), style = Type.body)
                Text(stringResource(R.string.moon_details, t.moon.mansion, ltr("${(t.moon.illumination * 100).toInt()}"),
                    ltr("${t.moon.daysToNewMoon.toInt()}")), style = Type.label)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Prayer.entries.forEach { p ->
                val next = p == t.prayers.next(kotlin.time.Clock.System.now())?.first
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(p.label(), style = Type.caption.copy(fontSize = 11.sp, color = if (next) Badiya.Sand else Badiya.Ash))
                    LtrText(clock12(t.prayers[p]), Type.body.copy(fontSize = 14.sp, color = if (next) Badiya.Sand else Badiya.Star))
                }
            }
        }
        Text(stringResource(R.string.prayer_method_note), style = Type.caption)
    }
}

@Composable
private fun SpanCard(title: String, p: SpanPosition, note: String?) {
    Card(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    SectionLabel(title)
                    Text(p.span.label(), style = Type.nameLarge)
                }
                Text(stringResource(R.string.day_x_of_y, ltr("${p.dayNumber}"), ltr("${p.lengthDays}")), style = Type.label)
            }
            ProgressLine(p.progress.toFloat())
            if (note != null) Text(note, style = Type.caption)
        }
    }
}

@Composable
private fun CycleList(cycle: YearCycle, current: SpanPosition, noteRes: Int?) {
    LazyColumn(Modifier.fillMaxSize().padding(top = 8.dp)) {
        itemsIndexed(cycle.spans) { _, s ->
            val isNow = s == current.span
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(s.label(), style = (if (isNow) Type.name.copy(color = Badiya.Sand) else Type.bodyLarge), modifier = Modifier.weight(1f))
                Text(startLabel(s.startMonth, s.startDay), style = Type.label)
            }
            if (isNow) ProgressLine(current.progress.toFloat(), Modifier.padding(horizontal = 20.dp))
            Hairline(Modifier.padding(start = 20.dp, top = 4.dp))
        }
        if (noteRes != null) item { Text(stringResource(noteRes), style = Type.caption, modifier = Modifier.padding(20.dp)) }
    }
}

@Composable
private fun DururTab(t: Today) {
    val day = t.dururDay
    val hundred = (day - 1) / 100 + 1
    val tens = ((day - 1) % 100) / 10 + 1
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Card(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionLabel(stringResource(R.string.durur))
                Text(stringResource(R.string.durur_position, ltr("${tens * 10}"), ordinalHundred(hundred)), style = Type.nameLarge)
                Text(stringResource(R.string.durur_day, ltr("$day")), style = Type.label)
                ProgressLine((day % 365) / 365f)
            }
        }
        Text(stringResource(R.string.durur_note), style = Type.body.copy(color = Badiya.AshLight))
        if (t.daysToSuhail in 1..60) Text(stringResource(R.string.suhail_in, ltr("${t.daysToSuhail}")), style = Type.label.copy(color = Badiya.Sand))
    }
}

@Composable
private fun ordinalHundred(n: Int): String = when (n) {
    1 -> stringResource(R.string.hundred_1); 2 -> stringResource(R.string.hundred_2); 3 -> stringResource(R.string.hundred_3)
    else -> stringResource(R.string.hundred_4)
}

@Composable
private fun startLabel(month: Int, day: Int): String = gregorian(kotlinx.datetime.LocalDate(2026, month, day)).substringBeforeLast(' ')

@Composable
private fun moonLabel(p: MoonPhase) = if (lang() == Language.AR) p.arabic else p.english

@Composable
private fun seasonAdvice(nameEn: String): String? = when (nameEn) {
    "Al-Murabba'aniya", "Al-Shabt" -> stringResource(R.string.advice_cold)
    "Al-Aqarib" -> stringResource(R.string.advice_aqarib)
    "Al-Wasm" -> stringResource(R.string.advice_wasm)
    "Al-Qaiz" -> stringResource(R.string.advice_heat)
    else -> null
}
