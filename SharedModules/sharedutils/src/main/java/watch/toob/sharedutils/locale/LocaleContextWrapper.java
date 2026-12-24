package watch.toob.sharedutils.locale;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.Build.VERSION;
import android.os.LocaleList;
import android.util.DisplayMetrics;

import java.util.Locale;

public class LocaleContextWrapper extends ContextWrapper {
    private static Locale sSystemLocale;
    private static Locale sAppliedLocale;

    public LocaleContextWrapper(Context base) {
        super(base);
    }

    public static Locale getSystemLocale() {
        if (sAppliedLocale != null) {
            rememberSystemLocale();
        }

        return sSystemLocale;
    }

    private static void rememberSystemLocale() {
        Locale current = Locale.getDefault();

        if (!current.equals(sAppliedLocale)) {
            sSystemLocale = current;
        }
    }

    static void setDefaultLocale(Locale newLocale) {
        rememberSystemLocale();
        sAppliedLocale = newLocale;

        if (VERSION.SDK_INT >= 24) {
            LocaleList.setDefault(new LocaleList(newLocale));
        } else {
            Locale.setDefault(newLocale);
        }
    }

    public static Context wrap(Context context, Locale newLocale) {
        return wrap(context, newLocale, null);
    }
    
    public static Context wrap(Context context, Locale newLocale, DisplayMetrics customMetrics) {
        if (newLocale == null) {
            return context;
        }

        Resources res = context.getResources();

        if (res == null) {
            return context;
        }

        Configuration configuration = new Configuration(res.getConfiguration());

        if (customMetrics != null) {
            configuration.densityDpi = (int) (customMetrics.density * 160);
        }

        setDefaultLocale(newLocale);

        if (VERSION.SDK_INT >= 24) {
            configuration.setLocale(newLocale);
            configuration.setLocales(new LocaleList(newLocale));

            context = context.createConfigurationContext(configuration);
        } else if (VERSION.SDK_INT >= 17) {
            configuration.setLocale(newLocale);
            context = context.createConfigurationContext(configuration);
        } else {
            configuration.locale = newLocale;
            res.updateConfiguration(configuration, res.getDisplayMetrics());
        }

        return new ContextWrapper(context);
    }

    public static void applySavedLocale(Context context, Locale newLocale, DisplayMetrics customMetrics) {
        if (context == null) {
            return;
        }

        if (newLocale == null) {
            return;
        }

        Resources res = context.getResources();

        if (res == null) {
            return;
        }

        Configuration configuration = res.getConfiguration();

        if (customMetrics != null) {
            configuration.densityDpi = (int) (customMetrics.density * 160);
        }

        configuration.locale = newLocale;
        res.updateConfiguration(configuration, res.getDisplayMetrics());
    }
}
