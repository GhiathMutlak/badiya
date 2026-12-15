package com.perfecta.badiya.android.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import com.perfecta.badiya.android.applyAppLanguage
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.perfecta.badiya.android.BuildConfig
import com.perfecta.badiya.android.R
import com.perfecta.badiya.android.ui.Routes
import com.perfecta.badiya.android.ui.components.ChipRow
import com.perfecta.badiya.android.ui.components.Hairline
import com.perfecta.badiya.android.ui.components.ScreenHeader
import com.perfecta.badiya.android.ui.components.SectionLabel
import com.perfecta.badiya.android.ui.theme.Badiya
import com.perfecta.badiya.android.ui.theme.Type
import com.perfecta.badiya.domain.coordinates.CoordinateFormat
import com.perfecta.badiya.domain.navigation.Language
import com.perfecta.badiya.domain.settings.AppSettings
import com.perfecta.badiya.domain.settings.SettingsRepository
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel

class SettingsViewModel(private val repo: SettingsRepository) : ViewModel() {
    val settings = repo.settings
    fun update(f: (AppSettings) -> AppSettings) = viewModelScope.launch { repo.update(f) }
}

@Composable
fun SettingsScreen(nav: NavController, vm: SettingsViewModel = koinViewModel()) {
    val s by vm.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        ScreenHeader(stringResource(R.string.settings), { nav.popBackStack() })
        Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Group(stringResource(R.string.language)) {
                ChipRow(listOf<Pair<Language?, String>>(null to stringResource(R.string.follow_device), Language.AR to "العربية", Language.EN to "English"),
                    s.language, { l ->
                        vm.update { it.copy(language = l) }
                        applyAppLanguage(context, l)
                    })
            }
            Group(stringResource(R.string.coordinate_format)) {
                ChipRow(listOf(CoordinateFormat.DECIMAL to stringResource(R.string.fmt_decimal), CoordinateFormat.DMS to stringResource(R.string.fmt_dms),
                    CoordinateFormat.DDM to stringResource(R.string.fmt_ddm), CoordinateFormat.UTM to stringResource(R.string.fmt_utm)),
                    s.coordinateFormat, { f -> vm.update { it.copy(coordinateFormat = f) } })
            }
            Group(stringResource(R.string.off_track_alert)) {
                ChipRow(listOf(50, 100, 200, 500).map { it to stringResource(R.string.meters_n, "$it") }, s.offTrackAlertM,
                    { m -> vm.update { it.copy(offTrackAlertM = m) } })
            }
            Toggle(stringResource(R.string.keep_screen_on), stringResource(R.string.keep_screen_on_body), s.keepScreenOn) { on -> vm.update { it.copy(keepScreenOn = on) } }
            Hairline()
            Link(stringResource(R.string.map_packs)) { nav.navigate(Routes.PACKS) }
            Link(stringResource(R.string.my_tracks)) { nav.navigate(Routes.TRACKS) }
            Hairline()
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel(stringResource(R.string.safety))
                Text(stringResource(R.string.safety_body), style = Type.body.copy(color = Badiya.AshLight))
                Text(stringResource(R.string.privacy_body), style = Type.caption)
                Text(stringResource(R.string.version_x, BuildConfig.VERSION_NAME), style = Type.caption)
            }
        }
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = Type.label, modifier = Modifier.padding(horizontal = 20.dp))
        content()
    }
}

@Composable
private fun Toggle(title: String, body: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(title, style = Type.body); Text(body, style = Type.caption) }
        Switch(on, onChange, colors = SwitchDefaults.colors(checkedTrackColor = Badiya.Turquoise, checkedThumbColor = Badiya.TurquoiseInk,
            uncheckedTrackColor = Badiya.Night2, uncheckedThumbColor = Badiya.Ash, uncheckedBorderColor = Badiya.Outline))
    }
}

@Composable
private fun Link(title: String, onClick: () -> Unit) {
    Text(title, style = Type.bodyLarge, modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 48.dp).padding(horizontal = 20.dp, vertical = 12.dp))
}
