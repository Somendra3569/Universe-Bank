package com.somendraadithya.infinitymoney;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

/** A second way to be on time: some phones hold back alarms but still run jobs. */
public class Heartbeat extends JobService {
    private static final int ID = 1;

    static void start(Context c) {
        JobScheduler jobs = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (jobs.getPendingJob(ID) != null) return;
        jobs.schedule(new JobInfo.Builder(ID, new ComponentName(c, Heartbeat.class))
                .setPeriodic(30 * 60 * 1000L).setPersisted(true).build());
    }

    static void stop(Context c) {
        ((JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE)).cancel(ID);
    }

    @Override
    public boolean onStartJob(JobParameters p) {
        Abundance.tick(this);
        return false;
    }

    @Override
    public boolean onStopJob(JobParameters p) {
        return false;
    }
}
