package watch.toob.common.misc;

import android.text.TextUtils;

import watch.toob.sharedutils.helpers.FileHelpers;
import watch.toob.sharedutils.helpers.Helpers;

import java.io.File;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class BackupSecrets {
    private static final String DELIMITER = "%OB%";
    private static final String EMPTY_VALUE = "null";
    private static final String GLOBAL_PREFS_DIR = "global_prefs";
    private static final String APP_PREFS_DIR = "app_prefs";
    private static final String ACCOUNT_DATA = "media_service_account_data";
    private static final String OLD_ACCOUNT_DATA = "oauth2_account_data";
    private static final String KEPT_TOKENS_DATA = "kept_tokens_data";
    private static final String MEDIA_SERVICE_DATA = "media_service_data";
    private static final String GENERAL_DATA = "general_data";
    private static final String ACCOUNTS_DATA = "accounts_data";
    private static final int[] MEDIA_SERVICE_SECRETS = {27, 28};
    private static final int[] GENERAL_SECRETS = {0, 33, 41};
    private static final int[] ACCOUNTS_SECRETS = {3};
    private static final Pattern OLD_PREFS_ENTRY = Pattern.compile(
            "\\s*<string name=\"[^\"]*(?:" + TextUtils.join("|", new String[] {
                    ACCOUNT_DATA, OLD_ACCOUNT_DATA, KEPT_TOKENS_DATA, MEDIA_SERVICE_DATA, GENERAL_DATA, ACCOUNTS_DATA
            }) + ")\">[^<]*</string>");

    private BackupSecrets() {
    }

    static boolean remove(File sharedPrefsDir, File filesDir) {
        File globalPrefs = new File(filesDir, GLOBAL_PREFS_DIR);

        for (String name : new String[] {ACCOUNT_DATA, OLD_ACCOUNT_DATA, KEPT_TOKENS_DATA}) {
            File file = new File(globalPrefs, name);

            if (file.exists() && !file.delete()) {
                return false;
            }
        }

        boolean success = removeValues(new File(globalPrefs, MEDIA_SERVICE_DATA), MEDIA_SERVICE_SECRETS);

        for (File file : listFiles(new File(filesDir, APP_PREFS_DIR))) {
            success &= removeValues(file, getSecretPositions(file.getName()));
        }

        for (File file : listFiles(sharedPrefsDir)) {
            String text = FileHelpers.getFileContents(file);

            if (text == null) {
                return false;
            }

            Matcher matcher = OLD_PREFS_ENTRY.matcher(text);

            if (matcher.find()) {
                success &= write(file, matcher.replaceAll(""));
            }
        }

        return success;
    }

    static boolean keepCurrent(File restoredFilesDir, File currentFilesDir) {
        File accounts = new File(restoredFilesDir, GLOBAL_PREFS_DIR + "/" + ACCOUNT_DATA);

        if (accounts.exists() && !hasAccounts(restoredFilesDir) && !accounts.delete()) {
            return false;
        }

        boolean success = keepValues(
                new File(restoredFilesDir, GLOBAL_PREFS_DIR + "/" + MEDIA_SERVICE_DATA),
                new File(currentFilesDir, GLOBAL_PREFS_DIR + "/" + MEDIA_SERVICE_DATA),
                MEDIA_SERVICE_SECRETS);

        for (File file : listFiles(new File(restoredFilesDir, APP_PREFS_DIR))) {
            success &= keepValues(file, new File(currentFilesDir, APP_PREFS_DIR + "/" + file.getName()), getSecretPositions(file.getName()));
        }

        return success;
    }

    static boolean hasAccounts(File filesDir) {
        String data = FileHelpers.getFileContents(new File(filesDir, GLOBAL_PREFS_DIR + "/" + ACCOUNT_DATA));

        return data != null && !data.trim().isEmpty() && !EMPTY_VALUE.equals(data.trim());
    }

    private static int[] getSecretPositions(String name) {
        if (name.endsWith(GENERAL_DATA)) {
            return GENERAL_SECRETS;
        }

        return name.endsWith(ACCOUNTS_DATA) ? ACCOUNTS_SECRETS : null;
    }

    private static boolean removeValues(File file, int[] positions) {
        String[] values = read(file, positions);

        if (values == null) {
            return true;
        }

        boolean isChanged = false;

        for (int position : positions) {
            if (position < values.length && !EMPTY_VALUE.equals(values[position])) {
                values[position] = EMPTY_VALUE;
                isChanged = true;
            }
        }

        return !isChanged || write(file, TextUtils.join(DELIMITER, values));
    }

    private static boolean keepValues(File restored, File current, int[] positions) {
        String[] restoredValues = read(restored, positions);
        String[] currentValues = read(current, positions);

        if (restoredValues == null || currentValues == null) {
            return true;
        }

        boolean isChanged = false;

        for (int position : positions) {
            if (position < restoredValues.length && position < currentValues.length &&
                    EMPTY_VALUE.equals(restoredValues[position]) && !EMPTY_VALUE.equals(currentValues[position])) {
                restoredValues[position] = currentValues[position];
                isChanged = true;
            }
        }

        return !isChanged || write(restored, TextUtils.join(DELIMITER, restoredValues));
    }

    private static String[] read(File file, int[] positions) {
        String data = positions != null ? FileHelpers.getFileContents(file) : null;

        return data != null ? data.split(Pattern.quote(DELIMITER), -1) : null;
    }

    private static boolean write(File file, String data) {
        FileHelpers.stringToFile(data, file);

        return Helpers.equals(data, FileHelpers.getFileContents(file));
    }

    private static File[] listFiles(File dir) {
        File[] files = dir.listFiles(File::isFile);

        return files != null ? files : new File[0];
    }
}
