package com.example.lingoflow;

import android.os.Handler;
import android.os.Looper;
import android.text.Html;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Calls the free MyMemory Translation API on a background thread
 * and returns the result on the main (UI) thread.
 */
public class MyMemoryTranslator {

    // Optional: add your email here to raise the free limit from 5,000 to 50,000 chars/day.
    private static final String CONTACT_EMAIL = "";

    private static final String BASE_URL = "https://api.mymemory.translated.net/get";
    private static final int TIMEOUT_MS = 12000;

    public interface Callback {
        void onSuccess(String translatedText);
        void onError(String message);
    }

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public void translate(String text, String sourceLang, String targetLang, Callback callback) {
        executor.execute(new Runnable() {
            @Override
            public void run() {
                HttpURLConnection connection = null;
                try {
                    String encodedText = URLEncoder.encode(text, "UTF-8");
                    String encodedPair = URLEncoder.encode(sourceLang + "|" + targetLang, "UTF-8");

                    String urlText = BASE_URL + "?q=" + encodedText
                            + "&langpair=" + encodedPair
                            + "&mt=1";

                    if (!CONTACT_EMAIL.trim().isEmpty()) {
                        urlText += "&de=" + URLEncoder.encode(CONTACT_EMAIL.trim(), "UTF-8");
                    }

                    URL url = new URL(urlText);
                    connection = (HttpURLConnection) url.openConnection();
                    connection.setRequestMethod("GET");
                    connection.setConnectTimeout(TIMEOUT_MS);
                    connection.setReadTimeout(TIMEOUT_MS);

                    int responseCode = connection.getResponseCode();
                    InputStream stream = (responseCode >= 200 && responseCode < 300)
                            ? connection.getInputStream()
                            : connection.getErrorStream();

                    String jsonText = readStream(stream);
                    JSONObject json = new JSONObject(jsonText);

                    int status = json.optInt("responseStatus", responseCode);
                    if (status == 200) {
                        String best = pickBestTranslation(json);
                        if (!best.isEmpty()) {
                            String clean = Html.fromHtml(best, Html.FROM_HTML_MODE_LEGACY)
                                    .toString().trim();
                            mainHandler.post(() -> callback.onSuccess(clean));
                            return;
                        }
                    }

                    String details = json.optString("responseDetails", "Translation failed.");
                    mainHandler.post(() -> callback.onError(details));

                } catch (Exception e) {
                    String msg = (e.getMessage() == null)
                            ? "Network error. Check your internet connection."
                            : "Unable to translate: " + e.getMessage();
                    mainHandler.post(() -> callback.onError(msg));
                } finally {
                    if (connection != null) {
                        connection.disconnect();
                    }
                }
            }
        });
    }

    /**
     * Prefers the official Machine Translation ("MT!") entry inside matches[]
     * so crowdsourced spam entries (like "testvalue" for "hello") are skipped.
     */
    private String pickBestTranslation(JSONObject json) {
        JSONArray matches = json.optJSONArray("matches");
        if (matches != null && matches.length() > 0) {
            String bestFallback = "";
            double bestScore = -1.0;

            for (int i = 0; i < matches.length(); i++) {
                JSONObject item = matches.optJSONObject(i);
                if (item == null) {
                    continue;
                }
                String candidate = item.optString("translation", "").trim();
                if (candidate.isEmpty()) {
                    continue;
                }
                String createdBy = item.optString("created-by", "").trim();
                if ("MT!".equalsIgnoreCase(createdBy)) {
                    return candidate;
                }

                double quality = parseDouble(item.optString("quality", "0"));
                double match = item.optDouble("match", 0.0);
                double score = (quality * 10.0) + match;
                if (score > bestScore) {
                    bestScore = score;
                    bestFallback = candidate;
                }
            }
            if (!bestFallback.isEmpty()) {
                return bestFallback;
            }
        }

        JSONObject responseData = json.optJSONObject("responseData");
        if (responseData != null) {
            return responseData.optString("translatedText", "").trim();
        }
        return "";
    }

    private double parseDouble(String text) {
        try {
            return Double.parseDouble(text.trim());
        } catch (Exception ignored) {
            return 0.0;
        }
    }

    private String readStream(InputStream stream) throws Exception {
        if (stream == null) {
            return "{}";
        }
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
        }
        return sb.toString();
    }

    public void shutdown() {
        executor.shutdownNow();
    }
}
