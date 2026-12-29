package com.liskovsoft.smartyoutubetv2.tv.ui.playback;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class Lyrics {
    static final Lyrics MISSING = new Lyrics("Lyrics unavailable");
    static final Lyrics UNSYNCED = new Lyrics("Synchronized lyrics unavailable");
    static final Lyrics INSTRUMENTAL = new Lyrics("Instrumental");
    static final Lyrics LOADING = new Lyrics("Loading lyrics…");
    final String message;
    final List<String> lines = new ArrayList<>();
    final List<Long> times = new ArrayList<>();
    long record;

    private Lyrics(String message) {
        this.message = message;
    }

    private static final Pattern TIME = Pattern.compile("\\[(\\d{1,3}):([0-5]\\d)(?:[.:](\\d{1,3}))?]");
    private static final Pattern OFFSET = Pattern.compile("(?im)^\\s*\\[offset:\\s*([+-]?\\d{1,6})\\s*]\\s*$");

    static Lyrics parse(String lrc) {
        Matcher shift = OFFSET.matcher(lrc);
        int offset = shift.find() ? Integer.parseInt(shift.group(1)) : 0;
        TreeMap<Long, String> sorted = new TreeMap<>();
        for (String row : lrc.split("[\\r\\n]+")) {
            row = row.trim();
            Matcher m = TIME.matcher(row);
            int end = 0;
            List<Long> stamps = new ArrayList<>();
            while (m.find(end) && row.substring(end, m.start()).trim().isEmpty()) {
                String fraction = m.group(3);
                long ms = fraction == null ? 0 : Integer.parseInt((fraction + "00").substring(0, 3));
                ms += 60000L * Integer.parseInt(m.group(1)) + 1000L * Integer.parseInt(m.group(2)) - offset;
                if (ms <= 3600000 && ms >= -2000) stamps.add(Math.max(0, ms));
                end = m.end();
            }
            String text = row.substring(end).trim();
            if (text.length() > 512 || text.matches("^\\[\\d+:.*")) continue;
            for (long ms : stamps) {
                if (!sorted.containsKey(ms) || sorted.get(ms).isEmpty()) sorted.put(ms, text);
                if (sorted.size() > 1500) return UNSYNCED;
            }
        }
        Lyrics result = new Lyrics(null);
        boolean words = false;
        for (Map.Entry<Long, String> entry : sorted.entrySet()) {
            result.times.add(entry.getKey());
            result.lines.add(entry.getValue());
            words |= !entry.getValue().isEmpty();
        }
        return words ? result : UNSYNCED;
    }

    int at(long position) {
        int index = java.util.Collections.binarySearch(times, position);
        return index >= 0 ? index : -index - 2;
    }

    private static final String MOD = "(?:sped[ -]?up|slowed(?: down)?|reverb(?:ed)?|bass boosted|official (?:audio|(?:music )?video)|lyrics?|lyric video|(?:\\d{4} )?remaster(?:ed)?(?: \\d{4})?)";
    private static final Pattern SUFFIX = Pattern.compile("(?i)\\s*(?:[\\[(]\\s*|\\s+[-–—|]\\s+)(" + MOD +
            "(?:\\s*(?:[+,&/]|and)\\s*" + MOD + ")*)\\s*[\\])]?$");
    private static final Pattern BARE = Pattern.compile("(?i)\\s+(official (?:audio|(?:music )?video)|sped up|slowed(?: down)?(?:\\s*[+&]\\s*reverb)?|bass boosted|lyrics|remastered)$");

    static String clean(String title) {
        String name = title.trim();
        while (true) {
            String shorter = SUFFIX.matcher(name).replaceFirst("").trim();
            if (shorter.equals(name)) shorter = BARE.matcher(name).replaceFirst("").trim();
            if (shorter.isEmpty() || shorter.equals(name)) return name;
            name = shorter;
        }
    }

    private static String key(String text) {
        return text.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{M}\\p{N}]", "");
    }

    private static int version(String raw) {
        String suffix = key(raw.substring(clean(raw).length()));
        return (suffix.contains("spedup") ? 1 : 0) | (suffix.contains("slowed") ? 2 : 0)
                | (suffix.contains("reverb") ? 4 : 0) | (suffix.contains("bassboosted") ? 8 : 0)
                | (suffix.contains("remaster") ? 16 : 0);
    }

    static final class Query {
        final String title, artist, album;
        final int seconds, edit;
        final boolean credited;

        Query(String raw, String channel, String album, int seconds) {
            String[] parts = clean(raw).split("\\s+[-–—]\\s+", 2);
            credited = parts.length == 2 || channel.endsWith(" - Topic");
            artist = parts.length == 2 ? parts[0] : channel.replaceFirst("(?i)( - Topic|VEVO)$", "").trim();
            title = parts[parts.length - 1];
            edit = version(raw.trim());
            this.album = album;
            this.seconds = seconds;
        }

        Lyrics choose(JSONArray records) {
            JSONObject best = null;
            String songKey = key(title);
            String artistKey = key(artist);
            if (songKey.isEmpty() || artistKey.isEmpty()) return MISSING;
            double score = -1;
            boolean aligned = false;
            for (int i = 0; i < Math.min(20, records.length()); i++) {
                JSONObject item = records.optJSONObject(i);
                if (item == null || item.optLong("id") <= 0) continue;
                String name = item.optString("trackName");
                if (!songKey.equals(key(clean(name)))) continue;
                if (!artistKey.equals(key(item.optString("artistName")))) continue;
                double duration = item.optDouble("duration", -1);
                if (duration <= 0 || Double.isNaN(duration)) continue;
                double delta = Math.abs(seconds - duration);
                int difference = edit ^ version(name);
                // Only a close match for the same speed variant can drive the media clock.
                if (delta > (credited ? 5 : 2) || (difference & 3) != 0) continue;
                boolean sync = delta <= 2;
                double rank = (difference == 0 ? 3 : 0) + (sync ? 6 : 0) - delta;
                if (!album.isEmpty() && key(album).equals(key(item.optString("albumName")))) rank += 2;
                if (!item.isNull("syncedLyrics")) rank += 1;
                if (rank > score || best == null) {
                    best = item;
                    score = rank;
                    aligned = sync;
                }
            }
            if (best == null) return MISSING;
            if (best.optBoolean("instrumental")) return INSTRUMENTAL;
            if (best.isNull("syncedLyrics") || best.optString("syncedLyrics").trim().isEmpty())
                return best.isNull("plainLyrics") || best.optString("plainLyrics").trim().isEmpty() ? MISSING : UNSYNCED;
            if (!aligned) return UNSYNCED;
            Lyrics result = parse(best.optString("syncedLyrics"));
            if (result.message == null) {
                if (result.times.get(result.times.size() - 1) > seconds * 1000L + 2000) return UNSYNCED;
                result.record = best.optLong("id");
            }
            return result;
        }
    }
}
