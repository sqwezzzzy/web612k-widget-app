package com.sqwezzzy.web612k

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.util.Calendar
import java.util.concurrent.Executors

class ScheduleWidgetProvider : AppWidgetProvider() {

    private val io = Executors.newSingleThreadExecutor()

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val cached = ScheduleRepository.parseLessons(ScheduleRepository.getCachedJson(context))
        appWidgetIds.forEach { id -> pushViews(context, appWidgetManager, id, cached, true) }

        io.execute {
            val (fresh, isCache) = ScheduleRepository.fetchAndCache(context)
            appWidgetIds.forEach { id -> pushViews(context, appWidgetManager, id, fresh, isCache) }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, ScheduleWidgetProvider::class.java))
            onUpdate(context, mgr, ids)
        }
    }

    companion object {
        const val ACTION_REFRESH = "com.sqwezzzy.web612k.ACTION_REFRESH"

        fun refreshAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, ScheduleWidgetProvider::class.java))
            val intent = Intent(context, ScheduleWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            }
            context.sendBroadcast(intent)
        }

        fun pushViews(
            context: Context,
            mgr: AppWidgetManager,
            widgetId: Int,
            lessons: List<LessonItem>,
            isCache: Boolean
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_schedule)

            val cal = Calendar.getInstance()
            val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

            val current = lessons.firstOrNull()
            val next = lessons.getOrNull(1)

            val prefix = if (isCache) "БЛИЖАЙШАЯ · КЭШ" else "БЛИЖАЙШАЯ ПАРА"
            views.setTextViewText(R.id.tv_status, prefix)
            views.setTextViewText(R.id.tv_now_title, current?.subject ?: "Пар нет")
            views.setTextViewText(
                R.id.tv_now_meta,
                listOfNotNull(
                    current?.room?.takeIf { it.isNotBlank() }?.let { "каб. \$it" },
                    current?.teacher?.takeIf { it.isNotBlank() }
                ).joinToString(" · ")
            )
            views.setTextViewText(R.id.tv_now_time, current?.time?.ifBlank { "10:15 – 11:50" } ?: "")
            views.setTextViewText(R.id.tv_countdown, if (nowMin > 710) "завершено" else "актуально")

            views.setTextViewText(R.id.tv_next_title, next?.subject ?: "Это последний урок")
            views.setTextViewText(
                R.id.tv_next_meta,
                listOfNotNull(
                    next?.room?.takeIf { it.isNotBlank() }?.let { "каб. \$it" },
                    next?.teacher?.takeIf { it.isNotBlank() }
                ).joinToString(" · ")
            )
            views.setTextViewText(R.id.tv_next_time, next?.time ?: "")

            val refreshIntent = Intent(context, ScheduleWidgetProvider::class.java).apply {
                action = ACTION_REFRESH
            }
            val pending = PendingIntent.getBroadcast(
                context,
                0,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_refresh, pending)

            mgr.updateAppWidget(widgetId, views)
        }
    }
}
