package app.pangyi.android.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import app.pangyi.android.MainActivity
import app.pangyi.android.R
import app.pangyi.android.core.EbbinghausEngine
import app.pangyi.android.core.OfflineDataRepository
import java.time.LocalDate

/**
 * Android-exclusive Interactive Home Screen App Widget:
 * displays today's Russian spotlight word (with stress) + Chinese gloss,
 * AND supports tapping "换一词 ›" right on the home screen to flip through 4,500+ words!
 */
class PangyiDailyWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_NEXT_WORD = "app.pangyi.android.widget.ACTION_NEXT_WORD"
        private const val PREF_NAME = "pangyi_widget_state"
        private const val KEY_OFFSET = "word_offset"
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_NEXT_WORD) {
            val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            val next = prefs.getInt(KEY_OFFSET, 0) + 1
            prefs.edit().putInt(KEY_OFFSET, next).apply()

            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, PangyiDailyWidgetProvider::class.java))
            onUpdate(context, manager, ids)
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val repo = OfflineDataRepository(context)
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val offset = prefs.getInt(KEY_OFFSET, 0).toLong()
        val spotlight = EbbinghausEngine.dailySpotlight(
            repo.coreLexicon.entries,
            todayEpochDay = LocalDate.now().toEpochDay() + offset
        )

        val wordText = spotlight?.stress?.ifBlank { spotlight.lemma } ?: "здра́вствуйте"
        val glossText = spotlight?.gloss ?: "您好（旁译俄语每日一词）"

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val launchPi = PendingIntent.getActivity(
            context,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val nextIntent = Intent(context, PangyiDailyWidgetProvider::class.java).apply {
            action = ACTION_NEXT_WORD
        }
        val nextPi = PendingIntent.getBroadcast(
            context,
            1,
            nextIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        for (widgetId in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_daily_word).apply {
                setTextViewText(R.id.widget_word, wordText)
                setTextViewText(R.id.widget_gloss, glossText)
                setOnClickPendingIntent(R.id.widget_root, launchPi)
                setOnClickPendingIntent(R.id.widget_next_btn, nextPi)
            }
            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }
}
