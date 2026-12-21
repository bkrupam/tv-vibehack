package com.gathin.tvhome;

import android.net.Uri;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Small, read-only TMDB client. Availability is for India; never inferred from a title match. */
final class MovieCatalog {
    static final class Title {
        final int id;
        final String type, name, year, poster, overview;
        Title(JSONObject item) {
            id = item.optInt("id");
            type = item.optString("media_type");
            name = item.optString("movie".equals(type) ? "title" : "name");
            String date = item.optString("movie".equals(type) ? "release_date" : "first_air_date");
            year = date.length() >= 4 ? date.substring(0, 4) : "";
            poster = item.optString("poster_path", "");
            overview = item.optString("overview", "");
        }
    }

    enum Service {
        NETFLIX("com.netflix.ninja", "Netflix"),
        PRIME("com.amazon.amazonvideo.livingroom", "Prime Video"),
        HOTSTAR("in.startv.hotstar", "JioHotstar"),
        SONY("com.sonyliv", "SonyLIV"),
        MX("com.mxtech.videoplayer.television", "MX Player"),
        FANCODE("com.fancode.tv", "FanCode");
        final String pkg, label;
        Service(String pkg, String label) { this.pkg = pkg; this.label = label; }
        static Service fromName(String name) {
            String n = name.toLowerCase(Locale.ROOT);
            // An add-on sold through another service is not the standalone subscription.
            if (n.contains("channel")) return null;
            if (n.contains("netflix")) return NETFLIX;
            if (n.contains("prime video") || n.equals("amazon video")) return PRIME;
            if (n.contains("hotstar") || n.contains("jiocinema") || n.contains("jio cinema")) return HOTSTAR;
            if (n.contains("sonyliv") || n.contains("sony liv")) return SONY;
            if (n.contains("mx player") || n.contains("mxplayer")) return MX;
            if (n.contains("fancode")) return FANCODE;
            return null;
        }
    }

    static final class Offer {
        final Service service;
        final String kind;
        Offer(Service service, String kind) { this.service = service; this.kind = kind; }
    }

    static List<Title> search(String query) throws Exception {
        return parseTitles(request("search/multi?include_adult=false&language=en-IN&query=" + Uri.encode(query)));
    }

    static List<Title> parseTitles(JSONObject response) {
        JSONArray results = response.optJSONArray("results");
        List<Title> titles = new ArrayList<>();
        if (results != null) for (int i = 0; i < results.length(); i++) {
            JSONObject item = results.optJSONObject(i);
            if (item == null || item.optBoolean("adult")) continue;
            String type = item.optString("media_type");
            if (!(type.equals("movie") || type.equals("tv"))) continue;
            Title title = new Title(item);
            if (title.id > 0 && !title.name.isEmpty()) titles.add(title);
        }
        return titles;
    }

    static List<Offer> offers(Title title) throws Exception {
        return parseOffers(request(title.type + "/" + title.id + "/watch/providers"));
    }

    static List<Offer> parseOffers(JSONObject response) {
        JSONObject countries = response.optJSONObject("results");
        JSONObject india = countries == null ? null : countries.optJSONObject("IN");
        Map<Service, Offer> found = new LinkedHashMap<>();
        // Prefer subscription/free access to rental offers from the same service.
        if (india != null) for (String kind : new String[]{"flatrate", "free", "ads", "rent", "buy"}) {
            JSONArray providers = india.optJSONArray(kind);
            if (providers == null) continue;
            for (int i = 0; i < providers.length(); i++) {
                JSONObject provider = providers.optJSONObject(i);
                Service service = provider == null ? null : Service.fromName(provider.optString("provider_name"));
                if (service != null && !found.containsKey(service)) found.put(service, new Offer(service, kind));
            }
        }
        return new ArrayList<>(found.values());
    }

    private static JSONObject request(String path) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL("https://api.themoviedb.org/3/" + path).openConnection();
        connection.setConnectTimeout(10_000);
        connection.setReadTimeout(12_000);
        connection.setRequestProperty("Authorization", "Bearer " + BuildConfig.TMDB_TOKEN);
        connection.setRequestProperty("Accept", "application/json");
        try {
            int code = connection.getResponseCode();
            if (code == 401 || code == 403) throw new CatalogException(true);
            if (code != 200) throw new CatalogException(false);
            try (java.io.InputStream in = connection.getInputStream()) {
                java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
                byte[] buffer = new byte[4096];
                int count;
                while ((count = in.read(buffer)) != -1) {
                    if (bytes.size() + count > 2_000_000) throw new CatalogException(false);
                    bytes.write(buffer, 0, count);
                }
                return new JSONObject(new String(bytes.toByteArray(), StandardCharsets.UTF_8));
            }
        } finally { connection.disconnect(); }
    }

    static final class CatalogException extends IOException {
        final boolean credentials;
        CatalogException(boolean credentials) { this.credentials = credentials; }
    }
}
