package ca.gokul.ordercheck;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertFalse;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import org.junit.Test;

public class ExportTest {

    private static final TimeZone UTC = TimeZone.getTimeZone("UTC");
    /** 2026-12-16 14:41 UTC */
    private static final long AT = 1797432060000L;

    private static List<History.Entry> history() {
        List<History.Entry> list = new ArrayList<>();
        History.add(list, History.Entry.of(AT - 20 * 60_000L, Verdict.of(6.40, 8.5, 0, new Rules()), "com.doordash.driverapp"));
        History.add(list, History.Entry.of(AT, Verdict.of(16.80, 9.2, 22, new Rules()), "com.ubercab.driver"));
        return list;
    }

    @Test public void fileName_usesTheDate() {
        assertEquals("OrderCheck-2026-12-16.zip", Export.fileName(AT, UTC));
    }

    @Test public void csv_headerAndRows() {
        String[] rows = Export.csv(history(), UTC).split("\n");
        assertEquals(3, rows.length);
        assertEquals("date_time,app,payout,km,minutes,verdict,per_km,gas,left_after_gas,per_hour", rows[0]);
        assertEquals("2026-12-16 14:41,Uber Driver,16.80,9.2,22,Accept,1.83,1.61,15.19,41.43", rows[1]);
        // No minutes: empty time and per hour.
        assertEquals("2026-12-16 14:21,DoorDash Dasher,6.40,8.5,,Decline,0.75,1.49,4.91,", rows[2]);
    }

    @Test public void cell_quotesWhenNeeded() {
        assertEquals("Uber Driver", Export.cell("Uber Driver"));
        assertEquals("\"a, b\"", Export.cell("a, b"));
        assertEquals("\"say \"\"hi\"\"\"", Export.cell("say \"hi\""));
        assertEquals("", Export.cell(null));
    }

    @Test public void json_nestedAndEscaped() {
        Map<String, Object> rules = new LinkedHashMap<>();
        rules.put("decline_under_per_km", 1.0f);
        rules.put("gas_price_per_litre", 1.4f); // a float that isn't exactly 1.4
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("name", "Sam \"Driver\"\n");
        root.put("year", 2018);
        root.put("rules", rules);
        root.put("apps_off", Arrays.asList("com.lyft.android.driver"));
        root.put("photo", null);
        assertEquals("{\n"
                + "  \"name\": \"Sam \\\"Driver\\\"\\n\",\n"
                + "  \"year\": 2018,\n"
                + "  \"rules\": {\n"
                + "    \"decline_under_per_km\": 1,\n"
                + "    \"gas_price_per_litre\": 1.4\n"
                + "  },\n"
                + "  \"apps_off\": [\"com.lyft.android.driver\"],\n"
                + "  \"photo\": null\n"
                + "}", Export.json(root));
    }

    @Test public void zip_holdsWhatWasAskedFor() throws Exception {
        Export.Contents c = new Export.Contents();
        c.at = AT;
        c.zone = UTC;
        c.history = history();
        c.settings = new LinkedHashMap<>();
        c.settings.put("app", "Order Check");
        Map<String, String> files = unzip(c);
        assertEquals(Arrays.asList(Export.CSV, Export.SETTINGS, Export.README), new ArrayList<>(files.keySet()));
        assertTrue(files.get(Export.CSV).startsWith("date_time,"));
        assertTrue(files.get(Export.README).contains("offers.csv: the offers the bubble showed (2)"));

        c.history = null;
        c.photo = new byte[] {1, 2, 3};
        files = unzip(c);
        assertEquals(Arrays.asList(Export.SETTINGS, Export.PHOTO, Export.README), new ArrayList<>(files.keySet()));
        assertFalse(files.get(Export.README).contains(Export.CSV));
    }

    private static Map<String, String> unzip(Export.Contents c) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Export.write(out, c);
        Map<String, String> files = new LinkedHashMap<>();
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(out.toByteArray()))) {
            ZipEntry e;
            while ((e = in.getNextEntry()) != null) {
                ByteArrayOutputStream b = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
                files.put(e.getName(), new String(b.toByteArray(), StandardCharsets.UTF_8));
            }
        }
        return files;
    }
}
