package ca.gokul.ordercheck;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Builds the export zip: offers.csv (History), settings.json (rules, car, apps), the profile
 * photo if asked for, and a README. Never the last screen read: it can hold customer names
 * and addresses. Pure Java so it can be unit-tested; {@link ExportActivity} saves the file.
 */
final class Export {

    static final String CSV = "offers.csv";
    static final String SETTINGS = "settings.json";
    static final String PHOTO = "profile_photo.jpg";
    static final String README = "README.txt";

    private Export() { }

    /** What goes in the zip. Null parts are left out. */
    static final class Contents {
        List<History.Entry> history;
        /** Built with {@link #json}. */
        Map<String, Object> settings;
        byte[] photo;
        long at;
        TimeZone zone = TimeZone.getDefault();
    }

    /** "OrderCheck-2026-12-16.zip", in the phone's time zone. */
    static String fileName(long at, TimeZone zone) {
        return "OrderCheck-" + format("yyyy-MM-dd", at, zone) + ".zip";
    }

    static void write(OutputStream out, Contents c) throws IOException {
        ZipOutputStream zip = new ZipOutputStream(out);
        StringBuilder readme = new StringBuilder("Order Check export, ")
                .append(format("yyyy-MM-dd HH:mm", c.at, c.zone)).append("\n\n");
        if (c.history != null) {
            put(zip, CSV, csv(c.history, c.zone).getBytes(StandardCharsets.UTF_8));
            readme.append(CSV).append(": the offers the bubble showed (").append(c.history.size())
                    .append("), newest first. Opens in any spreadsheet app. Each offer is judged with the rules you had then.\n");
        }
        if (c.settings != null) {
            put(zip, SETTINGS, (json(c.settings) + "\n").getBytes(StandardCharsets.UTF_8));
            readme.append(SETTINGS).append(": your rules, car, fuel use, gas price and which apps auto-read watches.\n");
        }
        if (c.photo != null) {
            put(zip, PHOTO, c.photo);
            readme.append(PHOTO).append(": your profile photo.\n");
        }
        readme.append("\nNo screen text, customer names or addresses are included.\n");
        put(zip, README, readme.toString().getBytes(StandardCharsets.UTF_8));
        zip.finish();
    }

    private static void put(ZipOutputStream zip, String name, byte[] data) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(data);
        zip.closeEntry();
    }

    /** One row per offer; numbers with a dot, as {@link Fmt#number}. */
    static String csv(List<History.Entry> list, TimeZone zone) {
        StringBuilder sb = new StringBuilder(
                "date_time,app,payout,km,minutes,verdict,per_km,gas,left_after_gas,per_hour\n");
        for (History.Entry e : list) {
            String app = GigApps.byPackage(e.app) == null ? e.app : GigApps.byPackage(e.app).name;
            sb.append(format("yyyy-MM-dd HH:mm", e.at, zone)).append(',')
                    .append(cell(app)).append(',')
                    .append(Fmt.number(e.payout, 2)).append(',')
                    .append(Fmt.number(e.km, 1)).append(',')
                    .append(e.minutes > 0 ? Fmt.number(e.minutes, 0) : "").append(',')
                    .append(e.call == Verdict.Call.ACCEPT ? "Accept" : e.call == Verdict.Call.OK ? "OK" : "Decline").append(',')
                    .append(Fmt.number(e.perKm, 2)).append(',')
                    .append(Fmt.number(e.gas, 2)).append(',')
                    .append(Fmt.number(e.profit, 2)).append(',')
                    .append(e.perHour >= 0 ? Fmt.number(e.perHour, 2) : "").append('\n');
        }
        return sb.toString();
    }

    /** A CSV cell, quoted when it holds a comma, quote or line break. */
    static String cell(String s) {
        if (s == null) return "";
        if (s.indexOf(',') < 0 && s.indexOf('"') < 0 && s.indexOf('\n') < 0) return s;
        return '"' + s.replace("\"", "\"\"") + '"';
    }

    /**
     * Small JSON writer for the settings: maps (in their own order), lists, strings, numbers,
     * booleans and null, indented by two spaces.
     */
    static String json(Object v) {
        StringBuilder sb = new StringBuilder();
        json(sb, v, "");
        return sb.toString();
    }

    private static void json(StringBuilder sb, Object v, String indent) {
        if (v == null) {
            sb.append("null");
        } else if (v instanceof String) {
            sb.append('"');
            for (char ch : ((String) v).toCharArray()) {
                switch (ch) {
                    case '"': sb.append("\\\""); break;
                    case '\\': sb.append("\\\\"); break;
                    case '\n': sb.append("\\n"); break;
                    case '\r': sb.append("\\r"); break;
                    case '\t': sb.append("\\t"); break;
                    default:
                        if (ch < 0x20) sb.append(String.format(Locale.ROOT, "\\u%04x", (int) ch));
                        else sb.append(ch);
                }
            }
            sb.append('"');
        } else if (v instanceof Double || v instanceof Float) {
            double d = ((Number) v).doubleValue();
            // Floats from prefs: round to what was typed (1.4f is 1.399999976...).
            sb.append(new java.math.BigDecimal(Fmt.number(d, 4)).stripTrailingZeros().toPlainString());
        } else if (v instanceof Number || v instanceof Boolean) {
            sb.append(v);
        } else if (v instanceof Map) {
            Map<?, ?> m = (Map<?, ?>) v;
            if (m.isEmpty()) { sb.append("{}"); return; }
            sb.append("{\n");
            int i = 0;
            for (Map.Entry<?, ?> e : m.entrySet()) {
                sb.append(indent).append("  ");
                json(sb, String.valueOf(e.getKey()), "");
                sb.append(": ");
                json(sb, e.getValue(), indent + "  ");
                sb.append(++i < m.size() ? ",\n" : "\n");
            }
            sb.append(indent).append('}');
        } else if (v instanceof List) {
            List<?> l = (List<?>) v;
            sb.append('[');
            for (int i = 0; i < l.size(); i++) {
                if (i > 0) sb.append(", ");
                json(sb, l.get(i), indent);
            }
            sb.append(']');
        } else {
            json(sb, String.valueOf(v), indent);
        }
    }

    private static String format(String pattern, long at, TimeZone zone) {
        SimpleDateFormat f = new SimpleDateFormat(pattern, Locale.ROOT);
        f.setTimeZone(zone);
        return f.format(new Date(at));
    }
}
