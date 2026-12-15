package com.perfecta.badiya.android.ui

import com.perfecta.badiya.android.ui.car.CarViewModel
import com.perfecta.badiya.android.ui.compass.CompassViewModel
import com.perfecta.badiya.android.ui.coords.CoordsViewModel
import com.perfecta.badiya.android.ui.map.MapViewModel
import com.perfecta.badiya.android.ui.navigate.NavigateViewModel
import com.perfecta.badiya.android.ui.onboarding.OnboardingViewModel
import com.perfecta.badiya.android.ui.packs.PacksViewModel
import com.perfecta.badiya.android.ui.places.PlaceEditorViewModel
import com.perfecta.badiya.android.ui.places.PlacesViewModel
import com.perfecta.badiya.android.ui.recording.RecordingViewModel
import com.perfecta.badiya.android.ui.settings.SettingsViewModel
import com.perfecta.badiya.android.ui.sky.SkyViewModel
import com.perfecta.badiya.android.ui.tracks.TracksViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val appViewModels = module {
    viewModelOf(::CompassViewModel)
    viewModelOf(::MapViewModel)
    viewModelOf(::PlacesViewModel)
    viewModelOf(::PlaceEditorViewModel)
    viewModelOf(::NavigateViewModel)
    viewModelOf(::RecordingViewModel)
    viewModelOf(::CarViewModel)
    viewModelOf(::CoordsViewModel)
    viewModelOf(::SkyViewModel)
    viewModelOf(::TracksViewModel)
    viewModelOf(::PacksViewModel)
    viewModelOf(::SettingsViewModel)
    viewModelOf(::OnboardingViewModel)
}
