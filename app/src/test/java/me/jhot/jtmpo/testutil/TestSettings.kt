package me.jhot.jtmpo.testutil

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import me.jhot.jtmpo.data.SettingsStore
import java.io.File

/** A settings store backed by a temp file. Pass the same [file] to a second store to model an app restart. */
fun testSettings(file: File = File.createTempFile("settings", ".preferences_pb").also { it.delete() }) =
    SettingsStore(PreferenceDataStoreFactory.create(produceFile = { file }))
