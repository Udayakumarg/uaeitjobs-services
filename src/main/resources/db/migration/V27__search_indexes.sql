-- Weighted full-text + trigram search indexes for fast synonym, prefix, and typo-tolerant job search.

CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE INDEX IF NOT EXISTS idx_jobs_title_trgm
    ON jobs USING gin (lower(title) gin_trgm_ops)
    WHERE is_active = true;

CREATE INDEX IF NOT EXISTS idx_jobs_company_trgm
    ON jobs USING gin (lower(company_name) gin_trgm_ops)
    WHERE is_active = true;

CREATE INDEX IF NOT EXISTS idx_jobs_search_weighted
    ON jobs USING gin ((
        setweight(to_tsvector('english', coalesce(title, '')), 'A') ||
        setweight(to_tsvector('english', coalesce(company_name, '') || ' ' || coalesce(technologies::text, '')), 'B') ||
        setweight(to_tsvector('english', coalesce(description, '') || ' ' || coalesce(requirements, '')), 'C')
    ))
    WHERE is_active = true;
