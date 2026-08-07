package com.boxmemo.app.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.boxmemo.app.MainActivity
import com.boxmemo.app.R
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Full-width home-screen widget showing today's meeting agenda from the
 * Obsidian daily note. The list itself is populated by
 * [AgendaRemoteViewsService]; tapping anywhere on the widget opens the app.
 */
class AgendaWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        appWidgetIds.forEach { id -> updateWidget(context, appWidgetManager, id) }
        rememberPushedSignature(context, agendaSignature(context))
        // Existing widgets predate the poll (and reboots drop alarms), so
        // re-arm here rather than only in onEnabled.
        schedulePoll(context)
    }

    override fun onEnabled(context: Context) {
        schedulePoll(context)
    }

    override fun onDisabled(context: Context) {
        cancelPoll(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            // An explicit refresh from the app: the note was just written, so
            // push unconditionally.
            ACTION_REFRESH -> {
                schedulePoll(context)
                pushUpdate(context, force = true)
            }
            // The two-minute poll: only redraw if the note actually changed.
            ACTION_POLL -> {
                schedulePoll(context) // self-heal if the repeat was dropped
                pushUpdate(context, force = false)
            }
        }
    }

    companion object {
        const val ACTION_REFRESH = "com.boxmemo.app.widget.ACTION_REFRESH"
        const val ACTION_POLL = "com.boxmemo.app.widget.ACTION_POLL"

        /** How often the widget re-checks the daily note for changes. */
        private const val POLL_INTERVAL_MS = 2 * 60 * 1000L

        private val TITLE_FORMAT =
            DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH)

        /** Asks every placed agenda widget to re-read the daily note and redraw. */
        fun refresh(context: Context) {
            val intent = Intent(context, AgendaWidgetProvider::class.java).apply {
                action = ACTION_REFRESH
            }
            context.sendBroadcast(intent)
        }

        /**
         * Redraws every placed widget. Unless [force], this is a no-op when the
         * daily note hasn't changed since the last push — an e-ink panel
         * shouldn't flash every two minutes for identical content.
         */
        private fun pushUpdate(context: Context, force: Boolean) {
            val signature = agendaSignature(context)
            if (!force && signature == lastPushedSignature(context)) return
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, AgendaWidgetProvider::class.java),
            )
            if (ids.isEmpty()) return
            // Force the collection to re-read the note, then redraw the header.
            manager.notifyAppWidgetViewDataChanged(ids, R.id.agenda_list)
            ids.forEach { id -> updateWidget(context, manager, id) }
            rememberPushedSignature(context, signature)
        }

        /**
         * Arms the repeating two-minute poll so the widget follows edits made
         * in Obsidian (or by LiveSync) without the app being opened. Inexact
         * and non-waking on purpose: no exact-alarm permission, and no reason
         * to wake a sleeping tablet to redraw a screen nobody's looking at.
         * Re-arming replaces the existing alarm rather than stacking one.
         */
        private fun schedulePoll(context: Context) {
            val alarms = context.getSystemService(AlarmManager::class.java) ?: return
            alarms.setRepeating(
                AlarmManager.RTC,
                System.currentTimeMillis() + POLL_INTERVAL_MS,
                POLL_INTERVAL_MS,
                pollPendingIntent(context),
            )
        }

        private fun cancelPoll(context: Context) {
            context.getSystemService(AlarmManager::class.java)
                ?.cancel(pollPendingIntent(context))
        }

        private fun pollPendingIntent(context: Context): PendingIntent {
            val intent = Intent(context, AgendaWidgetProvider::class.java).apply {
                action = ACTION_POLL
            }
            return PendingIntent.getBroadcast(
                context,
                POLL_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private const val POLL_REQUEST_CODE = 1

        private fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
        ) {
            val today = LocalDate.now()
            val views = RemoteViews(context.packageName, R.layout.widget_agenda).apply {
                setTextViewText(R.id.widget_title, today.format(TITLE_FORMAT))

                // List adapter, backed by the RemoteViewsService.
                val serviceIntent = Intent(context, AgendaRemoteViewsService::class.java).apply {
                    // Make the intent unique per widget so the host keeps adapters distinct.
                    data = android.net.Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
                }
                setRemoteAdapter(R.id.agenda_list, serviceIntent)
                setEmptyView(R.id.agenda_list, R.id.agenda_empty)

                // Tapping the header or a row opens the app.
                val openApp = openAppPendingIntent(context)
                setOnClickPendingIntent(R.id.widget_title, openApp)
                setPendingIntentTemplate(R.id.agenda_list, openApp)
            }
            appWidgetManager.updateAppWidget(appWidgetId, views)
            appWidgetManager.notifyAppWidgetViewDataChanged(appWidgetId, R.id.agenda_list)
        }

        private fun openAppPendingIntent(context: Context): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            // MUTABLE so the collection can merge per-row fill-in intents into it.
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            return PendingIntent.getActivity(context, 0, intent, flags)
        }
    }
}
