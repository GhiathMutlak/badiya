package com.perfecta.badiya.android.ui.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.perfecta.badiya.android.R
import com.perfecta.badiya.android.platform.LocationHub
import com.perfecta.badiya.android.ui.compass.CompassDial
import com.perfecta.badiya.android.ui.components.BigButton
import com.perfecta.badiya.android.ui.components.ButtonKind
import com.perfecta.badiya.android.ui.components.ProgressLine
import com.perfecta.badiya.android.ui.theme.Badiya
import com.perfecta.badiya.android.ui.theme.Type
import com.perfecta.badiya.domain.settings.SettingsRepository
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel

class OnboardingViewModel(private val settings: SettingsRepository, val hub: LocationHub) : ViewModel() {
    fun finish(done: () -> Unit) = viewModelScope.launch { settings.update { it.copy(onboardingDone = true) }; done() }
}

/** First run: safety notice, location permission, offline map (APP-02, SAF-01). */
@Composable
fun OnboardingScreen(onDone: () -> Unit, onPacks: () -> Unit, vm: OnboardingViewModel = koinViewModel()) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        vm.hub.onPermissionChanged(); page = 2
    }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ProgressLine((page + 1) / 3f, color = Badiya.Turquoise)
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (page == 0) CompassDial(312.0, 245.0, 16, Modifier.size(220.dp).align(Alignment.CenterHorizontally))
                Text(stringResource(listOf(R.string.onb_title_1, R.string.onb_title_2, R.string.onb_title_3)[page]), style = Type.screenTitle)
                Text(stringResource(listOf(R.string.onb_body_1, R.string.onb_body_2, R.string.onb_body_3)[page]), style = Type.bodyLarge.copy(color = Badiya.AshLight))
            }
        }
        when (page) {
            0 -> BigButton(stringResource(R.string.onb_understood), { page = 1 }, Modifier.fillMaxWidth(), height = 56.dp)
            1 -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BigButton(stringResource(R.string.allow_location), {
                    permissions.launch(buildList {
                        add(Manifest.permission.ACCESS_FINE_LOCATION); add(Manifest.permission.ACCESS_COARSE_LOCATION)
                        if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
                    }.toTypedArray())
                }, Modifier.fillMaxWidth(), height = 56.dp)
                BigButton(stringResource(R.string.not_now), { page = 2 }, Modifier.fillMaxWidth(), kind = ButtonKind.OUTLINE)
            }
            else -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigButton(stringResource(R.string.download_region_map), { vm.finish { onDone(); onPacks() } }, Modifier.weight(2f), height = 56.dp)
                BigButton(stringResource(R.string.later), { vm.finish(onDone) }, Modifier.weight(1f), kind = ButtonKind.OUTLINE, height = 56.dp)
            }
        }
    }
}
