package com.afaq.iman;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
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
import android.os.Bundle;
import android.os.SystemClock;
import android.text.format.DateFormat;
import android.util.DisplayMetrics;
import android.view.View;
import android.widget.RemoteViews;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Date;

public class PrayerWidgetProvider extends AppWidgetProvider {
    private static final String PREFS_NAME = "afaq_widget";
    private static final String ACTION_REFRESH = "com.afaq.iman.WIDGET_NEXT_PRAYER";
    private static final String ACTION_EXACT_ALARM_CHANGED = "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED";
    private static final int REQ_PRIMARY_ALARM = 7301;
    private static final int REQ_BACKUP_ALARM = 7302;
    private static final int JOB_ID_NEXT_PRAYER = 7310;
    private static final int JOB_ID_PERIODIC = 7311;
    private static final long PERIODIC_INTERVAL_MS = 15L * 60L * 1000L;

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        updateAll(c, ids);
    }

    @Override
    public void onEnabled(Context c) {
        super.onEnabled(c);
        updateExisting(c);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int appWidgetId, Bundle newOptions) {
        super.onAppWidgetOptionsChanged(c, m, appWidgetId, newOptions);
        updateAll(c, new int[]{appWidgetId});
    }

    @Override
    public void onDisabled(Context c) {
        super.onDisabled(c);
        cancelScheduledRefreshes(c);
    }

    @Override
    public void onReceive(Context c, Intent i) {
        super.onReceive(c, i);
        String action = i != null ? i.getAction() : null;
        if (ACTION_REFRESH.equals(action)
                || Intent.ACTION_TIME_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action)
                || Intent.ACTION_DATE_CHANGED.equals(action)
                || Intent.ACTION_LOCALE_CHANGED.equals(action)
                || ACTION_EXACT_ALARM_CHANGED.equals(action)) {
            updateExisting(c);
        }
    }

    public static void updateExisting(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, PrayerWidgetProvider.class));
        if (ids == null || ids.length == 0) {
            cancelScheduledRefreshes(c);
            return;
        }
        updateAll(c, ids);
    }

    public static void updateAll(Context context, int[] ids) {
        if (ids == null || ids.length == 0) return;

        SharedPreferences p = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String prayer = p.getString("prayer", "الفجر");
        long target = p.getLong("target", 0L);
        String hijri = p.getString("hijri", null);
        String raw = p.getString("schedule", "[]");
        long now = System.currentTimeMillis();

        boolean hasFuture = false;
        long bestTarget = Long.MAX_VALUE;
        try {
            JSONArray items = new JSONArray(raw);
            for (int i = 0; i < items.length(); i++) {
                JSONObject item = items.getJSONObject(i);
                long candidate = item.getLong("target");
                if (candidate > now + 2000L && candidate < bestTarget) {
                    bestTarget = candidate;
                    prayer = item.getString("prayer");
                    target = candidate;
                    if (item.has("hijri") && !item.isNull("hijri")) {
                        String itemHijri = item.optString("hijri", "");
                        if (!itemHijri.trim().isEmpty()) {
                            hijri = itemHijri;
                        }
                    }
                    hasFuture = true;
                }
            }
        } catch (Exception ignored) {}

        if (!hasFuture && target > now + 2000L) {
            hasFuture = true;
        }

        SharedPreferences.Editor editor = p.edit()
                .putString("prayer", prayer)
                .putLong("target", target);
        if (hijri != null) {
            editor.putString("hijri", hijri);
        }
        editor.apply();

        String city = p.getString("city", "أبوظبي");
        Bitmap titleBmp = renderArabicTextBitmap(context, "آفاق الإيمان", 17f, 0xFFFFFFFF);
        Bitmap nextLabelBmp = renderArabicTextBitmap(context, "الصلاة القادمة", 11f, 0xE6FFFFFF);
        Bitmap countdownLabelBmp = renderArabicTextBitmap(context, "الوقت المتبقي", 10.5f, 0xE6FFFFFF);

        Bitmap prayerBmp;
        String prayerTimeText;
        long chronometerBase;
        String chronometerFormat;
        boolean chronometerStarted;

        if (hasFuture) {
            long remaining = Math.max(0L, target - now);
            chronometerBase = SystemClock.elapsedRealtime() + remaining;
            chronometerFormat = null;
            chronometerStarted = true;
            prayerTimeText = "• " + DateFormat.getTimeFormat(context).format(new Date(target));
            prayerBmp = renderArabicTextBitmap(context, prayer, 23f, 0xFFFFFFFF);
        } else {
            chronometerBase = SystemClock.elapsedRealtime();
            chronometerFormat = "00:00";
            chronometerStarted = false;
            prayerTimeText = "";
            prayerBmp = renderArabicTextBitmap(context, "افتح التطبيق", 18f, 0xFFFFFFFF);
        }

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
            views.setTextViewText(R.id.widget_prayer_time, prayerTimeText);
            views.setImageViewBitmap(R.id.widget_countdown_label_img, countdownLabelBmp);
            views.setChronometer(R.id.widget_countdown, chronometerBase, chronometerFormat, chronometerStarted);
            Intent open = new Intent(context, MainActivity.class);
            PendingIntent click = PendingIntent.getActivity(context, id, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            views.setOnClickPendingIntent(R.id.widget_root, click);
            AppWidgetManager.getInstance(context).updateAppWidget(id, views);
        }

        if (hasFuture) {
            scheduleRefresh(context, target, now);
        } else {
            cancelOneShotRefreshes(context);
            ensurePeriodicWatchdog(context);
        }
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

    private static PendingIntent refreshIntent(Context c, int requestCode) {
        Intent i = new Intent(c, PrayerWidgetProvider.class).setAction(ACTION_REFRESH);
        return PendingIntent.getBroadcast(c, requestCode, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static void scheduleAlarmAt(AlarmManager alarm, long at, PendingIntent pi) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarm.canScheduleExactAlarms()) {
                alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            } else {
                alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            }
        } else {
            alarm.setExact(AlarmManager.RTC_WAKEUP, at, pi);
        }
    }

    private static void scheduleRefresh(Context c, long target, long now) {
        AlarmManager alarm = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (alarm != null) {
            scheduleAlarmAt(alarm, target, refreshIntent(c, REQ_PRIMARY_ALARM));
            scheduleAlarmAt(alarm, target + 60_000L, refreshIntent(c, REQ_BACKUP_ALARM));
        }

        JobScheduler scheduler = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (scheduler != null) {
            long latency = Math.max(1000L, target - now);
            long deadline = Math.max(5000L, latency + 30_000L);
            JobInfo nextJob = new JobInfo.Builder(JOB_ID_NEXT_PRAYER, new ComponentName(c, PrayerWidgetJobService.class))
                    .setMinimumLatency(latency)
                    .setOverrideDeadline(deadline)
                    .setPersisted(true)
                    .build();
            scheduler.schedule(nextJob);
        }

        ensurePeriodicWatchdog(c);
    }

    private static void ensurePeriodicWatchdog(Context c) {
        JobScheduler scheduler = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (scheduler == null) return;
        if (scheduler.getPendingJob(JOB_ID_PERIODIC) == null) {
            JobInfo periodicJob = new JobInfo.Builder(JOB_ID_PERIODIC, new ComponentName(c, PrayerWidgetJobService.class))
                    .setPeriodic(PERIODIC_INTERVAL_MS)
                    .setPersisted(true)
                    .build();
            scheduler.schedule(periodicJob);
        }
    }

    private static void cancelOneShotRefreshes(Context c) {
        AlarmManager alarm = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (alarm != null) {
            alarm.cancel(refreshIntent(c, REQ_PRIMARY_ALARM));
            alarm.cancel(refreshIntent(c, REQ_BACKUP_ALARM));
        }
        JobScheduler scheduler = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (scheduler != null) {
            scheduler.cancel(JOB_ID_NEXT_PRAYER);
        }
    }

    private static void cancelScheduledRefreshes(Context c) {
        cancelOneShotRefreshes(c);
        JobScheduler scheduler = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (scheduler != null) {
            scheduler.cancel(JOB_ID_PERIODIC);
        }
    }
}
