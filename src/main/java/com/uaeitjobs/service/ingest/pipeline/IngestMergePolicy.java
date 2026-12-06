package com.uaeitjobs.service.ingest.pipeline;

import java.net.URI;
import java.util.Locale;

/**
 * Decision rules for merging a re-discovered job with an existing database row.
 *
 * Keeps direct employer / ATS apply URLs ahead of job boards and meta-aggregators,
 * and decides when a stub description should be replaced by a richer scrape.
 */
final class IngestMergePolicy {

    private IngestMergePolicy() {}

    /**
     * Rank apply URLs so direct company / ATS URLs win over job boards and aggregators.
     *  3 = direct company careers site or ATS (Greenhouse, Lever, Ashby, Workable, Oracle, Workday)
     *  2 = major job board (LinkedIn, NaukriGulf, Bayt, GulfTalent, Indeed)
     *  1 = meta-aggregator (RemoteOK, Himalayas, Remotive, CareerJet, Adzuna, BeBee)
     */
    static int urlPriority(String url) {
        if (url == null || url.isBlank()) return 0;
        String host;
        try {
            host = URI.create(url.trim()).getHost();
        } catch (Exception e) {
            return 1;
        }
        if (host == null || host.isBlank()) return 1;
        String h = host.toLowerCase(Locale.ROOT);
        if (h.contains("himalayas.") || h.contains("remoteok.") || h.contains("remotive.")
                || h.contains("careerjet.") || h.contains("adzuna.") || h.contains("bebee.")
                || h.contains("trabajo.") || h.contains("learn4good.") || h.contains("jobilize.")) {
            return 1;
        }
        if (h.contains("linkedin.com") || h.contains("naukrigulf.com")
                || h.contains("bayt.com") || h.contains("gulftalent.com") || h.contains("indeed.com")) {
            return 2;
        }
        return 3;
    }

    static boolean shouldUpgradeApplyUrl(String existingUrl, String incomingUrl,
                                         String existingSource, String incomingSource) {
        if (incomingUrl == null || incomingUrl.isBlank()) return false;
        if (existingUrl == null || existingUrl.isBlank()) return true;
        int currentPrio = urlPriority(existingUrl);
        int nextPrio = urlPriority(incomingUrl);
        if (nextPrio > currentPrio) return true;
        if (nextPrio < currentPrio) return false;
        return existingSource != null && existingSource.equalsIgnoreCase(incomingSource);
    }

    static boolean shouldUpgradeDescription(String existingDesc, String incomingDesc) {
        String inc = incomingDesc == null ? "" : incomingDesc.trim();
        if (inc.length() < 250) return false;
        String cur = existingDesc == null ? "" : existingDesc.trim();
        return cur.length() < 350 || inc.length() > cur.length() + 150;
    }
}
