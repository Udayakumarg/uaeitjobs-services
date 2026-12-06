-- Precompute weighted tsvector in a stored column + trigger so full-text,
-- prefix, and ranked search never recompute to_tsvector() across thousands of rows.

ALTER TABLE jobs ADD COLUMN IF NOT EXISTS search_vector tsvector;

UPDATE jobs SET search_vector =
    setweight(to_tsvector('english', coalesce(title, '')), 'A') ||
    setweight(to_tsvector('english', coalesce(company_name, '') || ' ' || coalesce(technologies::text, '')), 'B') ||
    setweight(to_tsvector('english', coalesce(description, '') || ' ' || coalesce(requirements, '')), 'C');

CREATE OR REPLACE FUNCTION jobs_search_vector_update() RETURNS trigger AS $$
BEGIN
    NEW.search_vector :=
        setweight(to_tsvector('english', coalesce(NEW.title, '')), 'A') ||
        setweight(to_tsvector('english', coalesce(NEW.company_name, '') || ' ' || coalesce(NEW.technologies::text, '')), 'B') ||
        setweight(to_tsvector('english', coalesce(NEW.description, '') || ' ' || coalesce(NEW.requirements, '')), 'C');
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_jobs_search_vector ON jobs;
CREATE TRIGGER trg_jobs_search_vector
    BEFORE INSERT OR UPDATE OF title, company_name, technologies, description, requirements
    ON jobs
    FOR EACH ROW
    EXECUTE FUNCTION jobs_search_vector_update();

CREATE INDEX IF NOT EXISTS idx_jobs_search_vector_gin
    ON jobs USING gin (search_vector)
    WHERE is_active = true;
