package watch.toob.common.utils;

import android.app.SearchManager;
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
    private static final String SUBSCRIPTIONS_URL = "https://www.youtube.com/tv#/zylon-surface?c=FEsubscriptions";
    private static final String HISTORY_URL = "https://www.youtube.com/tv#/zylon-surface?c=FEmy_youtube";
    private static final String RECOMMENDED_URL = "https://www.youtube.com/tv#/zylon-surface?c=default";
    private static final String PLAYLIST_KEY = "list";
    private static final String VND_SCHEME = "vnd.youtube";
    private static final Pattern timePattern = Pattern.compile("(\\d+)([A-Za-z]{0,2})");
    private static final Pattern youTubeLinkPattern =
            Pattern.compile("(?:https?://)?(?:[a-z0-9-]+\\.)*(?:youtube\\.com|youtu\\.be)/[^\\s<>\"]+", Pattern.CASE_INSENSITIVE);
    private static final Pattern linkPattern =
            Pattern.compile("(?:https?|youtube|vnd\\.youtube)://[^\\s<>\"]+", Pattern.CASE_INSENSITIVE);
    private static final Pattern linkTailPattern = Pattern.compile("[.,;:!?)\\]'*\u2026\u00bb\u201c\u201d]+$");
    private static final String PLAY_FROM_SEARCH_ACTION = "android.media.action.MEDIA_PLAY_FROM_SEARCH";
    private static final String SEARCH_ACTION = "com.google.android.gms.actions.SEARCH_ACTION";
    private static final int MAX_SEARCH_LENGTH = 80;
    private static final Pattern plainVideoIdPattern = Pattern.compile("(?=.*[\\d_-])[\\w-]{11}");
    private static final Pattern voiceQueryPattern = Pattern.compile(":\\{\"query\":\"([^\"]*)\"");

    public static String extractVideoId(Intent intent) {
        if (isEmptyIntent(intent)) {
            return null;
        }

        Uri uri = extractUri(intent);

        if (extractVoiceQuery(uri) != null) {
            return null;
        }

        String videoId = getParam(uri, VIDEO_ID_KEY);

        if (videoId == null) {
            String idList = getParam(uri, VIDEO_ID_LIST_KEY);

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
        String spokenText = extractSpokenText(intent);

        if (spokenText != null) {
            return spokenText;
        }

        if (isEmptyIntent(intent)) {
            return null;
        }

        Uri uri = extractUri(intent);
        String voiceQuery = extractVoiceQuery(uri);

        if (voiceQuery != null) {
            return voiceQuery;
        }

        for (String searchKey : SEARCH_KEYS) {
            String searchText = getParam(uri, searchKey);

            if (searchText != null) {
                return searchText;
            }
        }

        return extractSharedText(intent);
    }

    private static String extractSpokenText(Intent intent) {
        if (intent == null || intent.getData() != null || !Helpers.equalsAny(intent.getAction(), PLAY_FROM_SEARCH_ACTION, SEARCH_ACTION)) {
            return null;
        }

        return cleanText(intent.getStringExtra(SearchManager.QUERY));
    }

    private static String extractSharedText(Intent intent) {
        if (!Intent.ACTION_SEND.equals(intent.getAction()) || intent.getData() != null) {
            return null;
        }

        CharSequence text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT);

        if (text == null || youTubeLinkPattern.matcher(text).find() || linkPattern.matcher(text).find() || plainVideoIdPattern.matcher(text.toString().trim()).matches()) {
            return null;
        }

        return cleanText(text.toString());
    }

    private static String cleanText(String text) {
        if (text == null) {
            return null;
        }

        String result = text.trim().replaceAll("\\s+", " ");

        if (result.length() > MAX_SEARCH_LENGTH) {
            result = result.substring(0, MAX_SEARCH_LENGTH).trim();
        }

        return result.isEmpty() ? null : result;
    }

    public static String extractChannelId(Intent intent) {
        if (isEmptyIntent(intent) || isATVChannelUrl(intent)) {
            return null;
        }

        Uri url = extractUri(intent);
        String channelId = getParam(url, CHANNEL_KEY);

        if (channelId == null) {
            channelId = getParam(url, CHANNEL_ALT_KEY);

            if (channelId == null) {
                channelId = getParam(url, USER_KEY);
            }

            if (channelId != null) {
                channelId = "@" + channelId;
            }
        }

        if (channelId == null) {
            for (String pathSegment : url.getPathSegments()) {
                if (Helpers.startsWith(pathSegment, "@")) {
                    channelId = pathSegment;
                    break;
                }
            }
        }

        return channelId;
    }

    public static String extractPlaylistId(Intent intent) {
        if (isEmptyIntent(intent)) {
            return null;
        }

        return getParam(extractUri(intent), PLAYLIST_KEY);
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

        String time = getParam(extractUri(intent), VIDEO_TIME_KEY);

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
        return intent == null || !Helpers.equalsAny(intent.getAction(), Intent.ACTION_VIEW, Intent.ACTION_SEND, PLAY_FROM_SEARCH_ACTION) || extractUri(intent) == null;
    }

    private static Uri extractUri(Intent intent) {
        if (intent == null) {
            return null;
        }

        if (intent.getData() != null) {
            return intent.getData();
        }

        CharSequence text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT);

        return text != null ? Uri.parse(extractLink(text.toString().trim())) : null;
    }

    private static String extractLink(String text) {
        Matcher youTubeMatcher = youTubeLinkPattern.matcher(text);

        if (youTubeMatcher.find()) {
            String link = trimLink(youTubeMatcher.group());
            return link.contains("://") ? link : "https://" + link;
        }

        Matcher matcher = linkPattern.matcher(text);

        return matcher.find() ? trimLink(matcher.group()) : text;
    }

    private static String trimLink(String link) {
        return linkTailPattern.matcher(link).replaceFirst("");
    }

    private static String getParam(Uri uri, String key) {
        try {
            UrlQueryString parser = UrlQueryStringFactory.parse(uri);
            return parser != null ? parser.get(key) : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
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
