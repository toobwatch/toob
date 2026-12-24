package watch.toob.common.app.presenters.settings;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.Build.VERSION;
import watch.toob.googlecommon.common.locale.LocaleManager;
import watch.toob.sharedutils.helpers.Helpers;
import watch.toob.sharedutils.locale.LocaleUpdater;
import watch.toob.sharedutils.locale.LocaleUtility;
import watch.toob.common.R;
import watch.toob.common.app.models.playback.ui.OptionItem;
import watch.toob.common.app.models.playback.ui.UiOptionItem;
import watch.toob.common.app.presenters.AppDialogPresenter;
import watch.toob.common.app.presenters.base.BasePresenter;

import java.text.Collator;
import java.util.AbstractMap.SimpleEntry;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;

public class LanguageSettingsPresenter extends BasePresenter<Void> {
    private final LocaleUpdater mLangUpdater;

    public LanguageSettingsPresenter(Context context) {
        super(context);
        mLangUpdater = new LocaleUpdater(context);
    }

    public static LanguageSettingsPresenter instance(Context context) {
        return new LanguageSettingsPresenter(context);
    }

    public void show() {
        AppDialogPresenter settingsPresenter = AppDialogPresenter.instance(getContext());

        appendLanguageCategory(settingsPresenter);
        appendCountryCategory(settingsPresenter);

        settingsPresenter.showDialog(getContext().getString(R.string.settings_language_country));
    }

    private void applyLocale() {
        LocaleUpdater.clearCache();
        LocaleManager.unhold();
    }

    private void appendLanguageCategory(AppDialogPresenter settingsPresenter) {
        Map<String, String> languages = getSupportedLanguages();
        String language = mLangUpdater.getPreferredLanguage();
        String languageTitle = "";

        List<OptionItem> options = new ArrayList<>();

        for (Entry<String, String> entry : languages.entrySet()) {
            if (entry.getValue().equals(language)) {
                languageTitle = String.format(" (%s)", entry.getKey());
            }

            options.add(UiOptionItem.from(
                    entry.getKey(),
                    option -> {
                        mLangUpdater.setPreferredLanguage(entry.getValue());
                        applyLocale();
                    },
                    entry.getValue().equals(language)));
        }

        settingsPresenter.appendRadioCategory(
                getContext().getString(R.string.dialog_select_language) + languageTitle, options);
    }

    private void appendCountryCategory(AppDialogPresenter settingsPresenter) {
        Map<String, String> countries = getSupportedCountries();
        String country = mLangUpdater.getPreferredCountry();
        String countryTitle = "";

        List<OptionItem> options = new ArrayList<>();

        for (Entry<String, String> entry : countries.entrySet()) {
            if (entry.getValue().equals(country)) {
                countryTitle = String.format(" (%s)", entry.getKey());
            }

            options.add(UiOptionItem.from(
                    entry.getKey(),
                    option -> {
                        mLangUpdater.setPreferredCountry(entry.getValue());
                        applyLocale();
                    },
                    entry.getValue().equals(country)));
        }

        settingsPresenter.appendRadioCategory(
                getContext().getString(R.string.dialog_select_country) + countryTitle, options);
    }

    private Map<String, String> getSupportedLanguages() {
        LinkedHashMap<String, String> map = new LinkedHashMap<>();
        Locale systemLocale = getSystemLocale();
        map.put(defaultTitle(systemLocale.getDisplayLanguage(systemLocale)), "");
        String[] languages = getContext().getResources().getStringArray(R.array.supported_languages);
        for (int i = 0; i < languages.length; i++) {
            languages[i] = useOwnName(languages[i]);
        }
        return Helpers.getMap(Helpers.sortNatural(languages), "|", map);
    }

    private String defaultTitle(String name) {
        String title = getContext().getResources().getString(R.string.default_lang);

        return name.isEmpty() ? title : title + " - " + Character.toTitleCase(name.charAt(0)) + name.substring(1);
    }

    private static Locale getSystemLocale() {
        Configuration configuration = Resources.getSystem().getConfiguration();

        return VERSION.SDK_INT >= 24 ? configuration.getLocales().get(0) : configuration.locale;
    }

    private static String useOwnName(String item) {
        int delim = item.indexOf('|');
        String name = item.substring(0, delim);
        String code = item.substring(delim + 1);
        Locale locale = new Locale(code.split("_")[0]);

        if (!name.equals(locale.getDisplayLanguage(Locale.ENGLISH))) {
            return item;
        }

        String ownName = locale.getDisplayLanguage(locale);

        return ownName.isEmpty() ? item : Character.toTitleCase(ownName.charAt(0)) + ownName.substring(1) + "|" + code;
    }

    private Map<String, String> getSupportedCountries() {
        LinkedHashMap<String, String> map = new LinkedHashMap<>();
        Locale appLocale = LocaleUtility.getCurrentLocale(getContext());
        map.put(defaultTitle(getSystemLocale().getDisplayCountry(appLocale)), "");
        List<Entry<String, String>> countries = new ArrayList<>();
        for (String item : getContext().getResources().getStringArray(R.array.supported_countries)) {
            int delim = item.indexOf('|');
            String code = item.substring(delim + 1);
            countries.add(new SimpleEntry<>(countryName(item.substring(0, delim), code, appLocale), code));
        }

        Collator collator = Collator.getInstance(appLocale);
        Collections.sort(countries, (first, second) -> collator.compare(first.getKey(), second.getKey()));

        for (Entry<String, String> entry : countries) {
            map.put(entry.getKey(), entry.getValue());
        }

        return map;
    }

    private String countryName(String listedName, String code, Locale appLocale) {
        if (code.equals("GB-SCT")) {
            return getContext().getString(R.string.toob_country_scotland);
        }

        String[] parts = code.split("_");
        String region = parts[parts.length - 1].equals("HY") ? "AM" : parts[parts.length - 1];
        String name = new Locale("", region).getDisplayCountry(appLocale);

        if (name.isEmpty() || name.equals(region)) {
            return listedName;
        }

        return parts.length > 1 ? name + " (" + new Locale(parts[0]).getDisplayLanguage(appLocale) + ")" : name;
    }
}
