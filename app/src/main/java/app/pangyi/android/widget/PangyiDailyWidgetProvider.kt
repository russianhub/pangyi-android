package app.pangyi.android.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import app.pangyi.android.MainActivity
import app.pangyi.android.R
import app.pangyi.android.core.EbbinghausEngine
import app.pangyi.android.core.OfflineDataRepository

/**
 * Android-exclusive Home Screen App Widget:
 * displays today's Russian spotlight word (with stress) and Chinese meaning,
 * tapping anywhere launches Pangyi directly.
 */
class PangyiDailyWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val repo = OfflineDataRepository(context)
        val spotlight = EbbinghausEngine.dailySpotlight(repo.coreLexicon.entries)

        val wordText = spotlight?.stress?.ifBlank { spotlight.lemma } ?: "здра́вствуйте"
        val glossText = spotlight?.gloss ?: "您好（旁译俄语每日一词）"

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        for (widgetId in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_daily_word).apply {
                setTextViewText(R.id.widget_word, wordText)
                setTextViewText(R.id.widget_gloss, glossText)
                setOnClickPendingIntent(R.id.widget_root, pendingIntent)
            }
            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }
}
