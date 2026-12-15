package com.va1kyrie.myploomlite.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.va1kyrie.myploomlite.MainActivity
import com.va1kyrie.myploomlite.R
import com.va1kyrie.myploomlite.core.AppState
import com.va1kyrie.myploomlite.core.WidgetData

/** 2×2 小组件：缓存电量和上次确认的加热模式 */
class PloomWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        ids.forEach { id ->
            mgr.updateAppWidget(id, PloomWidget.render(ctx, R.layout.widget_2x2))
        }
    }
}

/** 4×1 小组件：设备名 + 电量 + 模式 */
class PloomWideWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        ids.forEach { id ->
            mgr.updateAppWidget(id, PloomWidget.render(ctx, R.layout.widget_4x1))
        }
    }
}

object PloomWidget {

    fun render(ctx: Context, layout: Int): RemoteViews {
        val (paired, battery, profile) = WidgetData.read(ctx)
        val device = WidgetData.deviceName(ctx).ifBlank { "Ploom 设备" }
        val views = RemoteViews(ctx.packageName, layout)
        val en = ctx.getSharedPreferences(AppState.PREFS, Context.MODE_PRIVATE)
            .getBoolean("langEn", false)

        views.setTextViewText(R.id.w_title, if (en) "LAST SYNC" else "上次同步")
        views.setTextViewText(R.id.w_battery, battery?.let { "$it%" } ?: "—")
        views.setTextViewText(
            R.id.w_profile,
            if (paired) profile ?: "—" else if (en) "No device" else "未配对"
        )
        if (layout == R.layout.widget_4x1) {
            views.setTextViewText(R.id.w_device, if (paired) device else if (en) "No device" else "未配对")
        } else {
            views.setProgressBar(R.id.w_progress, 100, battery ?: 0, false)
        }

        val intent = Intent(ctx, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pi = PendingIntent.getActivity(
            ctx, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_root, pi)
        views.setOnClickPendingIntent(R.id.w_battery, pi)
        return views
    }

    fun refreshAll(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx)
        listOf(
            ComponentName(ctx, PloomWidgetProvider::class.java) to R.layout.widget_2x2,
            ComponentName(ctx, PloomWideWidgetProvider::class.java) to R.layout.widget_4x1
        ).forEach { (comp, layout) ->
            val ids = mgr.getAppWidgetIds(comp)
            ids.forEach { id -> mgr.updateAppWidget(id, render(ctx, layout)) }
        }
    }
}
