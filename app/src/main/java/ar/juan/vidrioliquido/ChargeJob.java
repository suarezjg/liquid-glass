package ar.juan.vidrioliquido;

import android.app.job.JobParameters;
import android.app.job.JobService;

/** El sistema lo ejecuta cuando el telefono empieza a cargar. */
public class ChargeJob extends JobService {
    @Override
    public boolean onStartJob(JobParameters params) {
        GlassWidget.refresh(this);
        return false;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return false;
    }
}
