package watch.toob.sharedutils.locale;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import watch.toob.sharedutils.mylogger.Log;
import watch.toob.sharedutils.prefs.GlobalPreferences;

import java.util.Arrays;
import java.util.Locale;
import java.util.StringTokenizer;

public class LocaleUpdater {
    private static final String TAG = LocaleUpdater.class.getSimpleName();
    private static Locale sCachedLocale;
    private final GlobalPreferences mPrefs;
    private final Context mContext;
    private static final String[] LANG_COUNTRY_CODES = {
            "zh_TW",
            "zh_HK",
            "pt_BR",
            "es_MX",
            "es_AR",
            "fr_CA",
            "de_CH"
    };

    public LocaleUpdater(Context context) {
        mContext = context;
        mPrefs = GlobalPreferences.instance(context);
    }

    public void update() {
        String locale = getUpdatedLocale();

        Log.d(TAG, "Updating locale to " + locale);

        LocaleUpdaterHelper.forceLocale(mContext, locale);
    }

    private String getUpdatedLocale() {
        try {
            return createLocale();
        } catch (NullPointerException e) {
            e.printStackTrace();
        }

        return null;
    }

    public String getPreferredBrowserLocale() {
        String locale = getPreferredLanguage();

        if (locale == null || locale.isEmpty()) {
            locale = LocaleUpdaterHelper.getDefaultLocale();
        }

        return locale.replace("_", "-").toLowerCase();
    }

    public String getPreferredLanguage() {
        String language = mPrefs.getPreferredLanguage();

        return language != null ? language : "";
    }

    public void setPreferredLanguage(String langCode) {
        mPrefs.setPreferredLanguage(langCode);
    }

    public String getPreferredCountry() {
        String country = mPrefs.getPreferredCountry();
        return country != null ? country : "";
    }

    public void setPreferredCountry(String countryCode) {
        mPrefs.setPreferredCountry(countryCode);
    }

    private String createLocale() {
        String langCode = getPreferredLanguage();
        String countryCode = getPreferredCountry();

        boolean isLangCodeEmpty = langCode == null || langCode.isEmpty();
        boolean isCountryCodeEmpty = countryCode == null || countryCode.isEmpty();

        if (!isLangCodeEmpty) {
            if (Arrays.asList(LANG_COUNTRY_CODES).contains(langCode)) {
                return langCode;
            }
        }

        if (isLangCodeEmpty && isCountryCodeEmpty) {
            return null;
        }

        Locale currentLocale = null;

        if (isLangCodeEmpty || isCountryCodeEmpty) {
            currentLocale = LocaleContextWrapper.getSystemLocale();

            if (currentLocale == null) {
                currentLocale = LocaleUtility.getCurrentLocale(mContext);
            }
        }

        if (isLangCodeEmpty) {
            langCode = currentLocale.getLanguage();
        } else {
            StringTokenizer tokenizer = new StringTokenizer(langCode, "_");
            langCode = tokenizer.nextToken();
        }

        if (isCountryCodeEmpty) {
            countryCode = currentLocale.getCountry();
        } else {
            StringTokenizer tokenizer = new StringTokenizer(countryCode, "_");
            countryCode = tokenizer.nextToken();
            if (tokenizer.hasMoreTokens()) {
                countryCode = tokenizer.nextToken();
            }
        }

        return String.format("%s_%s", langCode, countryCode);
    }

    public static Locale getSavedLocale(Context context) {
        if (sCachedLocale == null) {
            LocaleUpdater updater = new LocaleUpdater(context);
            String langCode = updater.getUpdatedLocale();
            sCachedLocale = LocaleUpdaterHelper.parseLangCode(langCode);
        }

        return sCachedLocale != null ? sCachedLocale : LocaleContextWrapper.getSystemLocale();
    }

    @SuppressWarnings("deprecation")
    public static void applySavedLocale(Context context) {
        if (context == null) {
            return;
        }

        Locale newLocale = LocaleUpdater.getSavedLocale(context);

        if (newLocale == null) {
            return;
        }

        Resources res = context.getResources();

        if (res == null) {
            return;
        }

        LocaleContextWrapper.setDefaultLocale(newLocale);

        Configuration configuration = new Configuration(res.getConfiguration());

        configuration.setLocale(newLocale);
        res.updateConfiguration(configuration, res.getDisplayMetrics());
    }

    public static void clearCache() {
        sCachedLocale = null;
    }
}
