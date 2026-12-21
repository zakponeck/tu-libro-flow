package com.zakponeck.tulibroflow;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.widget.RemoteViews;

/** Widget «Continuar leyendo» de Tu Libro Flow. */
public class ContinueWidget extends AppWidgetProvider {
    @Override public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        for (int id : ids) updateOne(ctx, mgr, id);
    }
    static void updateAll(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, ContinueWidget.class));
        for (int id : ids) updateOne(ctx, mgr, id);
    }
    private static void updateOne(Context ctx, AppWidgetManager mgr, int id) {
        SharedPreferences p = ctx.getSharedPreferences("tulibroflow", Context.MODE_PRIVATE);
        String title = p.getString("widgetTitle", "Toca para abrir tu biblioteca");
        int progress = p.getInt("widgetProgress", 0);
        RemoteViews views = new RemoteViews(ctx.getPackageName(), R.layout.widget_continue);
        views.setTextViewText(R.id.widget_title, title);
        views.setTextViewText(R.id.widget_progress,
                progress > 0 ? "▶ Continuar leyendo · " + progress + "%" : "📚 Tu Libro Flow");
        Intent open = new Intent(ctx, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(ctx, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.widget_root, pi);
        mgr.updateAppWidget(id, views);
    }
}
