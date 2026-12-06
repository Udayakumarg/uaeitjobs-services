package com.uaeitjobs.controller.seo;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Canonical registry of programmatic UAE IT job landing pages.
 *
 * <p>Kept free of Spring dependencies so both {@code SeoController} and unit tests
 * can use it directly. Every slug here must stay aligned with the frontend
 * {@code src/utils/seoHubs.ts} registry and {@code sitemap.xml}.
 */
public final class SeoHubCatalog {

    private SeoHubCatalog() {}

    public record Hub(
            String slug,
            String label,
            String title,
            String h1,
            String metaDescription,
            String intro,
            String emirate,
            String category,
            boolean remoteOnly,
            List<String> relatedSlugs
    ) {}

    private static final Map<String, Hub> HUBS = new LinkedHashMap<>();

    static {
        // ── Emirates & Remote UAE ────────────────────────────────────────────
        register(new Hub(
                "dubai",
                "Dubai",
                "IT & Tech Jobs in Dubai",
                "IT & Software Engineering Jobs in Dubai",
                "Browse verified IT, software engineering, DevOps, cloud, data, and cybersecurity jobs in Dubai across top employers and job boards.",
                "Explore active technology roles across Dubai (DIFC, Internet City, Business Bay, and hybrid/remote UAE teams), refreshed continuously from employers and leading job boards.",
                "dubai", null, false,
                List.of("backend-dubai", "devops-dubai", "data-ml-dubai", "security-dubai", "abu-dhabi", "remote-uae")
        ));
        register(new Hub(
                "abu-dhabi",
                "Abu Dhabi",
                "IT & Tech Jobs in Abu Dhabi",
                "IT & Technology Jobs in Abu Dhabi",
                "Find software, cloud, AI, cybersecurity, and enterprise IT jobs in Abu Dhabi including Masdar City, ADGM, and Yas Island employers.",
                "Browse active technology, cloud, cybersecurity, and data engineering openings in Abu Dhabi across enterprise, fintech, government-tech, and product teams.",
                "abu_dhabi", null, false,
                List.of("backend-abu-dhabi", "devops-abu-dhabi", "data-ml-abu-dhabi", "security-abu-dhabi", "dubai", "remote-uae")
        ));
        register(new Hub(
                "sharjah",
                "Sharjah",
                "IT & Tech Jobs in Sharjah",
                "IT & Software Jobs in Sharjah",
                "Discover software development, IT support, networking, and tech jobs in Sharjah and the Northern Emirates.",
                "Active IT, software engineering, systems administration, and digital product roles based in Sharjah.",
                "sharjah", null, false,
                List.of("dubai", "ajman", "remote-uae", "backend", "it-support")
        ));
        register(new Hub(
                "ajman",
                "Ajman",
                "IT & Tech Jobs in Ajman",
                "IT & Technology Jobs in Ajman",
                "Latest IT, web development, systems, and technology roles in Ajman, UAE.",
                "Browse active IT and software roles located in Ajman and nearby Northern Emirates.",
                "ajman", null, false,
                List.of("sharjah", "dubai", "remote-uae", "it-support")
        ));
        register(new Hub(
                "ras-al-khaimah",
                "Ras Al Khaimah",
                "IT & Tech Jobs in Ras Al Khaimah",
                "IT & Technology Jobs in Ras Al Khaimah",
                "Explore IT infrastructure, software engineering, and technology jobs in Ras Al Khaimah (RAK), UAE.",
                "Active IT, enterprise systems, and software opportunities in Ras Al Khaimah.",
                "ras_al_khaimah", null, false,
                List.of("dubai", "sharjah", "remote-uae", "it-support")
        ));
        register(new Hub(
                "fujairah",
                "Fujairah",
                "IT & Tech Jobs in Fujairah",
                "IT & Technology Jobs in Fujairah",
                "Find IT, infrastructure, and software roles in Fujairah, UAE.",
                "Active technology and IT operations opportunities based in Fujairah.",
                "fujairah", null, false,
                List.of("dubai", "sharjah", "remote-uae")
        ));
        register(new Hub(
                "umm-al-quwain",
                "Umm Al Quwain",
                "IT & Tech Jobs in Umm Al Quwain",
                "IT & Technology Jobs in Umm Al Quwain",
                "Browse IT and technology jobs in Umm Al Quwain, UAE.",
                "Active IT and technology roles based in Umm Al Quwain.",
                "umm_al_quwain", null, false,
                List.of("sharjah", "ajman", "dubai", "remote-uae")
        ));
        register(new Hub(
                "remote-uae",
                "Remote UAE",
                "Remote IT & Tech Jobs in UAE",
                "Remote IT & Software Jobs (UAE-Friendly)",
                "Browse remote software engineering, DevOps, data, QA, and product roles open to UAE residents and remote-UAE teams.",
                "Curated remote and hybrid-remote tech roles tagged UAE-friendly, covering software, cloud, data, security, and product teams.",
                null, null, true,
                List.of("dubai", "abu-dhabi", "backend", "devops", "fullstack")
        ));

        // ── Tech Stacks / Categories ─────────────────────────────────────────
        register(new Hub(
                "backend",
                "Backend Engineering",
                "Backend Developer Jobs in UAE",
                "Backend Developer & API Engineering Jobs in UAE",
                "Find Java, Node.js, Python, Go, and .NET backend engineering jobs in Dubai, Abu Dhabi, and remote-UAE.",
                "Explore active backend engineering roles across the UAE covering Java/Spring, Node.js, Python, Go, microservices, and distributed systems.",
                null, "backend", false,
                List.of("backend-dubai", "backend-abu-dhabi", "fullstack", "devops", "dubai")
        ));
        register(new Hub(
                "frontend",
                "Frontend Engineering",
                "Frontend Developer Jobs in UAE",
                "Frontend & UI Engineering Jobs in UAE",
                "Browse React, TypeScript, Angular, Next.js, and frontend engineering jobs across Dubai, Abu Dhabi, and UAE.",
                "Active frontend and UI engineering openings across UAE product companies, consultancies, and digital teams.",
                null, "frontend", false,
                List.of("frontend-dubai", "fullstack", "product-design", "dubai", "remote-uae")
        ));
        register(new Hub(
                "fullstack",
                "Full-Stack Engineering",
                "Full-Stack Developer Jobs in UAE",
                "Full-Stack Software Engineer Jobs in UAE",
                "Search full-stack developer roles (React, Node.js, Java, Python, TypeScript) in Dubai, Abu Dhabi, and remote-UAE.",
                "Browse full-stack engineering positions across UAE startups, enterprises, and product teams.",
                null, "fullstack", false,
                List.of("fullstack-dubai", "backend", "frontend", "dubai", "remote-uae")
        ));
        register(new Hub(
                "mobile",
                "Mobile Engineering",
                "Mobile Developer Jobs in UAE (iOS, Android, Flutter)",
                "Mobile App Developer Jobs in UAE",
                "Find iOS, Android, Swift, Kotlin, React Native, and Flutter mobile engineering jobs in Dubai and Abu Dhabi.",
                "Active mobile engineering roles building consumer and enterprise apps across the UAE.",
                null, "mobile", false,
                List.of("frontend", "fullstack", "dubai", "abu-dhabi")
        ));
        register(new Hub(
                "qa",
                "QA & Testing",
                "QA Engineer & Test Automation Jobs in UAE",
                "QA Engineer, SDET & Test Automation Jobs in UAE",
                "Browse QA engineer, SDET, Playwright, Selenium, and manual/automation testing jobs across Dubai and Abu Dhabi.",
                "Active quality assurance, SDET, performance testing, and test automation roles across UAE tech teams.",
                null, "qa", false,
                List.of("backend", "devops", "dubai", "abu-dhabi")
        ));
        register(new Hub(
                "devops",
                "Cloud & DevOps",
                "DevOps, SRE & Cloud Engineer Jobs in UAE",
                "Cloud, DevOps & SRE Jobs in UAE",
                "Discover AWS, Azure, GCP, Kubernetes, Terraform, CI/CD, and SRE engineering jobs in Dubai, Abu Dhabi, and remote-UAE.",
                "Active cloud architecture, DevOps, platform engineering, and SRE openings across UAE enterprises and cloud-native teams.",
                null, "devops", false,
                List.of("devops-dubai", "devops-abu-dhabi", "security", "backend", "remote-uae")
        ));
        register(new Hub(
                "data-ml",
                "Data & AI",
                "Data Engineer, Analytics & AI/ML Jobs in UAE",
                "Data Engineering, BI & AI/ML Jobs in UAE",
                "Find Data Engineer, Data Scientist, ML Engineer, Snowflake, Databricks, and Power BI jobs across Dubai and Abu Dhabi.",
                "Explore data engineering, machine learning, AI, analytics, and BI opportunities in the UAE.",
                null, "data_ml", false,
                List.of("data-ml-dubai", "data-ml-abu-dhabi", "backend", "dubai", "abu-dhabi")
        ));
        register(new Hub(
                "security",
                "Cybersecurity",
                "Cybersecurity, SOC & InfoSec Jobs in UAE",
                "Cybersecurity, AppSec & SOC Jobs in UAE",
                "Browse cybersecurity, SOC analyst, GRC, cloud security, and penetration testing jobs in Dubai and Abu Dhabi.",
                "Active information security, SOC, GRC, cloud security, and AppSec openings across regulated and tech-first UAE organizations.",
                null, "security", false,
                List.of("security-dubai", "security-abu-dhabi", "devops", "dubai", "abu-dhabi")
        ));
        register(new Hub(
                "product-design",
                "Product & Design",
                "Product Manager & UX/UI Design Jobs in UAE",
                "Product Management & UX/UI Design Jobs in UAE",
                "Find Product Manager, Technical PM, UX Designer, and UI/Product Designer jobs in Dubai and Abu Dhabi.",
                "Active tech product management, UX research, and product design roles in the UAE.",
                null, "product_design", false,
                List.of("frontend", "fullstack", "dubai", "abu-dhabi")
        ));
        register(new Hub(
                "it-support",
                "IT & Infrastructure",
                "IT Support, SysAdmin & Network Jobs in UAE",
                "IT Support, SysAdmin & Infrastructure Jobs in UAE",
                "Explore IT Support, System Administrator, Network Engineer, ERP/SAP, and infrastructure jobs across the UAE.",
                "Active IT infrastructure, systems administration, network engineering, and enterprise support roles across all Emirates.",
                null, "it_support", false,
                List.of("dubai", "abu-dhabi", "sharjah", "devops", "security")
        ));

        // ── High-Intent Emirate + Category Combinations ──────────────────────
        register(new Hub(
                "backend-dubai",
                "Backend · Dubai",
                "Backend Developer Jobs in Dubai",
                "Backend Software Engineer Jobs in Dubai",
                "Browse active Java, Node.js, Python, Go, and .NET backend developer jobs in Dubai, UAE.",
                "Verified backend engineering openings in Dubai across fintech, e-commerce, SaaS, and enterprise technology teams.",
                "dubai", "backend", false,
                List.of("dubai", "backend", "fullstack-dubai", "devops-dubai")
        ));
        register(new Hub(
                "frontend-dubai",
                "Frontend · Dubai",
                "Frontend Developer Jobs in Dubai",
                "Frontend & React Developer Jobs in Dubai",
                "Find React, TypeScript, Angular, and frontend engineering jobs in Dubai, UAE.",
                "Active frontend and UI engineering openings based in Dubai.",
                "dubai", "frontend", false,
                List.of("dubai", "frontend", "fullstack-dubai", "product-design")
        ));
        register(new Hub(
                "fullstack-dubai",
                "Full-Stack · Dubai",
                "Full-Stack Developer Jobs in Dubai",
                "Full-Stack Software Engineer Jobs in Dubai",
                "Browse full-stack engineering roles in Dubai across React, Node.js, Java, Python, and cloud stacks.",
                "Active full-stack developer roles with employers hiring in Dubai.",
                "dubai", "fullstack", false,
                List.of("dubai", "fullstack", "backend-dubai", "frontend-dubai")
        ));
        register(new Hub(
                "devops-dubai",
                "DevOps · Dubai",
                "DevOps & Cloud Engineer Jobs in Dubai",
                "DevOps, Cloud & SRE Jobs in Dubai",
                "Find AWS, Azure, Kubernetes, Terraform, and SRE DevOps jobs in Dubai, UAE.",
                "Active cloud, DevOps, and site reliability engineering positions in Dubai.",
                "dubai", "devops", false,
                List.of("dubai", "devops", "security-dubai", "backend-dubai")
        ));
        register(new Hub(
                "data-ml-dubai",
                "Data & AI · Dubai",
                "Data Engineer & AI/ML Jobs in Dubai",
                "Data Engineering, Analytics & AI Jobs in Dubai",
                "Explore Data Engineer, Data Scientist, ML Engineer, and BI analytics roles in Dubai, UAE.",
                "Active data platform, analytics, and machine learning roles in Dubai.",
                "dubai", "data_ml", false,
                List.of("dubai", "data-ml", "backend-dubai", "data-ml-abu-dhabi")
        ));
        register(new Hub(
                "security-dubai",
                "Cybersecurity · Dubai",
                "Cybersecurity Jobs in Dubai",
                "Cybersecurity & InfoSec Jobs in Dubai",
                "Search SOC analyst, AppSec, GRC, and cloud cybersecurity jobs in Dubai, UAE.",
                "Active cybersecurity and information security positions in Dubai.",
                "dubai", "security", false,
                List.of("dubai", "security", "devops-dubai", "security-abu-dhabi")
        ));
        register(new Hub(
                "backend-abu-dhabi",
                "Backend · Abu Dhabi",
                "Backend Developer Jobs in Abu Dhabi",
                "Backend Software Engineer Jobs in Abu Dhabi",
                "Find Java, Python, Go, Node.js, and .NET backend engineering jobs in Abu Dhabi, UAE.",
                "Active backend engineering roles across Abu Dhabi tech, fintech, and enterprise employers.",
                "abu_dhabi", "backend", false,
                List.of("abu-dhabi", "backend", "devops-abu-dhabi", "backend-dubai")
        ));
        register(new Hub(
                "devops-abu-dhabi",
                "DevOps · Abu Dhabi",
                "DevOps & Cloud Engineer Jobs in Abu Dhabi",
                "DevOps, Cloud & SRE Jobs in Abu Dhabi",
                "Browse AWS, Azure, Kubernetes, and cloud infrastructure DevOps roles in Abu Dhabi, UAE.",
                "Active DevOps, cloud platform, and SRE opportunities in Abu Dhabi.",
                "abu_dhabi", "devops", false,
                List.of("abu-dhabi", "devops", "security-abu-dhabi", "devops-dubai")
        ));
        register(new Hub(
                "data-ml-abu-dhabi",
                "Data & AI · Abu Dhabi",
                "Data Engineer & AI Jobs in Abu Dhabi",
                "Data Engineering & AI/ML Jobs in Abu Dhabi",
                "Discover Data Engineer, ML Engineer, AI Researcher, and BI roles in Abu Dhabi, UAE.",
                "Active data, analytics, and artificial intelligence openings in Abu Dhabi.",
                "abu_dhabi", "data_ml", false,
                List.of("abu-dhabi", "data-ml", "backend-abu-dhabi", "data-ml-dubai")
        ));
        register(new Hub(
                "security-abu-dhabi",
                "Cybersecurity · Abu Dhabi",
                "Cybersecurity Jobs in Abu Dhabi",
                "Cybersecurity & InfoSec Jobs in Abu Dhabi",
                "Find cybersecurity, SOC, GRC, and security engineering jobs in Abu Dhabi, UAE.",
                "Active cybersecurity and risk engineering openings in Abu Dhabi.",
                "abu_dhabi", "security", false,
                List.of("abu-dhabi", "security", "devops-abu-dhabi", "security-dubai")
        ));
    }

    private static void register(Hub hub) {
        HUBS.put(hub.slug(), hub);
    }

    public static Optional<Hub> find(String slug) {
        if (slug == null) return Optional.empty();
        return Optional.ofNullable(HUBS.get(slug.trim().toLowerCase(java.util.Locale.ROOT)));
    }

    public static List<Hub> all() {
        return List.copyOf(HUBS.values());
    }

    /** Maps an internal job emirate key (e.g. "abu_dhabi") to its canonical SEO hub slug. */
    public static Optional<Hub> forEmirate(String emirate) {
        if (emirate == null || emirate.isBlank()) return Optional.empty();
        String norm = emirate.trim().toLowerCase(java.util.Locale.ROOT);
        return HUBS.values().stream()
                .filter(h -> norm.equals(h.emirate()) && h.category() == null && !h.remoteOnly())
                .findFirst();
    }

    /** Maps an internal job_category key (e.g. "data_ml") to its canonical SEO hub slug. */
    public static Optional<Hub> forCategory(String category) {
        if (category == null || category.isBlank()) return Optional.empty();
        String norm = category.trim().toLowerCase(java.util.Locale.ROOT);
        return HUBS.values().stream()
                .filter(h -> norm.equals(h.category()) && h.emirate() == null && !h.remoteOnly())
                .findFirst();
    }
}
