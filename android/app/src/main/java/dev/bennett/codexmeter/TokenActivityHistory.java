package dev.bennett.codexmeter;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.concurrent.TimeUnit;
import javax.net.ssl.HttpsURLConnection;

/** The daily buckets from the same profile resource as Codex Desktop. */
final class TokenActivityHistory {
    private static final String PROFILE_URL = "https://chatgpt.com/backend-api/wham/profiles/me";
    private static final long REFRESH_MS = TimeUnit.MINUTES.toMillis(30);
    private static final int MAX_BYTES = 512 * 1024;
    private static final Object LOCK = new Object();
    private static String lastAttemptOwner;
    private static long lastAttempt;

    static final class Snapshot {
        final NavigableMap<LocalDate, Long> days;
        final long fetchedAt;
        Snapshot(NavigableMap<LocalDate, Long> days, long fetchedAt) {
            this.days = days;
            this.fetchedAt = fetchedAt;
        }
    }

    private TokenActivityHistory() {}

    static NavigableMap<LocalDate, Long> parse(JSONArray buckets) throws Exception {
        if (buckets.length() > 730) throw new IOException("Too many daily buckets");
        NavigableMap<LocalDate, Long> days = new TreeMap<>();
        for (int i = 0; i < buckets.length(); i++) {
            JSONObject bucket = buckets.getJSONObject(i);
            LocalDate date = LocalDate.parse(bucket.getString("start_date"));
            Object raw = bucket.get("tokens");
            if (!(raw instanceof Integer || raw instanceof Long)) throw new IOException("Invalid token count");
            long count = ((Number) raw).longValue();
            if (count < 0 || days.putIfAbsent(date, count) != null) {
                throw new IOException("Invalid or duplicate daily bucket");
            }
        }
        return days;
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("codex_profile_daily_activity", Context.MODE_PRIVATE);
    }

    private static String owner(AuthTokens tokens) throws Exception {
        if (tokens == null || tokens.accountId.isEmpty() && tokens.email.isEmpty()) return "";
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(
                (tokens.accountId + "\n" + tokens.email).getBytes(StandardCharsets.UTF_8));
        return android.util.Base64.encodeToString(digest, android.util.Base64.NO_WRAP);
    }

    static Snapshot load(Context c) {
        try {
            SharedPreferences p = prefs(c);
            String owner = owner(SecureTokenStore.load(c));
            if (owner.isEmpty() || !owner.equals(p.getString("owner", ""))) return null;
            String json = p.getString("daily", null);
            if (json == null) return null;
            return new Snapshot(parse(new JSONArray(json)), p.getLong("time", 0));
        } catch (Exception ignored) {
            return null;
        }
    }

    static boolean refresh(Context c, boolean manual) {
        synchronized (LOCK) {
            try {
                AuthTokens tokens;
                String owner;
                long now = System.currentTimeMillis();
                synchronized (UsageApi.NETWORK_LOCK) {
                    tokens = SecureTokenStore.load(c);
                    owner = owner(tokens);
                    if (owner.isEmpty()) return false;
                    SharedPreferences p = prefs(c);
                    if (!manual && (owner.equals(p.getString("owner", ""))
                            && now - p.getLong("time", 0) < REFRESH_MS
                            || owner.equals(lastAttemptOwner) && now - lastAttempt < REFRESH_MS)) return true;
                    lastAttemptOwner = owner;
                    lastAttempt = now;
                    UsageApi.installCookieManager();
                    tokens = UsageApi.usableTokens(c);
                    owner = owner(tokens);
                    if (owner.isEmpty()) return false;
                }
                JSONArray buckets = request(tokens);
                NavigableMap<LocalDate, Long> days = parse(buckets);
                JSONArray saved = new JSONArray();
                for (var entry : days.entrySet()) {
                    saved.put(new JSONObject().put("start_date", entry.getKey().toString())
                            .put("tokens", entry.getValue()));
                }
                synchronized (UsageApi.NETWORK_LOCK) {
                    if (!owner.equals(owner(SecureTokenStore.load(c)))) return false;
                    return prefs(c).edit().putString("owner", owner)
                            .putString("daily", saved.toString()).putLong("time", now).commit();
                }
            } catch (Exception ignored) {
                return false; // Never replace a valid cache with an error or another account's data.
            }
        }
    }

    private static JSONArray request(AuthTokens tokens) throws Exception {
        HttpsURLConnection connection = (HttpsURLConnection) URI.create(PROFILE_URL).toURL().openConnection();
        connection.setInstanceFollowRedirects(false);
        try {
            UsageApi.applyHeaders(connection, tokens);
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(6000);
            connection.setRequestMethod("GET");
            if (connection.getResponseCode() != 200) throw new IOException("Profile not available");
            try (InputStream input = connection.getInputStream();
                    ByteArrayOutputStream body = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[4096];
                for (int n; (n = input.read(buffer)) != -1; ) {
                    if (body.size() + n > MAX_BYTES) throw new IOException("Profile too large");
                    body.write(buffer, 0, n);
                }
                return new JSONObject(new String(body.toByteArray(), StandardCharsets.UTF_8))
                        .getJSONObject("stats").getJSONArray("daily_usage_buckets");
            }
        } finally {
            connection.disconnect();
        }
    }
}
