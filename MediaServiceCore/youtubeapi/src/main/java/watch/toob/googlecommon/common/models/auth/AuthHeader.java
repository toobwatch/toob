package watch.toob.googlecommon.common.models.auth;

import androidx.annotation.Nullable;

public final class AuthHeader {
    private static final long DEFAULT_LIFETIME_MS = 60 * 60 * 1_000;
    private static final long MAX_MARGIN_MS = 10 * 60 * 1_000;
    public static final long MIN_UNAUTHORIZED_INTERVAL_MS = 60 * 1_000;
    public final String header;
    public final long createdMs;
    public final long expiresMs;

    public AuthHeader(String header, long createdMs, long expiresMs) {
        this.header = header;
        this.createdMs = createdMs;
        this.expiresMs = expiresMs;
    }

    @Nullable
    public static AuthHeader from(@Nullable AccessToken token, long createdMs) {
        if (token == null || token.getAccessToken() == null) {
            return null;
        }

        return of(String.format("%s %s", token.getTokenType(), token.getAccessToken()), createdMs, token.getExpiresIn());
    }

    public static AuthHeader of(String header, long createdMs, long expiresInSec) {
        long lifetimeMs = expiresInSec > 0 ? expiresInSec * 1_000 : DEFAULT_LIFETIME_MS;

        return new AuthHeader(header, createdMs, createdMs + lifetimeMs);
    }

    public boolean isFresh() {
        return isFresh(System.currentTimeMillis());
    }

    public boolean isFresh(long nowMs) {
        if (expiresMs <= createdMs) {
            return false;
        }

        long marginMs = Math.min(MAX_MARGIN_MS, (expiresMs - createdMs) / 6);

        return nowMs >= createdMs && nowMs < expiresMs - marginMs;
    }
}
