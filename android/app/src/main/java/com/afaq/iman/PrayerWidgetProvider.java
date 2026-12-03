package com.afaq.iman;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Build;
import android.os.SystemClock;
import android.text.format.DateFormat;
import android.util.DisplayMetrics;
import android.view.View;
import android.widget.RemoteViews;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class PrayerWidgetProvider extends AppWidgetProvider {
    private static final String PREFS_NAME = "afaq_widget";
    private static final String ACTION_REFRESH = "com.afaq.iman.WIDGET_NEXT_PRAYER";

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { updateAll(c, ids); }
    @Override public void onEnabled(Context c) { super.onEnabled(c); updateExisting(c); }
    @Override public void onReceive(Context c, Intent i) {
        super.onReceive(c, i);
        if (ACTION_REFRESH.equals(i.getAction()) || Intent.ACTION_TIME_CHANGED.equals(i.getAction()) || Intent.ACTION_TIMEZONE_CHANGED.equals(i.getAction()) || Intent.ACTION_DATE_CHANGED.equals(i.getAction())) updateExisting(c);
    }

    private static void updateExisting(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        updateAll(c, m.getAppWidgetIds(new ComponentName(c, PrayerWidgetProvider.class)));
    }

    public static void updateAll(Context context, int[] ids) {
        SharedPreferences p = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String prayer = p.getString("prayer", "الفجر");
        long target = p.getLong("target", System.currentTimeMillis());
        String raw = p.getString("schedule", "[]");
        long now = System.currentTimeMillis();
        List<PrayerSchedule.Entry> schedule = new ArrayList<>();
        try {
            JSONArray items = new JSONArray(raw);
            for (int i = 0; i < items.length(); i++) {
                JSONObject item = items.getJSONObject(i);
                schedule.add(new PrayerSchedule.Entry(item.getString("prayer"), item.getLong("target")));
            }
        } catch (Exception ignored) {}
        PrayerSchedule.Entry upcoming = PrayerSchedule.findNext(schedule, now);
        if (upcoming != null) {
            prayer = upcoming.prayer;
            target = upcoming.target;
        } else if (target <= now) {
            prayer = "—";
            target = 0L;
        }
        boolean hasUpcomingPrayer = target > now;
        p.edit().putString("prayer", prayer).putLong("target", target).apply();
        long remaining = hasUpcomingPrayer ? target - now : 0L;
        long base = SystemClock.elapsedRealtime() + remaining;
        String city = p.getString("city", "أبوظبي");
        String hijri = p.getString("hijri", null);
        String prayerTime = hasUpcomingPrayer ? DateFormat.getTimeFormat(context).format(new Date(target)) : "—";

        Bitmap titleBmp = renderArabicTextBitmap(context, "آفاق الإيمان", 17f, 0xFFFFFFFF);
        Bitmap nextLabelBmp = renderArabicTextBitmap(context, "الصلاة القادمة", 11f, 0xE6FFFFFF);
        Bitmap prayerBmp = renderArabicTextBitmap(context, prayer, 23f, 0xFFFFFFFF);
        Bitmap countdownLabelBmp = renderArabicTextBitmap(context, "الوقت المتبقي", 10.5f, 0xE6FFFFFF);

        for (int id : ids) {
            RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_prayer);
            views.setImageViewBitmap(R.id.widget_title_img, titleBmp);
            views.setTextViewText(R.id.widget_city, city);
            if (hijri != null && !hijri.trim().isEmpty()) {
                views.setViewVisibility(R.id.widget_hijri, View.VISIBLE);
                views.setTextViewText(R.id.widget_hijri, hijri);
            } else {
                views.setViewVisibility(R.id.widget_hijri, View.GONE);
            }
            views.setImageViewBitmap(R.id.widget_next_label_img, nextLabelBmp);
            views.setImageViewBitmap(R.id.widget_prayer_img, prayerBmp);
            views.setTextViewText(R.id.widget_prayer_time, "• " + prayerTime);
            views.setImageViewBitmap(R.id.widget_countdown_label_img, countdownLabelBmp);
            if (hasUpcomingPrayer) {
                views.setViewVisibility(R.id.widget_countdown, View.VISIBLE);
                views.setViewVisibility(R.id.widget_countdown_fallback, View.GONE);
                views.setChronometer(R.id.widget_countdown, base, null, true);
            } else {
                views.setViewVisibility(R.id.widget_countdown, View.GONE);
                views.setViewVisibility(R.id.widget_countdown_fallback, View.VISIBLE);
                views.setTextViewText(R.id.widget_countdown_fallback, "––:––:––");
            }
            Intent open = new Intent(context, MainActivity.class);
            PendingIntent click = PendingIntent.getActivity(context, id, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            views.setOnClickPendingIntent(R.id.widget_root, click);
            AppWidgetManager.getInstance(context).updateAppWidget(id, views);
        }
        if (ids.length > 0 && hasUpcomingPrayer) scheduleRefresh(context, target);
        else cancelRefresh(context);
    }

    private static Bitmap renderArabicTextBitmap(Context context, String text, float textSizeSp, int color) {
        if (text == null || text.trim().isEmpty()) {
            return Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888);
        }
        DisplayMetrics dm = context.getResources().getDisplayMetrics();
        float scale = Math.min(dm.scaledDensity, dm.density * 1.1f);
        float textSizePx = textSizeSp * scale;
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        paint.setTextSize(textSizePx);
        paint.setColor(color);
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setShadowLayer(2.5f * dm.density, 0f, 1f * dm.density, 0xA6000000);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Typeface tf = context.getResources().getFont(R.font.reem_kufi_semibold);
                if (tf != null) paint.setTypeface(tf);
            }
        } catch (Exception ignored) {}

        Paint.FontMetrics fm = paint.getFontMetrics();
        float padX = 3f * dm.density;
        float padY = 2f * dm.density;
        int width = Math.max(1, (int) Math.ceil(paint.measureText(text) + padX * 2f));
        int height = Math.max(1, (int) Math.ceil((fm.bottom - fm.top) + padY * 2f));
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawText(text, padX, -fm.top + padY, paint);
        return bitmap;
    }

    private static PendingIntent refreshIntent(Context c) {
        Intent i = new Intent(c, PrayerWidgetProvider.class).setAction(ACTION_REFRESH);
        return PendingIntent.getBroadcast(c, 7301, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
    private static void cancelRefresh(Context c) {
        AlarmManager alarm = (AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
        if (alarm != null) alarm.cancel(refreshIntent(c));
    }
    private static void scheduleRefresh(Context c, long at) {
        AlarmManager alarm = (AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
        if (alarm == null) return;
        PendingIntent pi = refreshIntent(c);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarm.canScheduleExactAlarms()) alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            else alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        } else alarm.setExact(AlarmManager.RTC_WAKEUP, at, pi);
    }
}
