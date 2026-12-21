package watch.toob.common.utils;

import android.content.Intent;
import android.net.Uri;

import watch.toob.sharedutils.helpers.GlobalConstants;
import watch.toob.sharedutils.helpers.Helpers;
import watch.toob.sharedutils.querystringparser.UrlQueryString;
import watch.toob.sharedutils.querystringparser.UrlQueryStringFactory;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class IntentExtractor {
    public static final String RESTART_INTENT = "RESTART_INTENT";
    public static final String INCOGNITO_INTENT = "INCOGNITO_INTENT";
    public static final String ADD_TO_QUEUE_INTENT = "add_to_queue";
    private static final String TAG = IntentExtractor.class.getSimpleName();
    private static final String[] SEARCH_KEYS = {"search_query", "query", "q"};
    private static final String VIDEO_ID_KEY = "v";
    private static final String VIDEO_TIME_KEY = "t";
    private static final String VIDEO_ID_LIST_KEY = "video_ids";
    private static final String CHANNEL_KEY = "channel";
    private static final String USER_KEY = "user";
    private static final String CHANNEL_ALT_KEY = "c";
    private static final String USER_URL = "/user/";
    private static final String SUBSCRIPTIONS_URL = "https://www.youtube.com/tv#/zylon-surface?c=FEsubscriptions";
    private static final String HISTORY_URL = "https://www.youtube.com/tv#/zylon-surface?c=FEmy_youtube";
    private static final String RECOMMENDED_URL = "https://www.youtube.com/tv#/zylon-surface?c=default";
    private static final String PLAYLIST_KEY = "list";
    private static final String VND_SCHEME = "vnd.youtube";
    private static final Pattern timePattern = Pattern.compile("(\\d+)([A-Za-z]{0,2})");
    private static final Pattern voiceQueryPattern = Pattern.compile(":\\{\"query\":\"([^\"]*)\"");

    public static String extractVideoId(Intent intent) {
        if (isEmptyIntent(intent)) {
            return null;
        }

        Uri uri = extractUri(intent);

        if (extractVoiceQuery(uri) != null) {
            return null;
        }

        UrlQueryString parser = UrlQueryStringFactory.parse(uri);
        String videoId = parser.get(VIDEO_ID_KEY);

        if (videoId == null) {
            String idList = parser.get(VIDEO_ID_LIST_KEY);

            if (idList != null) {
                videoId = idList.split(",")[0];
            } else if (VND_SCHEME.equals(uri.getScheme())) {
                videoId = extractVndVideoId(uri);
            } else {
                videoId = uri.getLastPathSegment();
            }
        }

        if (!isValid(videoId)) {
            return null;
        }

        return videoId;
    }

    public static String extractSearchText(Intent intent) {
        if (isEmptyIntent(intent)) {
            return null;
        }

        String voiceQuery = extractVoiceQuery(extractUri(intent));

        if (voiceQuery != null) {
            return voiceQuery;
        }

        UrlQueryString parser;
        try {
            parser = UrlQueryStringFactory.parse(extractUri(intent));
        } catch (IllegalArgumentException e) {
            e.printStackTrace();
            return null;
        }

        for (String searchKey : SEARCH_KEYS) {
            String searchText = parser.get(searchKey);

            if (searchText != null) {
                return searchText;
            }
        }

        return null;
    }

    public static String extractChannelId(Intent intent) {
        if (isEmptyIntent(intent) || isATVChannelUrl(intent)) {
            return null;
        }

        Uri url = extractUri(intent);
        UrlQueryString parser = UrlQueryStringFactory.parse(url);

        String channelId = parser.get(CHANNEL_KEY);

        if (channelId == null) {
            channelId = parser.get(CHANNEL_ALT_KEY);

            if (channelId == null) {
                channelId = parser.get(USER_KEY);
            }

            if (channelId != null) {
                channelId = "@" + channelId;
            }
        }

        if (channelId == null) {
            String lastPathSegment = url.getLastPathSegment();

            if (Helpers.startsWith(lastPathSegment, "@")) {
                channelId = lastPathSegment;
            }
        }

        return channelId;
    }

    public static String extractPlaylistId(Intent intent) {
        if (isEmptyIntent(intent)) {
            return null;
        }

        UrlQueryString parser = UrlQueryStringFactory.parse(extractUri(intent));

        return parser.get(PLAYLIST_KEY);
    }

    private static String extractVndVideoId(Uri uri) {
        String host = uri.getHost();

        if (host != null) {
            return host;
        }

        String ssp = uri.getSchemeSpecificPart();

        if (ssp == null) {
            return null;
        }

        if (ssp.startsWith("//")) {
            ssp = ssp.substring(2);
        }

        int queryStart = ssp.indexOf('?');

        if (queryStart != -1) {
            ssp = ssp.substring(0, queryStart);
        }

        return ssp;
    }

    private static boolean isValid(String videoId) {
        return videoId != null && videoId.length() == 11;
    }

    public static boolean hasData(Intent intent) {
        return intent != null && extractUri(intent) != null;
    }

    public static boolean isATVChannelUrl(Intent intent) {
        return intent != null
                && extractUri(intent) != null
                && Helpers.startsWithAny(extractUri(intent).toString(), SUBSCRIPTIONS_URL, HISTORY_URL, RECOMMENDED_URL);
    }

    public static boolean isSubscriptionsUrl(Intent intent) {
        return intent != null
                && extractUri(intent) != null
                && Helpers.startsWith(extractUri(intent).toString(), SUBSCRIPTIONS_URL);
    }

    public static boolean isHistoryUrl(Intent intent) {
        return intent != null
                && extractUri(intent) != null
                && Helpers.startsWith(extractUri(intent).toString(), HISTORY_URL);
    }

    public static boolean isRecommendedUrl(Intent intent) {
        return intent != null
                && extractUri(intent) != null
                && Helpers.startsWith(extractUri(intent).toString(), RECOMMENDED_URL);
    }

    public static boolean isRootUrl(Intent intent) {
        return intent != null
                && extractUri(intent) != null
                && Helpers.endsWithAny(extractUri(intent).toString(), ".com/", ".com", ".com/launch=remote");
    }

    public static boolean isStartVoiceCommand(Intent intent) {
        return intent != null && extractUri(intent) != null && extractUri(intent).toString().contains("launch=voice");
    }

    public static boolean isInstantPlayCommand(Intent intent) {
        return intent != null && extractUri(intent) != null && extractUri(intent).toString().contains("method=play");
    }

    public static boolean hasFinishOnEndedFlag(Intent intent) {
        return intent != null && (intent.getBooleanExtra("finish_on_ended", false)
                || "true".equals(intent.getStringExtra("finish_on_ended")));
    }

    public static long extractVideoTimeMs(Intent intent) {
        if (isEmptyIntent(intent)) {
            return -1;
        }

        UrlQueryString parser = UrlQueryStringFactory.parse(extractUri(intent));
        String time = parser.get(VIDEO_TIME_KEY);

        List<String> matches = Helpers.findAll(time, timePattern);

        if (matches == null) {
            return -1;
        }

        long result = 0;

        for (String match : matches) {
            long parsed = parseTimeStr(match);
            if (parsed == -1) {
                return -1;
            }
            result += parsed;
        }

        return result;
    }

    public static String extractAccountName(Intent intent) {
        if (intent == null) {
            return null;
        }

        return intent.getStringExtra("account_name");
    }

    private static String extractVoiceQuery(Uri data) {
        return Helpers.runMultiMatcher(data.toString(), voiceQueryPattern);
    }

    private static boolean isEmptyIntent(Intent intent) {
        return intent == null || (!Intent.ACTION_VIEW.equals(intent.getAction()) && !Intent.ACTION_SEND.equals(intent.getAction())) || extractUri(intent) == null;
    }

    private static Uri extractUri(Intent intent) {
        if (intent == null) {
            return null;
        }

        return intent.getData() != null ? intent.getData() :
                intent.getStringExtra(Intent.EXTRA_TEXT) != null ?
                        Uri.parse(intent.getStringExtra(Intent.EXTRA_TEXT)) : null;
    }

    private static long parseTimeStr(String time) {
        if (time == null) {
            return -1;
        }

        Matcher matcher = timePattern.matcher(time);

        if (!matcher.matches()) {
            return -1;
        }

        String strValue = matcher.group(1);
        String unit = matcher.group(2);

        long multiplier = 1;

        if (unit != null && !unit.isEmpty()) {
            switch (unit.toLowerCase()) {
                case "s":
                    multiplier = 1000;
                    break;
                case "m":
                    multiplier = 60 * 1000;
                    break;
                case "h":
                    multiplier = 60 * 60 * 1000;
                    break;
                default:
                    return -1;
            }
        } else {
            multiplier = 1000;
        }

        try {
            return multiplier * Long.parseLong(strValue);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    public static boolean isRestartIntent(Intent intent) {
        return intent != null && intent.getBooleanExtra(RESTART_INTENT, false);
    }

    public static boolean isAddToQueueIntent(Intent intent) {
        return intent != null && (intent.getBooleanExtra(ADD_TO_QUEUE_INTENT, false)
                || "true".equals(intent.getStringExtra(ADD_TO_QUEUE_INTENT)));
    }

    public static boolean isIncognitoIntent(Intent intent) {
        return intent != null && intent.getBooleanExtra(INCOGNITO_INTENT, false);
    }

    public static boolean isATVIntent(Intent intent) {
        return intent != null && intent.getBooleanExtra(GlobalConstants.ATV_INTENT, false);
    }
}
