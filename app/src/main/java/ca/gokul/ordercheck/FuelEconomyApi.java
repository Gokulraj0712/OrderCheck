package ca.gokul.ordercheck;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Looks up city fuel use on fueleconomy.gov (US EPA, free, no key).
 * Blocking calls: run them off the main thread. Answers are cached for the session.
 *
 * Quirks of this service: a menu with one entry comes back as an object instead of
 * an array, and a menu with no entries comes back as the text "null".
 */
final class FuelEconomyApi {

    /** One engine / transmission version of a car, e.g. "Auto (S6), 6 cyl, 3.5 L". */
    static final class Option {
        final String label, id;
        Option(String label, String id) { this.label = label; this.id = id; }
        @Override public String toString() { return label; }
    }

    /**
     * fueleconomy.gov answered, but not with car data: an HTTP error (it returns 503
     * "Site Down for Maintenance" at times) or a reply we can't read. The phone is
     * online. Any other IOException means the site couldn't be reached at all.
     */
    static final class ServiceException extends IOException {
        ServiceException(String message, Throwable cause) { super(message, cause); }
    }

    private static final String BASE = "https://www.fueleconomy.gov/ws/rest/vehicle/";
    private static final int TIMEOUT_MS = 8000;
    private static final double LITRES_PER_100KM_TIMES_MPG = 235.215; // US gallons

    private static final Map<String, JSONArray> CACHE = new HashMap<>();

    private FuelEconomyApi() {}

    static List<String> makes(int year) throws IOException {
        return values(menu("menu/make?year=" + year));
    }

    static List<String> models(int year, String make) throws IOException {
        return values(menu("menu/model?year=" + year + "&make=" + enc(make)));
    }

    static List<Option> options(int year, String make, String model) throws IOException {
        JSONArray a = menu("menu/options?year=" + year + "&make=" + enc(make) + "&model=" + enc(model));
        List<Option> out = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null) out.add(new Option(o.optString("text"), o.optString("value")));
        }
        return out;
    }

    /** City L/100 km for one version; -1 for an electric car, 0 when the data is missing. */
    static float cityLitres(String id) throws IOException {
        try {
            JSONObject v = new JSONObject(get(id));
            if ("EV".equalsIgnoreCase(v.optString("atvType"))) return -1;
            double mpg = v.optDouble("city08", 0);
            return mpg > 0 ? (float) (LITRES_PER_100KM_TIMES_MPG / mpg) : 0;
        } catch (JSONException e) {
            throw new ServiceException("Bad answer from fueleconomy.gov", e);
        }
    }

    private static synchronized JSONArray menu(String path) throws IOException {
        JSONArray cached = CACHE.get(path);
        if (cached != null) return cached;
        String body = get(path).trim();
        JSONArray items = new JSONArray();
        if (!body.isEmpty() && !body.equals("null")) {
            try {
                Object m = new JSONObject(body).opt("menuItem");
                if (m instanceof JSONArray) items = (JSONArray) m;
                else if (m instanceof JSONObject) items.put(m);
            } catch (JSONException e) {
                throw new ServiceException("Bad answer from fueleconomy.gov", e);
            }
        }
        CACHE.put(path, items);
        return items;
    }

    private static List<String> values(JSONArray a) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null) out.add(o.optString("value"));
        }
        return out;
    }

    private static String get(String path) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(BASE + path).openConnection();
        c.setConnectTimeout(TIMEOUT_MS);
        c.setReadTimeout(TIMEOUT_MS);
        c.setRequestProperty("Accept", "application/json");
        try {
            int code = c.getResponseCode();
            if (code != 200) throw new ServiceException("fueleconomy.gov answered HTTP " + code, null);
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream buf = new ByteArrayOutputStream();
                byte[] b = new byte[8192];
                for (int n; (n = in.read(b)) > 0; ) buf.write(b, 0, n);
                return buf.toString("UTF-8");
            }
        } finally {
            c.disconnect();
        }
    }

    private static String enc(String s) throws IOException {
        return URLEncoder.encode(s, "UTF-8");
    }
}
