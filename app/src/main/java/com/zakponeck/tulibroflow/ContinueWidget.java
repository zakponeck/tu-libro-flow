package com.zakponeck.tulibroflow;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.view.View;
import android.widget.RemoteViews;

import java.io.File;

/**
 * Widget «Continuar leyendo» de Tu Libro Flow.
 * Modo horizontal con portada cuando el widget es ancho; la portada se
 * vuelve a leer del archivo en cada actualización para que no quede vieja.
 */
public class ContinueWidget extends AppWidgetProvider {
    @Override public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        for (int id : ids) updateOne(ctx, mgr, id);
    }

    @Override public void onAppWidgetOptionsChanged(Context ctx, AppWidgetManager mgr,
                                                  int id, Bundle newOptions) {
        updateOne(ctx, mgr, id);
    }

    static void updateAll(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, ContinueWidget.class));
        for (int id : ids) updateOne(ctx, mgr, id);
    }

    private static void updateOne(Context ctx, AppWidgetManager mgr, int id) {
        SharedPreferences p = ctx.getSharedPreferences("tulibroflow", Context.MODE_PRIVATE);
        String title = p.getString("widgetTitle", "Toca para abrir tu biblioteca");
        String author = p.getString("widgetAuthor", "");
        String coverPath = p.getString("widgetCover", "");
        int progress = p.getInt("widgetProgress", 0);

        Bundle opts = mgr.getAppWidgetOptions(id);
        int minW = opts == null ? 0 : opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
        int minH = opts == null ? 0 : opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0);
        boolean horizontal = minW >= 220 || (minW > 0 && minH > 0 && minW >= minH * 2);

        RemoteViews views = new RemoteViews(ctx.getPackageName(),
                horizontal ? R.layout.widget_continue_horizontal : R.layout.widget_continue);
        views.setTextViewText(R.id.widget_title, title);
        String sub = progress > 0 ? "▶ Continuar leyendo · " + progress + "%" : "📚 Tu Libro Flow";
        if (author != null && !author.isEmpty()) sub = author + "\n" + sub;
        views.setTextViewText(R.id.widget_progress, sub);
        views.setProgressBar(R.id.widget_bar, 100, Math.max(0, Math.min(100, progress)), false);

        Bitmap cover = decodeCover(coverPath);
        if (cover != null) {
            views.setImageViewBitmap(R.id.widget_cover, cover);
            views.setViewVisibility(R.id.widget_cover, View.VISIBLE);
        } else {
            views.setViewVisibility(R.id.widget_cover, View.GONE);
        }

        Intent open = new Intent(ctx, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(ctx, id, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.widget_root, pi);
        mgr.updateAppWidget(id, views);
    }

    private static Bitmap decodeCover(String path) {
        if (path == null || path.isEmpty()) return null;
        File f = new File(path);
        if (!f.exists()) return null;
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, o);
            int sample = 1;
            while (o.outWidth / (sample * 2) >= 240 && o.outHeight / (sample * 2) >= 340) sample *= 2;
            o.inJustDecodeBounds = false;
            o.inSampleSize = sample;
            return BitmapFactory.decodeFile(path, o);
        } catch (Exception e) {
            return null;
        }
    }
}
