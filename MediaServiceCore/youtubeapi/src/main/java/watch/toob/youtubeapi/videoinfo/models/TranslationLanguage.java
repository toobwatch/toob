package watch.toob.youtubeapi.videoinfo.models;

import watch.toob.googlecommon.common.converters.jsonpath.JsonPath;
import watch.toob.googlecommon.common.models.V2.TextItem;

public class TranslationLanguage {
    @JsonPath("$.languageCode")
    private String mLanguageCode;

    @JsonPath("$.languageName")
    private TextItem mLanguageName;

    public String getLanguageCode() {
        return mLanguageCode;
    }

    public String getLanguageName() {
        return mLanguageName != null ? mLanguageName.toString() : null;
    }
}
