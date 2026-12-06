package com.uaeitjobs.service.ingest.pipeline;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;

class RelevanceScorerTest {

    private final RelevanceScorer scorer = new RelevanceScorer();

    private boolean rejected(String title) {
        return scorer.hardReject(title, "Dubai - United Arab Emirates (UAE)", "AE", "Great team in the UAE.");
    }

    private int score(String title) {
        return scorer.score(title, "Great team in the UAE.", 0, new ArrayList<>());
    }

    @Test
    void tradesThatOnlyMatchedOnGenericWordsAreRejected() {
        assertThat(rejected("Mobile Crane Operator")).isTrue();
        assertThat(rejected("Auto Electrician Car Android screens")).isTrue();
        assertThat(rejected("PEB Warehouse Construction Engineer")).isTrue();
        assertThat(rejected("LS Supervisor - Crane Mechanics (Parts Coordinator)")).isTrue();
        assertThat(rejected("Forklift Operator")).isTrue();
    }

    @Test
    void legitimateItRolesAreStillAccepted() {
        assertThat(rejected("Mobile Developer")).isFalse();
        assertThat(rejected("Senior iOS Engineer")).isFalse();
        assertThat(rejected("Data Warehouse BI Tester")).isFalse();
        assertThat(rejected("Team Leader - ERP & Data Warehouse testing")).isFalse();
        assertThat(rejected("Sports Management IT System Operator")).isFalse();
        assertThat(rejected("Software Engineer")).isFalse();
    }

    @Test
    void aClearItWordOverridesTheTradeFilter() {
        assertThat(rejected("Application Engineer - Autodesk Construction Cloud (ACC)")).isFalse();
        assertThat(rejected("ERP Consultant - Construction Industry")).isFalse();
        assertThat(rejected("Engineer, Construction (Telecom)")).isTrue();
        assertThat(rejected("HVAC Engineer")).isTrue();
    }

    @Test
    void theWordMobileAloneNoLongerEarnsTheMinimumScore() {
        assertThat(score("Mobile Crane Operator")).isLessThan(RelevanceScorer.MIN_SCORE);
        assertThat(score("Mobile App Developer")).isGreaterThanOrEqualTo(RelevanceScorer.MIN_SCORE);
        assertThat(score("Mobile Applications Engineer")).isGreaterThanOrEqualTo(RelevanceScorer.MIN_SCORE);
        assertThat(score("Android Developer")).isGreaterThanOrEqualTo(RelevanceScorer.MIN_SCORE);
    }

    @Test
    void constructionNonItAndNonEnglishNoiseAreRejected() {
        assertThat(rejected("QA/QC Engineer")).isTrue();
        assertThat(rejected("QA-QC Engineer / Inspector ( Static / Rotating - Abu Dhabi )")).isTrue();
        assertThat(rejected("QA/QC Inspector Civil")).isTrue();
        assertThat(rejected("Geotechnical Engineer")).isTrue();
        assertThat(rejected("Bms estimation engineer")).isTrue();
        assertThat(rejected("HSEW Engineer - Substation projects")).isTrue();
        assertThat(rejected("Project Engineer")).isTrue();
        assertThat(rejected("Structural Steelworks Engineer")).isTrue();
        assertThat(rejected("Assistant Engineer - Mechanical")).isTrue();
        assertThat(rejected("Architect (Site Supervision)")).isTrue();
        assertThat(rejected("BIM Architect – Structural Coordination")).isTrue();
        assertThat(rejected("Desenvolvedor Fullstack | .Net + React | Sênior (Remoto)")).isTrue();
        assertThat(rejected("Technical Delivery Manager (m/w/d)")).isTrue();
        assertThat(rejected("US Adult with Health Insurance - Freelance AI Data Contributor")).isTrue();
        assertThat(rejected("Ubuntu/Linux User for AI Data Training")).isTrue();
        assertThat(rejected("Join the Rise Data Labs Expert Talent Network")).isTrue();
        assertThat(rejected("Finance Expert - AI Training & Evaluation | Global")).isTrue();
        assertThat(rejected("Cabin Crew - UAE Nationals")).isTrue();
        assertThat(rejected("External Audit Manager")).isTrue();
        assertThat(rejected("B2 Aircraft Engineer - Line Maintenance")).isTrue();
        assertThat(rejected("Airbus Fleet Engineer - Structures")).isTrue();
        assertThat(rejected("Corporate Security Officer - Visitor, Parking & Incident Management")).isTrue();
        assertThat(rejected("Manager Commercial Steel-Procurement-Data Center")).isTrue();
        assertThat(rejected("Architect Test Fit-Data Center")).isTrue();
    }

    @Test
    void realTechArchitectsAndCloudRolesRemainAccepted() {
        assertThat(rejected("Solutions Architect")).isFalse();
        assertThat(rejected("Cloud Architect")).isFalse();
        assertThat(rejected("Enterprise Data Architect")).isFalse();
        assertThat(rejected("ERP Solutions Architect")).isFalse();
        assertThat(rejected("Manager – Data Science & Customer Value")).isFalse();
        assertThat(rejected("Assistant Director-AI Enablement")).isFalse();
        assertThat(score("Make It Happen Coordinator")).isLessThan(RelevanceScorer.MIN_SCORE);
        assertThat(score("IT Service Delivery Manager")).isGreaterThanOrEqualTo(RelevanceScorer.MIN_SCORE);
    }
}
