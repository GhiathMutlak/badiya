package com.perfecta.badiya.data

import app.cash.sqldelight.db.SqlDriver
import com.perfecta.badiya.data.db.BadiyaDatabase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

fun createDatabase(driver: SqlDriver): BadiyaDatabase = BadiyaDatabase(driver)

/** The dispatcher for database and file work; tests pass their own. */
val ioDispatcher: CoroutineDispatcher get() = Dispatchers.IO
