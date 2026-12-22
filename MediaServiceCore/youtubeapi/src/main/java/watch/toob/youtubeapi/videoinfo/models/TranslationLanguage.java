package watch.toob.youtubeapi.videoinfo.models;

import androidx.annotation.NonNull;

import watch.toob.sharedutils.helpers.Helpers;
import watch.toob.googlecommon.common.converters.jsonpath.JsonPath;
import watch.toob.googlecommon.common.models.V2.TextItem;

public class TranslationLanguage {
    @JsonPath("$.languageCode")
    private String mLanguageCode;

    @JsonPath("$.languageName")
    private TextItem mLanguageName;

    private String mStoredName;

    public static TranslationLanguage fromString(String spec) {
        String[] split = Helpers.splitObj(spec);
        String code = Helpers.parseStr(split, 0);
        String name = Helpers.parseStr(split, 1);

        if (code == null || name == null) {
            return null;
        }

        TranslationLanguage result = new TranslationLanguage();
        result.mLanguageCode = code;
        result.mStoredName = name;

        return result;
    }

    public String getLanguageCode() {
        return mLanguageCode;
    }

    public String getLanguageName() {
        return mLanguageName != null ? mLanguageName.toString() : mStoredName;
    }

    @NonNull
    @Override
    public String toString() {
        return Helpers.mergeObj(getLanguageCode(), getLanguageName());
    }
}
