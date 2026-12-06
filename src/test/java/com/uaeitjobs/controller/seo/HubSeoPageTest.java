package com.uaeitjobs.controller.seo;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class HubSeoPageTest {

    @Test
    void jobsHubIncludesCanonicalBreadcrumbsItemListAndInternalLinks() {
        SeoHubCatalog.Hub dubai = SeoHubCatalog.find("dubai").orElseThrow();
        String html = HubSeoPage.jobsHubHtml(
                "https://www.uaeitjobs.com",
                dubai,
                42L,
                List.of(new HubSeoPage.JobItem(101L, "Senior DevOps Engineer", "Careem", "Dubai, AE", "2026-12-01", false))
        );

        assertThat(html).contains("<link rel=\"canonical\" href=\"https://www.uaeitjobs.com/jobs/dubai\"/>");
        assertThat(html).contains("<h1>IT &amp; Software Engineering Jobs in Dubai</h1>");
        assertThat(html).contains("\"@type\":\"BreadcrumbList\"");
        assertThat(html).contains("\"@type\":\"CollectionPage\"");
        assertThat(html).contains("\"@type\":\"ItemList\"");
        assertThat(html).contains("https://www.uaeitjobs.com/jobs/101");
        assertThat(html).contains("https://www.uaeitjobs.com/jobs/devops-dubai");
    }

    @Test
    void homeAndCompanyPagesCarryStructuredDataAndCanonicalUrls() {
        String home = HubSeoPage.homeHtml(
                "https://www.uaeitjobs.com",
                500L,
                80L,
                List.of(new HubSeoPage.JobItem(7L, "Java Developer", "Talabat", "Dubai", "2026-12-05", false))
        );
        assertThat(home).contains("\"@type\":\"WebSite\"").contains("\"@type\":\"Organization\"");
        assertThat(home).contains("https://www.uaeitjobs.com/jobs/dubai");

        String company = HubSeoPage.companyDetailHtml(
                "https://www.uaeitjobs.com",
                new HubSeoPage.CompanyItem("careem", "Careem", "Dubai", "Ride-hailing & Super App",
                        "Tech platform in MENAP.", "https://www.careem.com", "https://www.careem.com/careers", "Go, Java, Kubernetes")
        );
        assertThat(company).contains("<link rel=\"canonical\" href=\"https://www.uaeitjobs.com/companies/careem\"/>");
        assertThat(company).contains("\"@type\":\"Organization\"");
        assertThat(company).contains("https://www.careem.com");
    }
}
