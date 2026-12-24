package watch.toob.common.misc;

import android.app.Activity;
import android.app.Application;
import android.app.Application.ActivityLifecycleCallbacks;
import android.content.Context;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import watch.toob.common.utils.Utils;

import java.util.HashSet;
import java.util.Set;

public final class MasterLock {
    private static final long VISIT_END_DELAY_MS = 5_000;
    private static final Set<Integer> sStartedActivities = new HashSet<>();
    private static final Runnable sEndVisit = MasterLock::endVisitIfLeft;
    private static boolean sIsWatching;
    private static boolean sIsAccepted;
    private static boolean sIsVisitAccepted;

    private MasterLock() {
    }

    public static boolean isAccepted() {
        return sIsAccepted || sIsVisitAccepted;
    }

    public static void accept() {
        sIsAccepted = true;
        sIsVisitAccepted = false;
    }

    public static void acceptVisit(Context context) {
        watch(context);
        sIsVisitAccepted = true;
        Utils.postDelayed(sEndVisit, VISIT_END_DELAY_MS);
    }

    public static void keepVisit() {
        if (sIsVisitAccepted) {
            accept();
        }
    }

    public static void close() {
        sIsAccepted = false;
        sIsVisitAccepted = false;
    }

    private static void endVisitIfLeft() {
        if (sStartedActivities.isEmpty()) {
            sIsVisitAccepted = false;
        }
    }

    private static void watch(Context context) {
        if (sIsWatching) {
            return;
        }

        sIsWatching = true;

        ((Application) context.getApplicationContext()).registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            @Override
            public void onActivityStarted(@NonNull Activity activity) {
                sStartedActivities.add(System.identityHashCode(activity));
            }

            @Override
            public void onActivityStopped(@NonNull Activity activity) {
                sStartedActivities.remove(System.identityHashCode(activity));

                if (sIsVisitAccepted && sStartedActivities.isEmpty()) {
                    Utils.postDelayed(sEndVisit, VISIT_END_DELAY_MS);
                }
            }

            @Override
            public void onActivityCreated(@NonNull Activity activity, @Nullable Bundle savedInstanceState) {
            }

            @Override
            public void onActivityResumed(@NonNull Activity activity) {
            }

            @Override
            public void onActivityPaused(@NonNull Activity activity) {
            }

            @Override
            public void onActivitySaveInstanceState(@NonNull Activity activity, @NonNull Bundle outState) {
            }

            @Override
            public void onActivityDestroyed(@NonNull Activity activity) {
            }
        });
    }
}
