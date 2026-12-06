package com.uaeitjobs.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Normalises and expands user search queries for PostgreSQL full-text, prefix,
 * and trigram matching.
 *
 * <ul>
 *   <li>Preserves quoted phrases ({@code "react native"}), {@code OR}, and {@code -exclude} terms
 *       for {@code websearch_to_tsquery}.</li>
 *   <li>Expands common UAE IT abbreviations/synonyms (k8s → kubernetes, js → javascript, …).</li>
 *   <li>Builds a safe {@code :*} prefix tsquery for partial-word typing ({@code kuber} → {@code kuber:*}).</li>
 * </ul>
 */
public final class SearchQueryExpander {

    private static final Pattern TOKEN = Pattern.compile("\"([^\"]+)\"|(\\S+)");
    private static final Pattern SAFE_WORD = Pattern.compile("[\\p{L}\\p{N}]{2,}");

    private static final Map<String, String> SYNONYMS = new LinkedHashMap<>();
    static {
        SYNONYMS.put("k8s",        "(k8s OR kubernetes)");
        SYNONYMS.put("js",         "(js OR javascript)");
        SYNONYMS.put("ts",         "(ts OR typescript)");
        SYNONYMS.put("golang",     "(golang OR go)");
        SYNONYMS.put(".net",       "(dotnet OR csharp)");
        SYNONYMS.put("dotnet",     "(dotnet OR csharp)");
        SYNONYMS.put("c#",         "(csharp OR dotnet)");
        SYNONYMS.put("postgres",   "(postgres OR postgresql)");
        SYNONYMS.put("reactjs",    "(react OR reactjs)");
        SYNONYMS.put("nodejs",     "(node OR nodejs)");
        SYNONYMS.put("ml",         "(ml OR \"machine learning\")");
        SYNONYMS.put("ai",         "(ai OR \"artificial intelligence\")");
        SYNONYMS.put("qa",         "(qa OR \"quality assurance\" OR sdet)");
        SYNONYMS.put("sre",        "(sre OR \"site reliability\" OR devops)");
        SYNONYMS.put("fe",         "(fe OR frontend)");
        SYNONYMS.put("be",         "(be OR backend)");
        SYNONYMS.put("fullstack",  "(fullstack OR \"full stack\")");
        SYNONYMS.put("infosec",    "(infosec OR cybersecurity)");
        SYNONYMS.put("fab",        "(fab OR \"first abu dhabi bank\")");
        SYNONYMS.put("adib",       "(adib OR \"abu dhabi islamic bank\")");
        SYNONYMS.put("enbd",       "(enbd OR \"emirates nbd\")");
    }

    private static final Map<String, String> PREFIX_SYNONYMS = Map.ofEntries(
            Map.entry("qa",  "(qa | sdet | (quality <-> assurance))"),
            Map.entry("ai",  "(ai | (artificial <-> intelligence))"),
            Map.entry("ml",  "(ml | (machine <-> learning))"),
            Map.entry("k8s", "(k8s | kubernetes)"),
            Map.entry("js",  "(js | javascript)"),
            Map.entry("ts",  "(ts | typescript)"),
            Map.entry("fe",  "(fe | frontend)"),
            Map.entry("be",  "(be | backend)")
    );

    private SearchQueryExpander() {}

    /** Clean raw input for trigram similarity and exact-substring boosting. */
    public static String cleanRaw(String q) {
        if (q == null || q.isBlank()) return "";
        return q.replaceAll("[\"]", "").replaceAll("\\s+", " ").trim();
    }

    /** Expand known tech abbreviations while keeping quotes, OR, and -exclusions intact. */
    public static String expandForWebsearch(String q) {
        if (q == null || q.isBlank()) return "";
        String trimmed = q.trim();
        // If user explicitly wrote boolean OR / quotes / exclusions, preserve structure and only expand bare words
        Matcher m = TOKEN.matcher(trimmed);
        List<String> out = new ArrayList<>();
        while (m.find()) {
            String quoted = m.group(1);
            if (quoted != null) {
                out.add("\"" + quoted + "\"");
                continue;
            }
            String word = m.group(2);
            if ("OR".equals(word) || word.startsWith("-")) {
                out.add(word);
                continue;
            }
            String lower = word.toLowerCase(Locale.ROOT);
            out.add(SYNONYMS.getOrDefault(lower, word));
        }
        return String.join(" ", out);
    }

    /**
     * Build a safe Postgres {@code to_tsquery} string with {@code :*} prefix matching
     * (e.g. {@code "kuber dev"} → {@code "kuber:* & dev:*"}).
     * Returns empty string when no safe prefix tokens exist or when boolean/negation syntax is used.
     */
    public static String buildPrefixTsQuery(String q) {
        if (q == null || q.isBlank()) return "";
        String trimmed = q.trim();
        if (trimmed.contains("\"") || trimmed.contains(" OR ") || trimmed.contains(" -") || trimmed.startsWith("-")) {
            return "";
        }
        Matcher m = SAFE_WORD.matcher(trimmed.toLowerCase(Locale.ROOT));
        List<String> tokens = new ArrayList<>();
        while (m.find() && tokens.size() < 5) {
            tokens.add(m.group());
        }
        if (tokens.isEmpty() || (tokens.size() == 1 && tokens.get(0).length() < 3)) {
            return "";
        }
        List<String> parts = new ArrayList<>(tokens.size());
        for (String tok : tokens) {
            String syn = PREFIX_SYNONYMS.get(tok);
            if (syn != null) {
                parts.add(syn);
            } else if (tok.length() >= 3) {
                parts.add(tok + ":*");
            } else {
                // Keep 2-char tokens (e.g. go, ui, ux, bi) exact rather than dropping them
                parts.add(tok);
            }
        }
        return String.join(" & ", parts);
    }
}
