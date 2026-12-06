package com.uaeitjobs.service.ingest.pipeline;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class IngestMergePolicyTest {

    @Test
    void urlPriorityRanksDirectCompanyAndAtsAboveBoardsAndAggregators() {
        assertThat(IngestMergePolicy.urlPriority("https://boards.greenhouse.io/careem/jobs/123")).isEqualTo(3);
        assertThat(IngestMergePolicy.urlPriority("https://jobs.lever.co/aldar/abc")).isEqualTo(3);
        assertThat(IngestMergePolicy.urlPriority("https://ehjd.fa.em2.oraclecloud.com/hcmUI/CandidateExperience/en/sites/fabCareers/job/609")).isEqualTo(3);
        assertThat(IngestMergePolicy.urlPriority("https://careers.careem.com/jobs/123")).isEqualTo(3);
        assertThat(IngestMergePolicy.urlPriority("https://www.linkedin.com/jobs/view/4490898021")).isEqualTo(2);
        assertThat(IngestMergePolicy.urlPriority("https://www.naukrigulf.com/software-engineer-jid-123")).isEqualTo(2);
        assertThat(IngestMergePolicy.urlPriority("https://himalayas.app/jobs/foo")).isEqualTo(1);
    }

    @Test
    void directCompanyUrlIsNeverOverwrittenByJobBoard() {
        String greenhouse = "https://boards.greenhouse.io/careem/jobs/123";
        String linkedin = "https://www.linkedin.com/jobs/view/4490898021";

        assertThat(IngestMergePolicy.shouldUpgradeApplyUrl(linkedin, greenhouse, "linkedin", "ats")).isTrue();
        assertThat(IngestMergePolicy.shouldUpgradeApplyUrl(greenhouse, linkedin, "ats", "linkedin")).isFalse();
        assertThat(IngestMergePolicy.shouldUpgradeApplyUrl(linkedin, "https://www.linkedin.com/jobs/view/4490898021", "linkedin", "linkedin")).isTrue();
    }

    @Test
    void descriptionUpgradesWhenExistingIsStubOrMuchShorter() {
        String stub = "Senior Software Engineer at Careem — Dubai, AE";
        String rich = "Role overview\n\n" + "Build reliable distributed backend systems in Java and Go across UAE fintech payments. ".repeat(6);

        assertThat(IngestMergePolicy.shouldUpgradeDescription(stub, rich)).isTrue();
        assertThat(IngestMergePolicy.shouldUpgradeDescription(rich, stub)).isFalse();
        assertThat(IngestMergePolicy.shouldUpgradeDescription(rich, rich + " extra")).isFalse();
    }
}
