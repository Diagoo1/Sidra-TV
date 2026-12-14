package com.sidra.tv;

import android.content.Context;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.Collator;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.zip.GZIPInputStream;

/**
 * The towns of the world above 15,000 people with their governorates (GeoNames, CC BY 4.0). Not part of the app: fetched from the
 * library when asked for, then read on the television itself, by country and governorate or by name.
 */
final class Cities {
    private Cities() { }

    static final String FILE = "places/places.dat";

    /** a town, or a governorate (then only ar, en and code) */
    static final class Found {
        String ar, en, cc, code, zone;
        double lat, lng;
    }

    static boolean ready(Context c) { return Library.has(c, FILE); }

    /** as typed and as stored, without the differences people do not type */
    static String plain(String s) {
        s = java.text.Normalizer.normalize(s.toLowerCase(Locale.ROOT), java.text.Normalizer.Form.NFD).replaceAll("\\p{Mn}+", "");
        s = s.replace('ة', 'ه').replace('ى', 'ي').replace('ٱ', 'ا').replace("-", " ").replace("'", "").replaceAll("\\s+", " ").trim();
        s = s.replaceFirst("^(al|el) (?=.{3})", "");
        return s.startsWith("ال") && s.length() > 3 ? s.substring(2) : s;
    }

    private interface Line { void on(String[] f); }

    private static void read(Context c, Line each) {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(new GZIPInputStream(new FileInputStream(Library.file(c, FILE))), StandardCharsets.UTF_8))) {
            for (String line; (line = r.readLine()) != null; ) each.on(line.split("\t", -1));
        } catch (IOException | NumberFormatException ignored) { }
    }

    private static Found town(String[] f) {
        Found k = new Found();
        int bar = f[0].indexOf('|');
        k.en = bar < 0 ? f[0] : f[0].substring(0, bar);
        k.ar = f[6].isEmpty() ? k.en : f[6].split(",")[0];
        k.cc = f[1];
        k.code = f[2];
        k.lat = Double.parseDouble(f[3]);
        k.lng = Double.parseDouble(f[4]);
        k.zone = zone(f[5]);
        return k;
    }

    /** the Arab countries first, in this order, then the rest by name */
    static List<String> countries(Context c, boolean ar) {
        Set<String> all = new LinkedHashSet<>();
        read(c, f -> { if (f.length == 7) all.add(f[1]); });
        List<String> out = new ArrayList<>(), rest = new ArrayList<>(all);
        for (String cc : "SA EG AE KW QA BH OM YE JO PS LB SY IQ SD LY TN DZ MA".split(" ")) if (rest.remove(cc)) out.add(cc);
        Collator order = Collator.getInstance(ar ? new Locale("ar") : Locale.ENGLISH);
        rest.sort((a, b) -> order.compare(country(a, ar), country(b, ar)));
        out.addAll(rest);
        return out;
    }

    /** the governorates of one country, by name */
    static List<Found> regions(Context c, String cc, boolean ar) {
        Map<String, Found> names = new HashMap<>();
        Set<String> here = new LinkedHashSet<>();
        read(c, f -> {
            if (f.length == 4 && f[0].equals("#")) {
                Found k = new Found();
                k.code = f[1];
                k.en = f[2];
                k.ar = f[3].isEmpty() ? f[2] : f[3];
                names.put(k.code, k);
            } else if (f.length == 7 && f[1].equals(cc)) here.add(f[2]);
        });
        List<Found> out = new ArrayList<>();
        for (String code : here) if (names.containsKey(code)) out.add(names.get(code));
        Collator order = Collator.getInstance(ar ? new Locale("ar") : Locale.ENGLISH);
        out.sort((a, b) -> order.compare(ar ? a.ar : a.en, ar ? b.ar : b.en));
        return out;
    }

    /** the towns of one governorate (or of the whole country when code is null), the big ones first */
    static List<Found> towns(Context c, String cc, String code) {
        List<Found> out = new ArrayList<>();
        read(c, f -> { if (f.length == 7 && f[1].equals(cc) && (code == null || f[2].equals(code)) && out.size() < 400) out.add(town(f)); });
        return out;
    }

    /** exact names first, then names that begin with the words, then names that hold them; big cities first in each */
    static List<Found> search(Context c, String typed, int most) {
        String q = plain(typed);
        List<Found> exact = new ArrayList<>(), begins = new ArrayList<>(), holds = new ArrayList<>();
        if (q.length() < 2) return exact;
        read(c, f -> {
            if (f.length != 7) return;
            int best = 0;
            List<String> names = new ArrayList<>(Arrays.asList(f[0].split("\\|")));
            if (!f[6].isEmpty()) names.addAll(Arrays.asList(f[6].split(",")));
            for (String n : names) {
                String p = plain(n);
                best = Math.max(best, p.equals(q) ? 3 : p.startsWith(q) ? 2 : p.contains(q) ? 1 : 0);
            }
            List<Found> into = best == 3 ? exact : best == 2 ? begins : best == 1 ? holds : null;
            if (into != null && into.size() < most) into.add(town(f));
        });
        exact.addAll(begins);
        exact.addAll(holds);
        return exact.size() > most ? new ArrayList<>(exact.subList(0, most)) : exact;
    }

    /** an older television may not know a newer zone's name: then its own clock is used */
    static String zone(String id) {
        try { ZoneId.of(id); return id; } catch (RuntimeException e) { return TimeZone.getDefault().getID(); }
    }

    static String country(String cc, boolean ar) {
        return new Locale("", cc).getDisplayCountry(ar ? new Locale("ar") : Locale.ENGLISH);
    }

    /** the method that country's authorities use */
    static int method(String cc) {
        switch (cc) {
            case "SA": case "BH": case "OM": case "YE": return Place.UMM;
            case "EG": case "SD": return Place.EGYPT;
            case "AE": return Place.DUBAI;
            case "KW": return Place.KUWAIT;
            case "QA": return Place.QATAR;
            case "JO": return Place.JORDAN;
            case "TN": return Place.TUNISIA;
            case "DZ": return Place.ALGERIA;
            case "MA": return Place.MOROCCO;
            case "TR": return Place.TURKEY;
            case "MY": return Place.MALAYSIA;
            case "ID": return Place.INDONESIA;
            case "US": case "CA": return Place.ISNA;
            case "PK": case "IN": case "BD": case "AF": return Place.KARACHI;
            default: return Place.MWL;
        }
    }
}
