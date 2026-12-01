package itzglecni.customhitboxes.gui;

import java.util.Locale;

// Search for the Hitboxes tab. Caps, spaces and small typos don't matter:
// "ELy tra", "elY T R a", "eLytr", "ely" and "eltra" all find Elytra.
public final class FuzzySearch {
    private FuzzySearch() {
    }

    // Lower case, letters and digits only.
    public static String simplify(String text) {
        if (text == null) {
            return "";
        }
        StringBuilder out = new StringBuilder(text.length());
        String lower = text.toLowerCase(Locale.ROOT);
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            if (Character.isLetterOrDigit(c)) {
                out.append(c);
            }
        }
        return out.toString();
    }

    // How well the query matches the text: 0 = no match, higher = better.
    public static int score(String query, String text) {
        String q = simplify(query);
        if (q.isEmpty()) {
            return 1;
        }
        String t = simplify(text);
        if (t.isEmpty()) {
            return 0;
        }
        if (t.equals(q)) {
            return 1000;
        }
        if (t.startsWith(q)) {
            return 900 - Math.min(100, t.length() - q.length());
        }
        if (wordStartsWith(text, q)) {
            return 800 - Math.min(100, t.length() - q.length());
        }
        if (t.contains(q)) {
            return 700 - Math.min(100, t.indexOf(q));
        }
        if (isSubsequence(q, t) && q.length() >= 3 && q.charAt(0) == t.charAt(0)) {
            return 500 - Math.min(100, t.length() - q.length());
        }
        int allowed = q.length() >= 7 ? 2 : (q.length() >= 4 ? 1 : 0);
        if (allowed > 0) {
            int distance = bestDistance(q, t);
            if (distance <= allowed) {
                return 300 - distance * 50;
            }
        }
        return 0;
    }

    // "Wind Charge" matches "charge": a word in the original text starts with the query.
    private static boolean wordStartsWith(String text, String q) {
        String lower = text.toLowerCase(Locale.ROOT);
        for (int i = 0; i < lower.length(); i++) {
            boolean wordStart = i == 0 || !Character.isLetterOrDigit(lower.charAt(i - 1));
            if (wordStart && simplify(lower.substring(i)).startsWith(q)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isSubsequence(String q, String t) {
        int i = 0;
        for (int j = 0; j < t.length() && i < q.length(); j++) {
            if (q.charAt(i) == t.charAt(j)) {
                i++;
            }
        }
        return i == q.length();
    }

    // Fewest typos (wrong, missing, extra or swapped letters) to turn the query into any part of the text.
    private static int bestDistance(String q, String t) {
        int n = q.length();
        int m = t.length();
        int[][] d = new int[n + 1][m + 1];
        for (int i = 0; i <= n; i++) {
            d[i][0] = i;
        }
        // Starting anywhere in the text costs nothing.
        for (int j = 0; j <= m; j++) {
            d[0][j] = 0;
        }
        for (int i = 1; i <= n; i++) {
            for (int j = 1; j <= m; j++) {
                int cost = q.charAt(i - 1) == t.charAt(j - 1) ? 0 : 1;
                int best = Math.min(Math.min(d[i - 1][j] + 1, d[i][j - 1] + 1), d[i - 1][j - 1] + cost);
                if (i > 1 && j > 1 && q.charAt(i - 1) == t.charAt(j - 2) && q.charAt(i - 2) == t.charAt(j - 1)) {
                    best = Math.min(best, d[i - 2][j - 2] + 1);
                }
                d[i][j] = best;
            }
        }
        int best = Integer.MAX_VALUE;
        // Ending anywhere in the text costs nothing.
        for (int j = 0; j <= m; j++) {
            best = Math.min(best, d[n][j]);
        }
        return best;
    }
}
