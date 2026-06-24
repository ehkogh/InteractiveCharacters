package dev.ehko.interactivecharacters;

import com.hypixel.hytale.logger.HytaleLogger;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class UpdateChecker {

    private static final String RELEASES_URL = "https://github.com/ehkogh/InteractiveCharacters/releases";
    private static final String API_URL = "https://api.github.com/repos/ehkogh/InteractiveCharacters/releases/latest";
    private static final Pattern TAG_PATTERN = Pattern.compile("\"tag_name\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern SEMVER_PATTERN = Pattern.compile("(\\d+\\.\\d+(?:\\.\\d+)?)");
    private static final long CACHE_TTL_MILLIS = TimeUnit.MINUTES.toMillis(10L);
    private static final Object CACHE_LOCK = new Object();
    @Nullable
    private static volatile Cached cached;
    @Nullable
    private static volatile String availableVersion;

    private UpdateChecker() {
    }

    @Nullable
    public static String availableUpdate() {
        return availableVersion;
    }

    public static void checkForUpdatesAsync(@Nonnull HytaleLogger logger, @Nullable String currentVersion) {
        if (currentVersion == null || currentVersion.isBlank()) {
            return;
        }
        CompletableFuture.runAsync(() -> {
            try {
                String remote = fetchLatestWithCache();
                if (remote == null) {
                    return;
                }
                if (isNewer(currentVersion, remote)) {
                    availableVersion = remote;
                    logger.at(Level.INFO).log(
                        "Interactive Characters update available: %s (you have %s). Download: %s",
                        remote, currentVersion, RELEASES_URL);
                } else {
                    availableVersion = null;
                }
            } catch (Exception e) {
                ((HytaleLogger.Api) logger.at(Level.FINE).withCause(e)).log("Update check failed.");
            }
        });
    }

    @Nullable
    private static String fetchLatestWithCache() throws Exception {
        Cached snapshot = cached;
        long now = System.currentTimeMillis();
        if (snapshot != null && now - snapshot.fetchedAt() < CACHE_TTL_MILLIS) {
            return snapshot.version();
        }
        synchronized (CACHE_LOCK) {
            Cached again = cached;
            if (again != null && System.currentTimeMillis() - again.fetchedAt() < CACHE_TTL_MILLIS) {
                return again.version();
            }
            String version = fetchLatest();
            cached = new Cached(version, System.currentTimeMillis());
            return version;
        }
    }

    @Nullable
    private static String fetchLatest() throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(API_URL).openConnection();
        connection.setRequestMethod("GET");
        connection.setRequestProperty("User-Agent", "InteractiveCharacters-UpdateChecker");
        connection.setRequestProperty("Accept", "application/vnd.github+json");
        connection.setConnectTimeout(5000);
        connection.setReadTimeout(5000);

        if (connection.getResponseCode() != 200) {
            return null;
        }

        StringBuilder body = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
            new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                body.append(line);
            }
        }

        Matcher tag = TAG_PATTERN.matcher(body);
        if (!tag.find()) {
            return null;
        }
        Matcher semver = SEMVER_PATTERN.matcher(tag.group(1));
        return semver.find() ? semver.group(1) : null;
    }

    private static boolean isNewer(@Nonnull String current, @Nonnull String remote) {
        String[] currentParts = current.split("\\.");
        String[] remoteParts = remote.split("\\.");
        int len = Math.max(currentParts.length, remoteParts.length);
        for (int i = 0; i < len; i++) {
            int currentPart = i < currentParts.length ? parseSafe(currentParts[i]) : 0;
            int remotePart = i < remoteParts.length ? parseSafe(remoteParts[i]) : 0;
            if (remotePart > currentPart) {
                return true;
            }
            if (currentPart > remotePart) {
                return false;
            }
        }
        return false;
    }

    private static int parseSafe(@Nullable String value) {
        if (value == null || value.isBlank()) {
            return 0;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private record Cached(@Nullable String version, long fetchedAt) {
    }
}
