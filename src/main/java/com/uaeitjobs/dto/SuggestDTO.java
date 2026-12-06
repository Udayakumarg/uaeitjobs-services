package com.uaeitjobs.dto;

import java.util.List;

/**
 * Autocomplete and zero-result recovery suggestions for {@code GET /api/v1/jobs/suggest}.
 */
public record SuggestDTO(
        List<SuggestionItem> roles,
        List<SuggestionItem> companies,
        List<String> skills
) {
    public record SuggestionItem(String value, long count) {}
}
