package com.perfecta.badiya.sdk

import android.content.Context
import com.perfecta.badiya.data.IcuHijriCalendar
import com.perfecta.badiya.data.androidDatabase
import com.perfecta.badiya.data.androidHttpClient
import com.perfecta.badiya.data.androidSettings
import com.perfecta.badiya.domain.ports.HijriCalendar
import org.koin.core.module.Module
import org.koin.dsl.module

/** Android providers for the shared module; the app adds location, heading and the downloader. */
fun androidDataModule(context: Context): Module = module {
    single { androidDatabase(context) }
    single { androidSettings(context) }
    single { androidHttpClient() }
    single<HijriCalendar> { IcuHijriCalendar() }
}
