package com.example.phonesmooth

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

class HealthWidget : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (id in appWidgetIds) render(context, appWidgetManager, id)
    }

    companion object {
        fun updateAll(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, HealthWidget::class.java))
            for (id in ids) render(ctx, mgr, id)
        }

        private fun render(ctx: Context, mgr: AppWidgetManager, id: Int) {
            val lastUnused = Prefs.lastUnused(ctx)
            val score = Utils.healthScore(ctx, if (lastUnused >= 0) lastUnused else null)
            val st = Utils.storage()

            val views = RemoteViews(ctx.packageName, R.layout.widget_health)
            views.setTextViewText(R.id.wTitle, ctx.getString(R.string.widget_title))
            views.setTextViewText(R.id.wScore, score.toString())
            views.setTextViewText(
                R.id.wStorage,
                ctx.getString(R.string.widget_storage, Utils.fmt(ctx, st.free))
            )
            views.setProgressBar(R.id.wBar, 100, st.usedPct, false)

            val open = PendingIntent.getActivity(
                ctx, 0, Intent(ctx, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            views.setOnClickPendingIntent(R.id.widgetRoot, open)
            mgr.updateAppWidget(id, views)
        }
    }
}
