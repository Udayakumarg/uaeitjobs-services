package com.uaeitjobs.controller.seo;

import java.util.List;

import static com.uaeitjobs.controller.seo.JobSeoPage.esc;
import static com.uaeitjobs.controller.seo.JobSeoPage.jsonString;

/**
 * Builds crawler-facing HTML (with canonical tags, Open Graph, JSON-LD, and internal links)
 * for non-job public routes: home page, browse/hub pages, and hiring company pages.
 *
 * <p>Kept free of Spring/JPA entity types so it can be unit-tested in isolation.
 */
public final class HubSeoPage {

    private HubSeoPage() {}

    public record JobItem(
            long id,
            String title,
            String company,
            String location,
            String datePosted,
            boolean remote
    ) {}

    public record CompanyItem(
            String slug,
            String name,
            String city,
            String category,
            String description,
            String websiteUrl,
            String careersUrl,
            String techFocus
    ) {}

    public static String homeHtml(String publicUrl, long totalJobs, long totalCompanies, List<JobItem> featuredJobs) {
        String url = publicUrl + "/";
        String title = "UAEITJOBS — Tech & IT jobs in Dubai, Abu Dhabi, Sharjah";
        String desc = "UAE-focused IT and technology hiring. Verified UAE employers, curated software, DevOps, data, security, QA and product roles across Dubai, Abu Dhabi, Sharjah and remote-UAE.";
        String image = publicUrl + "/logo-full.png";

        StringBuilder jsonLd = new StringBuilder(1024);
        jsonLd.append("{\"@context\":\"https://schema.org\",\"@graph\":[");
        jsonLd.append("{\"@type\":\"Organization\",\"name\":\"UAEITJOBS\",\"url\":").append(jsonString(publicUrl))
                .append(",\"logo\":").append(jsonString(image))
                .append(",\"sameAs\":[\"https://www.linkedin.com/company/uaeitjobs/\"]},");
        jsonLd.append("{\"@type\":\"WebSite\",\"name\":\"UAEITJOBS\",\"url\":").append(jsonString(publicUrl))
                .append(",\"potentialAction\":{\"@type\":\"SearchAction\",\"target\":")
                .append(jsonString(publicUrl + "/jobs?q={search_term_string}"))
                .append(",\"query-input\":\"required name=search_term_string\"}}]}");

        StringBuilder body = new StringBuilder(4096);
        body.append("<main>\n");
        body.append("  <h1>UAE IT &amp; Technology Jobs</h1>\n");
        body.append("  <p>").append(esc(desc)).append("</p>\n");
        if (totalJobs > 0 || totalCompanies > 0) {
            body.append("  <p>Currently tracking <strong>").append(totalJobs).append("</strong> active IT roles across <strong>")
                    .append(totalCompanies).append("</strong> employers in the UAE.</p>\n");
        }
        body.append("  <section><h2>Browse by Emirate &amp; Stack</h2><ul>\n");
        for (SeoHubCatalog.Hub h : SeoHubCatalog.all().subList(0, Math.min(18, SeoHubCatalog.all().size()))) {
            body.append("    <li><a href=\"").append(esc(publicUrl)).append("/jobs/").append(esc(h.slug())).append("\">")
                    .append(esc(h.title())).append("</a></li>\n");
        }
        body.append("    <li><a href=\"").append(esc(publicUrl)).append("/companies\">UAE Hiring Companies Directory</a></li>\n");
        body.append("  </ul></section>\n");
        if (featuredJobs != null && !featuredJobs.isEmpty()) {
            body.append("  <section><h2>Latest UAE Tech Roles</h2><ul>\n");
            for (JobItem j : featuredJobs) {
                body.append("    <li><a href=\"").append(esc(publicUrl)).append("/jobs/").append(j.id()).append("\">")
                        .append(esc(j.title())).append(" — ").append(esc(j.company())).append("</a>");
                if (j.location() != null && !j.location().isBlank()) {
                    body.append(" (").append(esc(JobSeoPage.cleanLocation(j.location()))).append(")");
                }
                body.append("</li>\n");
            }
            body.append("  </ul></section>\n");
        }
        body.append("</main>\n");

        return wrapDocument(title, desc, url, image, jsonLd.toString(), body.toString());
    }

    public static String jobsHubHtml(
            String publicUrl,
            SeoHubCatalog.Hub hub,
            long totalMatching,
            List<JobItem> jobs
    ) {
        String path = hub == null ? "/jobs" : "/jobs/" + hub.slug();
        String url = publicUrl + path;
        String title = hub == null
                ? "Browse UAE IT & Tech Jobs | UAEITJOBS"
                : hub.title() + " | UAEITJOBS";
        String h1 = hub == null
                ? "Browse UAE IT & Technology Jobs"
                : hub.h1();
        String desc = hub == null
                ? "Search and filter active IT, software engineering, DevOps, data, cybersecurity, QA and product jobs across Dubai, Abu Dhabi, Sharjah and remote-UAE."
                : hub.metaDescription();
        String intro = hub == null
                ? "Explore active software, cloud, data, security, QA, and IT jobs across the United Arab Emirates."
                : hub.intro();
        String image = publicUrl + "/logo-full.png";

        StringBuilder jsonLd = new StringBuilder(2048);
        jsonLd.append("{\"@context\":\"https://schema.org\",\"@graph\":[");
        // BreadcrumbList
        jsonLd.append("{\"@type\":\"BreadcrumbList\",\"itemListElement\":[")
                .append("{\"@type\":\"ListItem\",\"position\":1,\"name\":\"Home\",\"item\":").append(jsonString(publicUrl + "/")).append("},")
                .append("{\"@type\":\"ListItem\",\"position\":2,\"name\":\"UAE IT Jobs\",\"item\":").append(jsonString(publicUrl + "/jobs")).append("}");
        if (hub != null) {
            jsonLd.append(",{\"@type\":\"ListItem\",\"position\":3,\"name\":").append(jsonString(hub.label()))
                    .append(",\"item\":").append(jsonString(url)).append("}");
        }
        jsonLd.append("]},");
        // CollectionPage + ItemList
        jsonLd.append("{\"@type\":\"CollectionPage\",\"name\":").append(jsonString(h1))
                .append(",\"description\":").append(jsonString(desc))
                .append(",\"url\":").append(jsonString(url));
        if (jobs != null && !jobs.isEmpty()) {
            jsonLd.append(",\"mainEntity\":{\"@type\":\"ItemList\",\"numberOfItems\":").append(totalMatching)
                    .append(",\"itemListElement\":[");
            for (int i = 0; i < jobs.size(); i++) {
                JobItem j = jobs.get(i);
                if (i > 0) jsonLd.append(',');
                jsonLd.append("{\"@type\":\"ListItem\",\"position\":").append(i + 1)
                        .append(",\"name\":").append(jsonString(j.title() + " at " + j.company()))
                        .append(",\"url\":").append(jsonString(publicUrl + "/jobs/" + j.id())).append('}');
            }
            jsonLd.append("]}");
        }
        jsonLd.append("}]}");

        StringBuilder body = new StringBuilder(4096);
        body.append("<main>\n");
        body.append("  <nav aria-label=\"Breadcrumb\">")
                .append("<a href=\"").append(esc(publicUrl)).append("/\">Home</a> &rsaquo; ")
                .append("<a href=\"").append(esc(publicUrl)).append("/jobs\">UAE IT Jobs</a>");
        if (hub != null) {
            body.append(" &rsaquo; <span>").append(esc(hub.label())).append("</span>");
        }
        body.append("</nav>\n");
        body.append("  <h1>").append(esc(h1)).append("</h1>\n");
        body.append("  <p>").append(esc(intro)).append("</p>\n");
        if (totalMatching > 0) {
            body.append("  <p><strong>").append(totalMatching).append("</strong> active role")
                    .append(totalMatching == 1 ? "" : "s").append(" currently open.</p>\n");
        }

        if (jobs != null && !jobs.isEmpty()) {
            body.append("  <ul>\n");
            for (JobItem j : jobs) {
                body.append("    <li><a href=\"").append(esc(publicUrl)).append("/jobs/").append(j.id()).append("\">")
                        .append(esc(j.title())).append("</a> — ").append(esc(j.company()));
                String loc = JobSeoPage.cleanLocation(j.location());
                if (!loc.isBlank()) body.append(" &middot; ").append(esc(loc));
                if (j.remote()) body.append(" &middot; Remote UAE");
                if (j.datePosted() != null && !j.datePosted().isBlank()) {
                    body.append(" &middot; ").append(esc(j.datePosted()));
                }
                body.append("</li>\n");
            }
            body.append("  </ul>\n");
        }

        List<String> related = hub != null
                ? hub.relatedSlugs()
                : List.of("dubai", "abu-dhabi", "sharjah", "remote-uae", "backend", "devops", "data-ml", "security");
        body.append("  <section><h2>Explore Related UAE IT Roles</h2><ul>\n");
        for (String relSlug : related) {
            SeoHubCatalog.Hub rel = SeoHubCatalog.find(relSlug).orElse(null);
            if (rel == null) continue;
            body.append("    <li><a href=\"").append(esc(publicUrl)).append("/jobs/").append(esc(rel.slug())).append("\">")
                    .append(esc(rel.title())).append("</a></li>\n");
        }
        body.append("    <li><a href=\"").append(esc(publicUrl)).append("/companies\">Hiring Companies in UAE</a></li>\n");
        body.append("  </ul></section>\n");
        body.append("</main>\n");

        return wrapDocument(title, desc, url, image, jsonLd.toString(), body.toString());
    }

    public static String companiesDirectoryHtml(String publicUrl, List<CompanyItem> companies) {
        String url = publicUrl + "/companies";
        String title = "UAE Tech Companies Hiring Now — Official Career Pages | UAEITJOBS";
        String desc = "Browse UAE employers actively hiring IT, software, cloud, data, and security talent with direct links to official company career pages.";
        String image = publicUrl + "/logo-full.png";

        StringBuilder jsonLd = new StringBuilder(2048);
        jsonLd.append("{\"@context\":\"https://schema.org\",\"@type\":\"CollectionPage\",\"name\":")
                .append(jsonString("UAE IT Hiring Companies"))
                .append(",\"description\":").append(jsonString(desc))
                .append(",\"url\":").append(jsonString(url));
        if (companies != null && !companies.isEmpty()) {
            jsonLd.append(",\"mainEntity\":{\"@type\":\"ItemList\",\"numberOfItems\":").append(companies.size())
                    .append(",\"itemListElement\":[");
            int limit = Math.min(companies.size(), 50);
            for (int i = 0; i < limit; i++) {
                CompanyItem c = companies.get(i);
                if (i > 0) jsonLd.append(',');
                jsonLd.append("{\"@type\":\"ListItem\",\"position\":").append(i + 1)
                        .append(",\"name\":").append(jsonString(c.name()))
                        .append(",\"url\":").append(jsonString(publicUrl + "/companies/" + c.slug())).append('}');
            }
            jsonLd.append("]}");
        }
        jsonLd.append('}');

        StringBuilder body = new StringBuilder(4096);
        body.append("<main>\n");
        body.append("  <nav aria-label=\"Breadcrumb\"><a href=\"").append(esc(publicUrl))
                .append("/\">Home</a> &rsaquo; <span>Hiring Companies</span></nav>\n");
        body.append("  <h1>UAE IT Hiring Companies Directory</h1>\n");
        body.append("  <p>").append(esc(desc)).append("</p>\n");
        if (companies != null && !companies.isEmpty()) {
            body.append("  <ul>\n");
            for (CompanyItem c : companies) {
                body.append("    <li><a href=\"").append(esc(publicUrl)).append("/companies/").append(esc(c.slug())).append("\">")
                        .append(esc(c.name())).append("</a>");
                if (c.city() != null && !c.city().isBlank()) body.append(" &middot; ").append(esc(c.city()));
                if (c.category() != null && !c.category().isBlank()) body.append(" &middot; ").append(esc(c.category()));
                body.append("</li>\n");
            }
            body.append("  </ul>\n");
        }
        body.append("  <p><a href=\"").append(esc(publicUrl)).append("/jobs\">Browse all open UAE IT jobs</a></p>\n");
        body.append("</main>\n");

        return wrapDocument(title, desc, url, image, jsonLd.toString(), body.toString());
    }

    public static String companyDetailHtml(String publicUrl, CompanyItem c) {
        String url = publicUrl + "/companies/" + c.slug();
        String title = c.name() + " — IT & Tech Careers in UAE | UAEITJOBS";
        String desc = (c.description() != null && !c.description().isBlank())
                ? c.name() + ": " + truncate(c.description(), 145)
                : c.name() + " hires IT and technology professionals in " + ((c.city() != null && !c.city().isBlank()) ? c.city() : "the UAE") + ". View careers and open roles.";
        String image = publicUrl + "/logo-full.png";

        StringBuilder jsonLd = new StringBuilder(1024);
        jsonLd.append("{\"@context\":\"https://schema.org\",\"@graph\":[");
        jsonLd.append("{\"@type\":\"BreadcrumbList\",\"itemListElement\":[")
                .append("{\"@type\":\"ListItem\",\"position\":1,\"name\":\"Home\",\"item\":").append(jsonString(publicUrl + "/")).append("},")
                .append("{\"@type\":\"ListItem\",\"position\":2,\"name\":\"Companies\",\"item\":").append(jsonString(publicUrl + "/companies")).append("},")
                .append("{\"@type\":\"ListItem\",\"position\":3,\"name\":").append(jsonString(c.name()))
                .append(",\"item\":").append(jsonString(url)).append("}]},");
        jsonLd.append("{\"@type\":\"Organization\",\"name\":").append(jsonString(c.name()));
        String extUrl = (c.websiteUrl() != null && !c.websiteUrl().isBlank()) ? c.websiteUrl() : c.careersUrl();
        if (extUrl != null && !extUrl.isBlank()) jsonLd.append(",\"url\":").append(jsonString(extUrl));
        if (c.description() != null && !c.description().isBlank()) jsonLd.append(",\"description\":").append(jsonString(c.description()));
        if (c.city() != null && !c.city().isBlank()) {
            jsonLd.append(",\"address\":{\"@type\":\"PostalAddress\",\"addressLocality\":").append(jsonString(c.city()))
                    .append(",\"addressCountry\":\"AE\"}");
        }
        jsonLd.append("}]}");

        StringBuilder body = new StringBuilder(2048);
        body.append("<main>\n");
        body.append("  <nav aria-label=\"Breadcrumb\">")
                .append("<a href=\"").append(esc(publicUrl)).append("/\">Home</a> &rsaquo; ")
                .append("<a href=\"").append(esc(publicUrl)).append("/companies\">Companies</a> &rsaquo; ")
                .append("<span>").append(esc(c.name())).append("</span></nav>\n");
        body.append("  <h1>").append(esc(c.name())).append("</h1>\n");
        if (c.city() != null && !c.city().isBlank()) {
            body.append("  <p>Location: ").append(esc(c.city())).append(", UAE");
            if (c.category() != null && !c.category().isBlank()) body.append(" &middot; ").append(esc(c.category()));
            body.append("</p>\n");
        }
        if (c.description() != null && !c.description().isBlank()) {
            body.append("  <p>").append(esc(c.description())).append("</p>\n");
        }
        if (c.techFocus() != null && !c.techFocus().isBlank()) {
            body.append("  <p>Tech focus: ").append(esc(c.techFocus())).append("</p>\n");
        }
        body.append("  <p><a href=\"").append(esc(publicUrl)).append("/jobs?company=").append(urlEncode(c.name()))
                .append("\">View open roles at ").append(esc(c.name())).append("</a></p>\n");
        body.append("</main>\n");

        return wrapDocument(title, desc, url, image, jsonLd.toString(), body.toString());
    }

    private static String wrapDocument(String title, String desc, String url, String image, String jsonLd, String body) {
        StringBuilder out = new StringBuilder(4096);
        out.append("<!doctype html>\n<html lang=\"en\">\n<head>\n");
        out.append("  <meta charset=\"UTF-8\"/>\n");
        out.append("  <title>").append(esc(title)).append("</title>\n");
        out.append("  <meta name=\"description\" content=\"").append(esc(desc)).append("\"/>\n");
        out.append("  <meta name=\"robots\" content=\"index, follow, max-image-preview:large, max-snippet:-1\"/>\n");
        out.append("  <link rel=\"canonical\" href=\"").append(esc(url)).append("\"/>\n");
        out.append("  <meta property=\"og:type\" content=\"website\"/>\n");
        out.append("  <meta property=\"og:site_name\" content=\"UAEITJOBS\"/>\n");
        out.append("  <meta property=\"og:locale\" content=\"en_AE\"/>\n");
        out.append("  <meta property=\"og:title\" content=\"").append(esc(title)).append("\"/>\n");
        out.append("  <meta property=\"og:description\" content=\"").append(esc(desc)).append("\"/>\n");
        out.append("  <meta property=\"og:url\" content=\"").append(esc(url)).append("\"/>\n");
        out.append("  <meta property=\"og:image\" content=\"").append(esc(image)).append("\"/>\n");
        out.append("  <meta name=\"twitter:card\" content=\"summary_large_image\"/>\n");
        out.append("  <meta name=\"twitter:title\" content=\"").append(esc(title)).append("\"/>\n");
        out.append("  <meta name=\"twitter:description\" content=\"").append(esc(desc)).append("\"/>\n");
        out.append("  <meta name=\"twitter:image\" content=\"").append(esc(image)).append("\"/>\n");
        out.append("  <script type=\"application/ld+json\">").append(jsonLd).append("</script>\n");
        out.append("</head>\n<body>\n").append(body).append("</body>\n</html>\n");
        return out.toString();
    }

    private static String truncate(String s, int max) {
        String clean = s.replaceAll("\\s+", " ").strip();
        if (clean.length() <= max) return clean;
        int cut = clean.lastIndexOf(' ', max - 1);
        if (cut < max / 2) cut = max - 1;
        return clean.substring(0, cut).stripTrailing() + "…";
    }

    private static String urlEncode(String s) {
        return java.net.URLEncoder.encode(s, java.nio.charset.StandardCharsets.UTF_8);
    }
}
