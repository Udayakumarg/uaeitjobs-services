package com.uaeitjobs.service.ingest.pipeline;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Two-stage filter:
 *   Stage A (hardReject)  — fast lookup, returns true/false
 *   Stage B (score)       — returns a 0-100 integer plus an audit trail
 *
 * Persist only when hardReject == false AND score >= 70.
 */
@Component
public class RelevanceScorer {

    /**
     * Minimum score to persist a job. Set to 40 so that any job whose title
     * matches a recognised IT-domain keyword is accepted regardless of
     * description length. JSearch v2 returns truncated descriptions (~300 chars)
     * which cannot consistently provide the extra points needed to reach 70.
     */
    public static final int MIN_SCORE = 40;

    private static final Pattern TECH_DOMAIN = Pattern.compile(
            "(?i)\\b((?-i:IT)|ict|information\\s+technology|qa|automation|sdet|tester|software|backend|frontend|full[-\\s]?stack|" +
                    "devops|devsecops|sre|platform|cloud|data|machine learning|mlops|llm|gen\\s*ai|(?-i:ML)|(?-i:AI)|security|cyber|infosec|soc|iam|grc|" +
                    "sap|erp|salesforce|servicenow|scrum|agile|sysadmin|dba|database|network|kubernetes|terraform|snowflake|databricks|power\\s*bi|flutter|react\\s*native|ux|ui|" +
                    // "mobile" alone also matched "Mobile Crane Operator" (40 points = the minimum score),
                    // so only count it when it is clearly about apps.
                    "mobile\\s+(?:app|apps|application|applications|developer|engineer|development)|" +
                    "ios|android|architect|engineer|developer|programmer)\\b"
    );

    // Narrowed to patterns that are UNAMBIGUOUSLY non-IT.
    // Removed: delivery (→ "Delivery Manager" is a common UAE IT PM role),
    //          driver (→ "driver" appears in many tech contexts),
    //          sales executive/manager/associate (→ pre-sales, solution sales are IT roles),
    //          account executive (→ technical account managers are IT),
    //          accountant (→ FinTech / ERP roles),
    //          insurance/underwriter/claims (→ InsurTech / FinTech roles),
    //          warehouse (→ "Warehouse Management System" roles exist).
    private static final Pattern STRONG_NEGATIVE = Pattern.compile(
            "(?i)\\b(cashier|receptionist|bank teller|nurse|pharmacist|" +
                    "real estate agent|recruiter|talent acquisition|" +
                    "civil engineer|mechanical engineer|electrical engineer|" +
                    "structural engineer|structural steelworks|structural design|coastal engineer|" +
                    "procurement engineer|commercial engineer|commissioning engineer|hook up engineer|" +
                    "site engineer|site supervision|quantity surveyor|mep engineer|" +
                    "geotechnical|hsew|substation|bms estimation|resident engineer|" +
                    "utility engineer|planning engineer|supplier quality|system assurance rail|" +
                    "aerospace|composites|industrial sales|renewable energy|stakeholder engineer|" +
                    "qa[-/]qc|qa / qc|ports & marine|reclamation project|bridges & tunnels|" +
                    "waste water|sewer infrastructure|hydraulic|mechatronics|" +
                    "truck driver|delivery driver|delivery boy|food delivery|" +
                    "chef|cook|waiter|barista|housekeep|" +
                    "lawyer|paralegal|teacher|tutor|" +
                    // Aviation maintenance, physical/facility security, & data-center civil fit-out
                    "aircraft\\s+engineer|b[12]\\s+aircraft|fleet\\s+engineer|line\\s+maintenance|base\\s+maintenance|" +
                    "corporate\\s+security\\s+officer|visitor,?\\s*parking|physical\\s+security|security\\s+guard|" +
                    "commercial\\s+steel|test\\s+fit|design\\s+data\\s+center|" +
                    // Non-English job titles (Portuguese, German, Spanish, French)
                    "desenvolvedor|arquiteto|engenheiro|remoto|sênior|estágio|comunidade|" +
                    "desarrollador|arquitecto|entwickler|ingenieur|werkstudent|" +
                    "développeur|ingénieur|" +
                    // Explicit non-UAE remote gigs & AI data-training annotation farms
                    "us adult|health insurance.*freelance|ai\\s+(?:data\\s+)?training|ai\\s+training\\s*&\\s*evaluation|" +
                    "expert\\s+talent\\s+network|data\\s+contributor|annotation\\s+contributor|ubuntu/linux\\s+user\\s+for\\s+ai)\\b" +
                    "|\\((?:m/w/d|w/m/d|f/m/d|h/f)\\)|\\|\\s*india\\b"
    );

    // Trades and non-IT corporate/banking/aviation roles that slip in from multi-department ATS boards.
    // Kept separate from STRONG_NEGATIVE because a clear IT word overrides it:
    // "Application Engineer - Autodesk Construction Cloud" or "Manager - Data Science" stay accepted.
    private static final Pattern TRADE_NEGATIVE = Pattern.compile(
            "(?i)\\b(crane|forklift|mechanics?|mechanical|electrician|plumber|carpenter|welder|welding|mason|" +
                    "scaffold(?:er|ing)?|construction|quantity surveyor|hvac|piping|civil|structural|marine|" +
                    "tunnel|aluminium|facade|precast|offshore|generator|fasteners|interiors|landscaping|" +
                    "project engineer|substation|geotechnical|tooling|aerospace|composites|" +
                    "bim architect|landscape architect|interior architect|architect \\(site\\)|" +
                    "cabin crew|flight attendant|first officer|branch manager|relationship manager|" +
                    "personal banking|wealth management|tell(?:er|ers)|call center|contact centre|customer service|" +
                    "external audit|internal audit|housekeeping|concierge)\\b"
    );

    private static final Pattern NON_IT_ARCHITECT = Pattern.compile(
            "(?i)\\barchitect\\b"
    );

    private static final Pattern TRADE_IT_OVERRIDE = Pattern.compile(
            "(?i)\\b(software|cloud|developer|devops|data|cyber|security|qa|automation|sdet|erp|sap|platform|" +
                    "application|app|digital|ai|ml|it|ict|solutions?|enterprise|systems?|network|infrastructure|integration|salesforce)\\b"
    );

    private static final Pattern UAE_LOCATION = Pattern.compile(
            "(?i)united arab emirates|\\buae\\b|dubai|abu\\s*dhabi|sharjah|ajman|" +
                    "ras\\s*al\\s*khaimah|fujairah|umm\\s*al\\s*quwain"
    );

    /**
     * Explicit non-UAE countries in the location field → hard reject.
     * JSearch sets country="AE" for every result (it's the search param,
     * not the job's real country), so we must check the location string
     * for countries that are clearly not UAE.
     */
    private static final Pattern NON_UAE_COUNTRY = Pattern.compile(
            "(?i)\\b(indonesia|india|pakistan|philippines|nigeria|kenya|egypt|" +
                    "bangladesh|sri lanka|nepal|vietnam|thailand|malaysia|singapore|" +
                    "saudi arabia|qatar|bahrain|oman|kuwait|jordan|lebanon|iraq|" +
                    "germany|france|uk|united kingdom|canada|australia|" +
                    "united states|\\busa\\b|china|japan|south korea|brazil|mexico|" +
                    "south africa|turkey|russia|poland|ukraine|romania)\\b"
    );

    /**
     * Generic "Remote" location label used by global remote job boards
     * (RemoteOK, Himalayas) that have since been disabled. If a job somehow
     * re-enters the pipeline with this label AND the description also signals
     * a non-UAE employer, hard-reject it.
     */
    private static final String GENERIC_REMOTE_LABEL = "remote (uae-friendly)";

    /**
     * Signals that a remote job's scope is explicitly EU/EMEA/non-UAE.
     * JSearch occasionally surfaces global remote roles (salary in euros,
     * EU work-authorisation required) that were tagged with a UAE city
     * purely because the search query included "UAE".
     */
    private static final Pattern EU_REMOTE_SIGNAL = Pattern.compile(
            "(?i)(?:" +
                // Salary denominated in non-AED currencies
                "(?:€|£|eur\\b|gbp\\b|\\b\\d+[,.]?\\d*k?\\s*/\\s*(?:year|yr|annum|month)\\s*(?:eur|gbp|€|£))" +
                // Explicit EU/EMEA work-authorisation requirement
                "|(?:authorized?\\s+to\\s+work\\s+in\\s+(?:the\\s+)?(?:eu|europe|uk|united\\s+kingdom|emea))" +
                // Geo scope explicitly EU/EMEA without UAE
                "|(?:\\blocation\\s*:\\s*(?:emea|europe|eu\\b|remote\\s+emea|remote\\s+europe))" +
                ")"
    );

    public boolean hardReject(String title, String location, String country, String description) {
        if (title == null || title.isBlank()) return true;
        if (STRONG_NEGATIVE.matcher(title).find()) return true;
        if (TRADE_NEGATIVE.matcher(title).find() && !TRADE_IT_OVERRIDE.matcher(title).find()) return true;
        if (NON_IT_ARCHITECT.matcher(title).find() && !TRADE_IT_OVERRIDE.matcher(title).find()) return true;

        // If location explicitly names a non-UAE country, reject immediately.
        // This catches JSearch jobs where country="AE" (search param) but the
        // actual job is in Indonesia, India, etc.
        String loc = safe(location).toLowerCase(Locale.ROOT);
        if (!loc.isBlank() && NON_UAE_COUNTRY.matcher(loc).find() && !UAE_LOCATION.matcher(loc).find()) {
            return true;
        }

        // Global remote job boards (RemoteOK, Himalayas) label every job
        // "Remote (UAE-friendly)" regardless of where the employer is based.
        // If the description also mentions a non-UAE country without any UAE
        // reference, the job is not UAE-relevant — reject it.
        if (GENERIC_REMOTE_LABEL.equals(loc)) {
            String desc = safe(description).toLowerCase(Locale.ROOT);
            if (NON_UAE_COUNTRY.matcher(desc).find() && !UAE_LOCATION.matcher(desc).find()) {
                return true;
            }
        }

        // JSearch sometimes surfaces EU/EMEA remote roles that were matched
        // against UAE keywords but are clearly scoped to Europe (salary in
        // euros, EU work-authorisation required, etc.) without any UAE mention.
        String desc = safe(description);
        if (EU_REMOTE_SIGNAL.matcher(desc).find() && !UAE_LOCATION.matcher(desc).find()) {
            return true;
        }

        // Must be UAE-located in some field
        String haystack = (safe(location) + " " + safe(country) + " " + safe(description)).toLowerCase(Locale.ROOT);
        return !UAE_LOCATION.matcher(haystack).find() && !"AE".equalsIgnoreCase(safe(country));
    }

    /** Score 0-100. Audit reasons accumulated into the supplied list. */
    public int score(String title, String description, int techCount, List<Reason> reasons) {
        int total = 0;
        // Tech-domain match in title — 40 pts
        if (title != null && TECH_DOMAIN.matcher(title).find()) {
            total += 40;
            reasons.add(new Reason("tech_domain_title", 40));
        }
        // Tech footprint — up to 25 pts (3+ techs = full)
        int techPts = Math.min(25, techCount * 8);
        if (techPts > 0) {
            total += techPts;
            reasons.add(new Reason("tech_footprint_" + techCount, techPts));
        }
        // Tech-domain density in description — up to 20 pts
        if (description != null && !description.isBlank()) {
            int hits = 0;
            var matcher = TECH_DOMAIN.matcher(description);
            while (matcher.find() && hits < 20) hits++;
            int descPts = Math.min(20, hits);
            if (descPts > 0) {
                total += descPts;
                reasons.add(new Reason("tech_domain_desc_x" + hits, descPts));
            }
        }
        // Seniority signal — 10 pts
        if (title != null && title.toLowerCase().matches(".*\\b(senior|lead|principal|junior|staff|intern)\\b.*")) {
            total += 10;
            reasons.add(new Reason("seniority_signal", 10));
        }
        // Strong negative — should already have been hard-rejected, but belt-and-braces
        if (title != null && STRONG_NEGATIVE.matcher(title).find()) {
            total -= 25;
            reasons.add(new Reason("strong_negative_title", -25));
        }
        return Math.max(0, Math.min(100, total));
    }

    public record Reason(String rule, int delta) {}

    private static String safe(String s) {
        return s == null ? "" : s;
    }
}
