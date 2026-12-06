package com.uaeitjobs.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SearchQueryExpanderTest {

    @Test
    void expandsCommonTechSynonymsWhilePreservingQuotesAndExclusions() {
        assertThat(SearchQueryExpander.expandForWebsearch("k8s")).isEqualTo("(k8s OR kubernetes)");
        assertThat(SearchQueryExpander.expandForWebsearch("\"react native\" -intern"))
                .isEqualTo("\"react native\" -intern");
        assertThat(SearchQueryExpander.expandForWebsearch("java OR kotlin")).isEqualTo("java OR kotlin");
        assertThat(SearchQueryExpander.expandForWebsearch("senior qa")).isEqualTo("senior (qa OR \"quality assurance\" OR sdet)");
    }

    @Test
    void buildsSafePrefixTsQueryForPartialWordsOnly() {
        assertThat(SearchQueryExpander.buildPrefixTsQuery("kuber")).isEqualTo("kuber:*");
        assertThat(SearchQueryExpander.buildPrefixTsQuery("react dev")).isEqualTo("react:* & dev:*");
        assertThat(SearchQueryExpander.buildPrefixTsQuery("java; DROP TABLE jobs;--")).isEqualTo("java:* & drop:* & table:* & jobs:*");
        assertThat(SearchQueryExpander.buildPrefixTsQuery("\"react native\"")).isEmpty();
        assertThat(SearchQueryExpander.buildPrefixTsQuery("devops -intern")).isEmpty();
    }
}
