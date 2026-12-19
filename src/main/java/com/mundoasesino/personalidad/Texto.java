package com.mundoasesino.personalidad;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Limpieza de texto: mayusculas, tildes, simbolos, letras repetidas y abreviaturas comunes. */
public final class Texto {
    private Texto() {}

    private static final Map<String, String> ABREV = Map.ofEntries(
            Map.entry("q", "que"), Map.entry("k", "que"), Map.entry("ke", "que"),
            Map.entry("xq", "porque"), Map.entry("pq", "porque"), Map.entry("porq", "porque"),
            Map.entry("xk", "porque"), Map.entry("pk", "porque"),
            Map.entry("tmb", "tambien"), Map.entry("tb", "tambien"), Map.entry("bn", "bien"),
            Map.entry("x", "por"), Map.entry("d", "de"));

    private static final Set<String> RELLENO = Set.of("me", "nada", "de", "mucho", "muy", "tan", "ya", "pues");

    public static String normalize(String s) {
        if (s == null) return "";
        s = s.toLowerCase(Locale.ROOT);
        s = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        s = s.replaceAll("[^a-z0-9]+", " ");
        s = s.replaceAll("([a-z0-9])\\1{2,}", "$1");
        StringBuilder sb = new StringBuilder();
        for (String t : s.trim().split(" ")) {
            if (t.isEmpty()) continue;
            String r = ABREV.getOrDefault(t, t);
            if (r.length() >= 4 && r.matches("(?:ja|je|ji|jo|ju)+j?a?")) r = "jajaja";
            else if (r.length() >= 4 && r.matches("(?:ha)+h?a?")) r = "jajaja";
            else if (r.matches("(?:xd)+")) r = "xd";
            if (sb.length() > 0) sb.append(' ');
            sb.append(r);
        }
        return sb.toString();
    }

    public static List<String> tokens(String normalized) {
        List<String> out = new ArrayList<>();
        if (normalized.isEmpty()) return out;
        for (String t : normalized.split(" ")) if (!t.isEmpty()) out.add(t);
        return out;
    }

    /** Quita palabras de relleno: "no me das nada de miedo" -> "no das miedo". */
    public static String stripFiller(String normalized) {
        StringBuilder sb = new StringBuilder();
        for (String t : tokens(normalized)) {
            if (RELLENO.contains(t)) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(t);
        }
        return sb.toString();
    }

    public static double similarity(String a, String b) {
        int max = Math.max(a.length(), b.length());
        if (max == 0) return 1.0;
        return 1.0 - (double) levenshtein(a, b) / max;
    }

    private static int levenshtein(String a, String b) {
        int[] prev = new int[b.length() + 1];
        int[] cur = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) prev[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            cur[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
            }
            int[] t = prev; prev = cur; cur = t;
        }
        return prev[b.length()];
    }
}
