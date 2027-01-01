package com.sidra.tv;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.TreeMap;

/**
 * How many ayat this profile read and heard in the Mushaf, by day and by hour. It stays on the television, among the
 * profile's own choices, so the backup carries it. Kept as "number:read:heard,..." with the days counted from 1970.
 */
final class ReadLog {
    private ReadLog() { }

    static final int DAY = 0, WEEK = 1, MONTH = 2;
    // shortcut: a run of days longer than KEEP shows as KEEP, raise it if anyone gets there
    private static final int KEEP = 400;
    private static final String DAYS = "read_log", HOURS = "read_hours";

    static synchronized void add(Context c, int read, int heard) {
        LocalDateTime now = LocalDateTime.now();
        long day = now.toLocalDate().toEpochDay();
        put(c, DAYS, day, KEEP, read, heard);
        put(c, HOURS, day * 24 + now.getHour(), 48, read, heard);
    }

    private static void put(Context c, String key, long at, int keep, int read, int heard) {
        TreeMap<Long, int[]> all = parse(Prefs.get(c, key, ""));
        int[] one = all.computeIfAbsent(at, k -> new int[2]);
        one[0] += read;
        one[1] += heard;
        while (all.size() > keep) all.pollFirstEntry();
        StringBuilder b = new StringBuilder();
        for (Map.Entry<Long, int[]> e : all.entrySet())
            b.append(b.length() == 0 ? "" : ",").append(e.getKey()).append(':').append(e.getValue()[0]).append(':').append(e.getValue()[1]);
        Prefs.put(c, key, b.toString());
    }

    /** what cannot be read is left out, so one bad entry never costs the others */
    static TreeMap<Long, int[]> parse(String s) {
        TreeMap<Long, int[]> out = new TreeMap<>();
        for (String one : s.split(",")) {
            String[] p = one.split(":");
            try { if (p.length == 3) out.put(Long.parseLong(p[0]), new int[] {Integer.parseInt(p[1]), Integer.parseInt(p[2])}); }
            catch (NumberFormatException ignored) { }
        }
        return out;
    }

    /** {read, heard} for each hour of today, or for each of the last 7 or 30 days; the oldest first */
    static int[][] bars(Context c, int span) {
        int n = span == DAY ? 24 : span == WEEK ? 7 : 30;
        long day = LocalDate.now().toEpochDay(), from = span == DAY ? day * 24 : day - n + 1;
        TreeMap<Long, int[]> all = parse(Prefs.get(c, span == DAY ? HOURS : DAYS, ""));
        int[][] out = new int[n][];
        for (int i = 0; i < n; i++) out[i] = all.getOrDefault(from + i, new int[2]);
        return out;
    }

    static int sum(int[][] bars, int which) {
        int n = 0;
        for (int[] b : bars) n += b[which];
        return n;
    }

    /** the days in a row with something read, up to today; a day not read yet does not break it before it ends */
    static int streak(Context c) {
        TreeMap<Long, int[]> all = parse(Prefs.get(c, DAYS, ""));
        long day = LocalDate.now().toEpochDay();
        if (!read(all, day)) day--;
        int n = 0;
        while (read(all, day - n)) n++;
        return n;
    }

    private static boolean read(TreeMap<Long, int[]> all, long day) {
        int[] d = all.get(day);
        return d != null && d[0] > 0;
    }

    static JSONObject json(Context c) throws JSONException {
        return new JSONObject().put("today", LocalDate.now().toString()).put("hour", LocalDateTime.now().getHour())
                .put("streak", streak(c)).put("hours", new JSONArray(bars(c, DAY))).put("days", new JSONArray(bars(c, MONTH)));
    }
}
