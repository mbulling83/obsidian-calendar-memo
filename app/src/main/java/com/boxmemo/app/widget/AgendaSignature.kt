package com.boxmemo.app.widget

import android.content.Context
import com.boxmemo.app.settings.VaultSettingsStore
import com.boxmemo.app.vault.VaultSettings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.time.LocalDate

/**
 * A cheap fingerprint of what the widget is showing: today's date plus the
 * resolved daily note's path, modification time and size. The two-minute poll
 * compares this against the last pushed value and only redraws when it changes
 * — an unconditional redraw every two minutes would flash the e-ink panel for
 * nothing. The date is part of it so a midnight rollover still refreshes the
 * header even if the note itself never changes.
 */
internal fun agendaSignature(context: Context): String {
    val store = VaultSettingsStore(context)
    val today = LocalDate.now()
    val file = runBlocking {
        val vaultRoot = store.vaultRoot.first()
        if (vaultRoot.isNullOrBlank()) return@runBlocking null
        VaultSettings(
            vaultRoot = vaultRoot,
            dailyNoteSubpathTemplate = store.dailyNoteTemplate.first(),
            meetingsHeading = store.meetingsHeading.first(),
        ).resolveDailyNotePath(today)
    } ?: return "$today|no-vault"
    if (!file.isFile) return "$today|${file.path}|missing"
    return "$today|${file.path}|${file.lastModified()}|${file.length()}"
}

private const val PREFS = "agenda_widget"
private const val KEY_SIGNATURE = "last_signature"

internal fun lastPushedSignature(context: Context): String? =
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getString(KEY_SIGNATURE, null)

internal fun rememberPushedSignature(context: Context, signature: String) {
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_SIGNATURE, signature)
        .apply()
}
