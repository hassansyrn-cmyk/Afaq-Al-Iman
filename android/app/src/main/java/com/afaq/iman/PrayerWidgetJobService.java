package com.afaq.iman;

import android.app.job.JobParameters;
import android.app.job.JobService;

public class PrayerWidgetJobService extends JobService {
    @Override
    public boolean onStartJob(JobParameters params) {
        PrayerWidgetProvider.updateExisting(getApplicationContext());
        return false;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return true;
    }
}
