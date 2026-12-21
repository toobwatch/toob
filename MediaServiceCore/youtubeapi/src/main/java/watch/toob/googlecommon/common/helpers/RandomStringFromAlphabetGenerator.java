package watch.toob.googlecommon.common.helpers;

import watch.toob.sharedutils.helpers.Helpers;

import java.security.SecureRandom;
import java.util.Random;

import javax.annotation.Nonnull;

public final class RandomStringFromAlphabetGenerator {
    private static final String CONTENT_PLAYBACK_NONCE_ALPHABET =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_";

    private RandomStringFromAlphabetGenerator() {
    }

    @Nonnull
    public static String generate(
            final String alphabet,
            final int length,
            final Random random) {
        final StringBuilder stringBuilder = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            stringBuilder.append(alphabet.charAt(random.nextInt(alphabet.length())));
        }
        return stringBuilder.toString();
    }

    @Nonnull
    private static String generate(
            final String alphabet,
            final int length) {
        byte[] bytes = randomByteGenerator(length);
        StringBuilder stringBuilder = new StringBuilder();
        for (byte b : bytes) {
            stringBuilder.append(alphabet.charAt(b & 63));
        }
        return stringBuilder.toString();
    }

    private static byte[] randomByteGenerator(
            final int length) {
        byte[] f = new byte[length];
        new SecureRandom().nextBytes(f);
        return f;
    }

    @Nonnull
    public static String generate(
            final int length) {
        return generate(CONTENT_PLAYBACK_NONCE_ALPHABET, length, Helpers.getRandom());
    }

    @Nonnull
    public static String generate2(
            final int length) {
        return generate(CONTENT_PLAYBACK_NONCE_ALPHABET, length);
    }
}
