package com.uaeitjobs.service.ingest.pipeline;

import com.uaeitjobs.entity.Job;
import com.uaeitjobs.repository.JobRepository;
import com.uaeitjobs.service.AsyncDescriptionEnhancer;
import com.uaeitjobs.service.ingest.IngestedJob;
import com.uaeitjobs.service.ingest.pipeline.description.HeuristicDescriptionFormatter;
import com.uaeitjobs.util.JobCategoryClassifier;
import com.uaeitjobs.util.SlugGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import jakarta.annotation.PostConstruct;
import java.net.URI;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The intelligence layer's main entry point.
 *
 *   Source (Adzuna/RemoteOK/JSearch) → IngestedJob → JobIngestPipeline.process()
 *
 * The pipeline:
 *   1. Hard reject obvious noise (non-UAE, blocklisted titles)
 *   2. Normalise title / company / city / seniority / work-mode
 *   3. Extract technologies → JSONB + has_* booleans
 *   4. Score 0-100 — drop below 70
 *   5. Compute dedup hash and run L1 / L2 / L3 resolution
 *   6. INSERT new or UPDATE existing with last_seen_at + duplicate_source_count++
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class JobIngestPipeline {

    private final Normalizers normalizers;
    private final TechnologyExtractor techExtractor;
    private final RelevanceScorer scorer;
    private final DedupResolver dedup;
    private final JobDescriptionFormatter descriptionFormatter;
    private final HeuristicDescriptionFormatter heuristicFormatter;
    private final AsyncDescriptionEnhancer asyncDescriptionEnhancer;
    private final JobRepository jobRepository;
    private final CompanyLogoResolver logoResolver;

    /**
     * Comma-separated allowlist of publisher domains / names that an
     * ingested job must come from. Empty (default) disables the filter
     * so every job goes through.
     * <p>Matching is case-insensitive substring on both
     * {@code publisher} and the host of {@code applyUrl}.
     * <p>Example: {@code linkedin,bayt,naukrigulf,naukri.com,
     * gulftalent,indeed,talentmate,dubai careers,tamm,nafis,u.ae}
     */
    @Value("${app.ingest.publisher-allowlist:}")
    private String publisherAllowlistRaw;

    private Set<String> publisherAllowlist = Set.of();

    @PostConstruct
    void initPublisherAllowlist() {
        if (publisherAllowlistRaw == null || publisherAllowlistRaw.isBlank()) {
            publisherAllowlist = Set.of();
            log.info("Publisher allowlist disabled — all ingested jobs accepted (apart from existing filters).");
            return;
        }
        publisherAllowlist = Arrays.stream(publisherAllowlistRaw.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> s.toLowerCase(Locale.ROOT))
                .collect(java.util.stream.Collectors.toCollection(HashSet::new));
        log.info("Publisher allowlist active ({} entries): {}", publisherAllowlist.size(), publisherAllowlist);
    }

    /**
     * Returns true when no allowlist is configured (accept-all) OR when
     * the publisher name / apply URL host matches one of the entries.
     */
    private boolean isPublisherAllowed(IngestedJob incoming) {
        if (publisherAllowlist.isEmpty()) return true;
        String publisher = incoming.publisher();
        if (publisher != null) {
            String p = publisher.toLowerCase(Locale.ROOT);
            for (String allowed : publisherAllowlist) {
                if (p.contains(allowed)) return true;
            }
        }
        String applyUrl = incoming.applyUrl();
        if (applyUrl != null && !applyUrl.isBlank()) {
            try {
                String host = URI.create(applyUrl).getHost();
                if (host != null) {
                    String h = host.toLowerCase(Locale.ROOT);
                    for (String allowed : publisherAllowlist) {
                        if (h.contains(allowed)) return true;
                    }
                }
            } catch (Exception ignored) {
                // malformed URL — fall through and reject
            }
        }
        return false;
    }

    public sealed interface Outcome {
        record Inserted(Job job)                          implements Outcome {}
        record Updated(Job job, DedupResolver.Level level) implements Outcome {}
        record Rejected(Stage stage, String reason)       implements Outcome {}
    }
    public enum Stage { HARD, SCORE, PERSIST }

    @Transactional
    public Outcome process(IngestedJob incoming) {
        // ── 1. Hard reject ────────────────────────────────────────
        // Always pass "AE" as country — this is a UAE-only platform and every
        // ingested job is implicitly in the UAE. Without this, jobs where the
        // description doesn't explicitly mention "UAE/Dubai" (e.g. short JSearch
        // v2 descriptions) were being hard-rejected by the UAE-location check.
        if (scorer.hardReject(incoming.title(), incoming.locationUae(), "AE", incoming.description())) {
            return new Outcome.Rejected(Stage.HARD, "non-UAE or blocklisted title");
        }
        if (!isPublisherAllowed(incoming)) {
            return new Outcome.Rejected(Stage.HARD,
                    "publisher not in allowlist: " + incoming.publisher() + " / " + incoming.applyUrl());
        }

        // ── 2. Normalise ──────────────────────────────────────────
        String rawTitle  = incoming.title();
        String normTitle = normalizers.normalizeTitle(rawTitle);
        String normCompany = normalizers.normalizeCompany(incoming.companyName());
        Normalizers.LocaleInfo locale = normalizers.normalizeLocation(
                incoming.locationUae(), incoming.emirate(), null);
        String seniority = normalizers.classifySeniority(rawTitle, incoming.description());
        String workMode  = normalizers.classifyWorkMode(rawTitle, incoming.description(), incoming.remoteUae());

        // ── 3. Technology extraction (operates on a new Job we'll mutate) ──
        Job job = new Job();
        job.setRawTitle(rawTitle);
        job.setNormalizedTitle(normTitle);
        job.setNormalizedCompanyName(normCompany);
        job.setCity(locale.city());
        job.setEmirate(locale.emirate());
        job.setCountry(locale.country());
        job.setSeniority(seniority);
        job.setWorkMode(workMode);

        String haystack = (safe(rawTitle) + " " + safe(incoming.description()) + " " + safe(incoming.requirements()))
                .toLowerCase(Locale.ROOT);
        techExtractor.applyTo(job, haystack);

        int techCount = techExtractor.extractKeys(haystack).size();

        // ── 4. Score ─────────────────────────────────────────────
        List<RelevanceScorer.Reason> reasons = new ArrayList<>();
        int score = scorer.score(rawTitle, incoming.description(), techCount, reasons);
        job.setRelevanceScore(score);
        job.setRelevanceReasons(serialiseReasons(reasons));
        if (score < RelevanceScorer.MIN_SCORE) {
            return new Outcome.Rejected(Stage.SCORE, "score=" + score);
        }

        // ── 5. Dedup ─────────────────────────────────────────────
        String hash = dedup.hash(normCompany, normTitle, locale.city());
        DedupResolver.Match match = dedup.resolve(
                incoming.source(), incoming.externalJobId(),
                hash, normTitle, normCompany, locale.city());

        OffsetDateTime now = OffsetDateTime.now();
        String raw = safe(incoming.description());
        if (match.isDuplicate()) {
            Job existing = match.existing();
            boolean contentChanged = !existing.isActive();
            existing.setActive(true);

            boolean crossSource = incoming.source() != null
                    && existing.getExternalSource() != null
                    && !incoming.source().equalsIgnoreCase(existing.getExternalSource());
            if (crossSource) {
                existing.setDuplicateSourceCount(existing.getDuplicateSourceCount() + 1);
                contentChanged = true;
            }

            if ("linkedin".equalsIgnoreCase(incoming.source())
                    && incoming.applyUrl() != null && !incoming.applyUrl().isBlank()
                    && (existing.getLinkedinUrl() == null || existing.getLinkedinUrl().isBlank())) {
                existing.setLinkedinUrl(incoming.applyUrl());
                contentChanged = true;
            }

            if (IngestMergePolicy.shouldUpgradeApplyUrl(existing.getApplyUrl(), incoming.applyUrl(),
                    existing.getExternalSource(), incoming.source())) {
                existing.setApplyUrl(incoming.applyUrl());
                if (incoming.publisher() != null && !incoming.publisher().isBlank()) {
                    existing.setPublisher(incoming.publisher());
                }
                String upgradedDomain = logoResolver.domain(
                        incoming.applyUrl(), existing.getLinkedinUrl(), existing.getCompanyName());
                if (upgradedDomain != null) {
                    existing.setCompanyDomain(upgradedDomain);
                    existing.setCompanyLogoUrl(logoResolver.resolve(
                            incoming.applyUrl(), existing.getLinkedinUrl(), existing.getCompanyName()));
                }
                contentChanged = true;
            } else if ((existing.getPublisher() == null || existing.getPublisher().isBlank())
                    && incoming.publisher() != null && !incoming.publisher().isBlank()) {
                existing.setPublisher(incoming.publisher());
                contentChanged = true;
            }

            if (IngestMergePolicy.shouldUpgradeDescription(existing.getDescription(), raw)) {
                var sections = descriptionFormatter.parseSections(raw);
                existing.setDescription(descriptionFormatter.format(raw));
                existing.setDescriptionSections(descriptionFormatter.toJson(sections));
                existing.setDescriptionHtml(heuristicFormatter.toHtml(raw));
                techExtractor.applyTo(existing, haystack);
                existing.setSeniority(seniority);
                existing.setWorkMode(workMode);
                existing.setRemoteUae("remote".equals(workMode) || incoming.remoteUae());
                existing.setRelevanceScore(score);
                existing.setRelevanceReasons(serialiseReasons(reasons));
                String category = JobCategoryClassifier.classify(existing.getNormalizedTitle(), raw);
                if (category != null) existing.setJobCategory(category);
                contentChanged = true;
            }

            if (existing.getEmirate() == null && locale.emirate() != null) {
                existing.setEmirate(locale.emirate());
                existing.setCity(locale.city());
                existing.setLocationUae(incoming.locationUae());
                contentChanged = true;
            }
            if (existing.getSalaryMin() == null && incoming.salaryMin() != null) {
                existing.setSalaryMin(incoming.salaryMin());
                existing.setSalaryMax(incoming.salaryMax());
                if (incoming.salaryCurrency() != null) existing.setSalaryCurrency(incoming.salaryCurrency());
                contentChanged = true;
            }
            if (incoming.linkedinEasyApply() != null
                    && !incoming.linkedinEasyApply().equals(existing.getLinkedinEasyApply())) {
                existing.setLinkedinEasyApply(incoming.linkedinEasyApply());
                contentChanged = true;
            }

            // Always extend expiration & lastSeenAt unless we already touched this unchanged row < 12h ago
            boolean needsHeartbeat = existing.getLastSeenAt() == null
                    || existing.getLastSeenAt().isBefore(now.minusHours(12));
            if (contentChanged || needsHeartbeat) {
                existing.setLastSeenAt(now);
                existing.setExpiresAt(now.plusDays(30));
                jobRepository.save(existing);
            }
            return new Outcome.Updated(existing, match.level());
        }

        // ── 6. Persist new ────────────────────────────────────────
        try {
            populateNewJob(job, incoming, hash, now);
            if ("linkedin".equalsIgnoreCase(incoming.source())
                    && incoming.applyUrl() != null && !incoming.applyUrl().isBlank()) {
                job.setLinkedinUrl(incoming.applyUrl());
            }
            Job saved = jobRepository.save(job);
            if (raw.length() >= 150) {
                Long savedId = saved.getId();
                String src = incoming.source();
                if (TransactionSynchronizationManager.isSynchronizationActive()) {
                    TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            asyncDescriptionEnhancer.enhance(savedId, raw, src);
                        }
                    });
                } else {
                    asyncDescriptionEnhancer.enhance(savedId, raw, src);
                }
            }
            return new Outcome.Inserted(saved);
        } catch (RuntimeException e) {
            log.warn("Persist failed for '{}': {}", rawTitle, e.getMessage());
            return new Outcome.Rejected(Stage.PERSIST, e.getMessage());
        }
    }

    // ────────────────────────────────────────────────────────────
    private void populateNewJob(Job job, IngestedJob incoming, String dedupHash, OffsetDateTime now) {
        // Title for SEO/UI is the normalized canonical version; raw_title is preserved.
        job.setSlug(uniqueSlug(job.getNormalizedTitle()));
        job.setTitle(job.getNormalizedTitle());
        // CompanyName retains the cleaned brand for display; normalized_company_name is what we filter on.
        String cleanCompany = normalizers.cleanDisplayCompany(incoming.companyName());
        job.setCompanyName(cleanCompany != null ? cleanCompany : incoming.companyName());

        // Three-part description handling:
        //  - description           → plain text  (SEO, JSON-LD, sitemap)
        //  - description_sections  → JSONB array of {heading, items[]} (legacy renderer)
        //  - description_html      → sanitised HTML from the per-vendor formatter
        //                           (primary UI rendering)
        String raw = safe(incoming.description());
        var sections = descriptionFormatter.parseSections(raw);
        job.setDescription(descriptionFormatter.format(raw));
        job.setDescriptionSections(descriptionFormatter.toJson(sections));
        job.setDescriptionHtml(heuristicFormatter.toHtml(raw));

        job.setRequirements(incoming.requirements());
        job.setSalaryMin(incoming.salaryMin());
        job.setSalaryMax(incoming.salaryMax());
        job.setSalaryCurrency(incoming.salaryCurrency() == null ? "AED" : incoming.salaryCurrency());
        job.setJobType(incoming.jobType() == null ? "full_time" : incoming.jobType());
        job.setExperienceLevel(incoming.experienceLevel());
        // Keep location_uae for backward-compatibility with the existing /jobs?location= filter.
        job.setLocationUae(incoming.locationUae());
        job.setSkills("[]");
        job.setSource(incoming.source());
        job.setExternalSource(incoming.source());
        job.setExternalJobId(incoming.externalJobId());
        job.setDedupHash(dedupHash);
        job.setLastSeenAt(now);
        job.setDuplicateSourceCount(1);
        job.setPublisher(incoming.publisher());
        job.setApplyUrl(incoming.applyUrl());
        // Use the source's original posting date when available; fall back to
        // now so the field is never null for newly-ingested rows.
        job.setPostedAt(incoming.postedAt() != null ? incoming.postedAt() : now);
        job.setActive(true);
        job.setFeatured(false);
        job.setExpiresAt(now.plusDays(30));
        // Override remote_uae only if the workMode classifier disagrees.
        job.setRemoteUae("remote".equals(job.getWorkMode()) || incoming.remoteUae());
        job.setLinkedinEasyApply(incoming.linkedinEasyApply());
        job.setImmediateJoiner(false);
        // Company logo — pass the company name so the resolver can fall back
        // to a domain guess when applyUrl points at an aggregator/ATS that
        // we skip (Indeed, Bayt, Workday, etc.). Otherwise these jobs would
        // get NULL logos.
        job.setCompanyDomain(logoResolver.domain(incoming.applyUrl(), null, incoming.companyName()));
        job.setCompanyLogoUrl(logoResolver.resolve(incoming.applyUrl(), null, incoming.companyName()));
        // Job category — re-use the existing classifier on the normalized title for stability.
        String category = JobCategoryClassifier.classify(job.getNormalizedTitle(), incoming.description());
        job.setJobCategory(category == null ? JobCategoryClassifier.OTHER : category);
    }

    private String uniqueSlug(String title) {
        String base = SlugGenerator.from(title).toLowerCase(Locale.ROOT);
        String slug = base;
        int n = 1;
        while (jobRepository.existsBySlug(slug)) {
            slug = base + "-" + n++;
            if (n > 100) { slug = base + "-" + System.currentTimeMillis(); break; }
        }
        return slug;
    }

    private static String serialiseReasons(List<RelevanceScorer.Reason> reasons) {
        if (reasons.isEmpty()) return "[]";
        StringBuilder sb = new StringBuilder("[");
        boolean first = true;
        for (var r : reasons) {
            if (!first) sb.append(',');
            sb.append("{\"rule\":\"").append(r.rule().replace("\"", "\\\""))
                    .append("\",\"delta\":").append(r.delta()).append('}');
            first = false;
        }
        return sb.append(']').toString();
    }

    private static String safe(String s) { return s == null ? "" : s; }
}
