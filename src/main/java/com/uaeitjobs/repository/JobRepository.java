package com.uaeitjobs.repository;

import com.uaeitjobs.entity.Job;
import com.uaeitjobs.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface JobRepository extends JpaRepository<Job, Long> {
    Page<Job> findByActiveTrue(Pageable pageable);
    Page<Job> findByActive(boolean active, Pageable pageable);

    @Query(value = "SELECT * FROM jobs WHERE is_active = true "
                 + "ORDER BY (CASE WHEN emirate IS NOT NULL AND length(coalesce(description, '')) >= 300 THEN 0 "
                 + "               WHEN emirate IS NOT NULL THEN 1 ELSE 2 END) ASC, created_at DESC",
           countQuery = "SELECT count(*) FROM jobs WHERE is_active = true",
           nativeQuery = true)
    Page<Job> findActiveUaeFirst(Pageable pageable);

    // ORDER BY is explicit here and the callers pass an unsorted Pageable —
    // Spring Data appends a Pageable's Sort to a native query as literal SQL
    // text rather than translating the Java property name to its column, so
    // the default Sort.by("createdAt") from PageUtil became a literal
    // "ORDER BY createdAt", which Postgres case-folds to the unquoted
    // identifier createdat and rejects (only created_at exists). Same bug
    // class already fixed once for the directory's native publicSearch query.
    @Query(value = "SELECT * FROM jobs WHERE is_active = :active AND (title ILIKE '%' || :q || '%' OR company_name ILIKE '%' || :q || '%') ORDER BY created_at DESC",
           countQuery = "SELECT count(*) FROM jobs WHERE is_active = :active AND (title ILIKE '%' || :q || '%' OR company_name ILIKE '%' || :q || '%')",
           nativeQuery = true)
    Page<Job> adminSearch(@Param("q") String q, @Param("active") boolean active, Pageable pageable);

    @Query(value = "SELECT * FROM jobs WHERE title ILIKE '%' || :q || '%' OR company_name ILIKE '%' || :q || '%' ORDER BY created_at DESC",
           countQuery = "SELECT count(*) FROM jobs WHERE title ILIKE '%' || :q || '%' OR company_name ILIKE '%' || :q || '%'",
           nativeQuery = true)
    Page<Job> adminSearchAll(@Param("q") String q, Pageable pageable);

    Page<Job> findByPostedBy(User user, Pageable pageable);
    Page<Job> findByPostedByAndActiveTrue(User user, Pageable pageable);
    Optional<Job> findByIdAndActiveTrue(Long id);
    boolean existsBySlug(String slug);
    boolean existsByApplyUrl(String applyUrl);

    /**
     * Duplicate-detection helper for LinkedIn imports.
     * Matches any <em>active</em> row whose linkedin_url contains the supplied
     * URL fragment (e.g. {@code "/jobs/view/4401461297"}) so trailing tracking
     * params on the input URL don't let the same job be re-imported. Excludes
     * soft-deleted rows so HR can re-import a previously deleted job.
     */
    @Query("SELECT COUNT(j) > 0 FROM Job j WHERE j.active = true AND j.linkedinUrl LIKE CONCAT('%', :fragment, '%')")
    boolean existsByLinkedinUrlContaining(@Param("fragment") String fragment);

    Optional<Job> findByExternalSourceAndExternalJobId(String externalSource, String externalJobId);
    Optional<Job> findFirstByDedupHash(String dedupHash);

    /**
     * L3 fuzzy dedup using pg_trgm. Same company + same city + title
     * similarity >= 0.85. Returns the first hit only.
     */
    @Query(value = """
        select * from jobs j
        where j.is_active = true
          and lower(coalesce(j.normalized_company_name,'')) = lower(coalesce(:company,''))
          and lower(coalesce(j.city,''))                     = lower(coalesce(:city,''))
          and similarity(lower(coalesce(j.normalized_title,'')),
                         lower(coalesce(:title,''))) >= 0.85
        limit 1
        """, nativeQuery = true)
    Optional<Job> findFuzzyMatch(@Param("title") String title,
                                 @Param("company") String company,
                                 @Param("city") String city);

    @Modifying
    @Query("update Job j set j.viewCount = j.viewCount + 1 where j.id = :id")
    void incrementViewCount(@Param("id") Long id);

    @Query(value = """
        select * from jobs j
        where j.is_active = true
          and (cast(:type as varchar) is null or j.job_type = :type)
          and (cast(:level as varchar) is null or j.experience_level = :level)
          and (cast(:location as varchar) is null or lower(j.location_uae) like lower(concat('%', :location, '%')))
          and (cast(:skill as varchar) is null or j.skills @> jsonb_build_array(cast(:skill as varchar)))
          and (cast(:visaType as varchar) is null or j.visa_type = :visaType)
          and (cast(:emirate as varchar) is null or j.emirate = :emirate)
          and (cast(:immediateJoiner as boolean) is null or j.immediate_joiner = :immediateJoiner)
          and (cast(:remoteUae as boolean) is null or j.remote_uae = :remoteUae)
          and (cast(:category as varchar) is null or j.job_category = :category)
        order by j.created_at desc
        """,
        countQuery = """
        select count(*) from jobs j
        where j.is_active = true
          and (cast(:type as varchar) is null or j.job_type = :type)
          and (cast(:level as varchar) is null or j.experience_level = :level)
          and (cast(:location as varchar) is null or lower(j.location_uae) like lower(concat('%', :location, '%')))
          and (cast(:skill as varchar) is null or j.skills @> jsonb_build_array(cast(:skill as varchar)))
          and (cast(:visaType as varchar) is null or j.visa_type = :visaType)
          and (cast(:emirate as varchar) is null or j.emirate = :emirate)
          and (cast(:immediateJoiner as boolean) is null or j.immediate_joiner = :immediateJoiner)
          and (cast(:remoteUae as boolean) is null or j.remote_uae = :remoteUae)
          and (cast(:category as varchar) is null or j.job_category = :category)
        """,
        nativeQuery = true)
    Page<Job> filter(@Param("type") String type,
                     @Param("level") String level,
                     @Param("location") String location,
                     @Param("skill") String skill,
                     @Param("visaType") String visaType,
                     @Param("emirate") String emirate,
                     @Param("immediateJoiner") Boolean immediateJoiner,
                     @Param("remoteUae") Boolean remoteUae,
                     @Param("category") String category,
                     Pageable pageable);

    @Query(value = """
        select * from jobs j
        where j.is_active = true
          and to_tsvector('english', coalesce(j.title, '') || ' ' || coalesce(j.description, '') || ' ' || coalesce(j.requirements, ''))
              @@ plainto_tsquery('english', :query)
        order by ts_rank(to_tsvector('english', coalesce(j.title, '') || ' ' || coalesce(j.description, '') || ' ' || coalesce(j.requirements, '')), plainto_tsquery('english', :query)) desc
        """, nativeQuery = true)
    Page<Job> search(@Param("query") String query, Pageable pageable);

    @Query(value = """
        select distinct jsonb_array_elements_text(skills) as skill
        from jobs
        where skills::text ilike concat('%', :query, '%')
        order by skill
        limit 10
        """, nativeQuery = true)
    List<String> findSkills(@Param("query") String query);

    long countByActiveTrue();
    @Query("select count(distinct j.companyName) from Job j where j.active = true")
    long countActiveCompanies();

    /**
     * Projection result for {@link #findActivePublishers}.
     * Column aliases in the native SQL must match these getter names exactly.
     */
    interface PublisherCount {
        String getKey();
        String getLabel();
        long getCnt();
    }

    /**
     * Returns distinct, normalised publisher names whose active job count exceeds
     * {@code minCount}, ordered by count descending.
     *
     * <p>Two sources are unioned before grouping:
     * <ol>
     *   <li>Jobs with a non-blank {@code publisher} column (JSearch aggregates
     *       carry this: "Indeed", "Bayt", "BeBee", etc.).  RemoteOK is excluded
     *       here — it is an aggregator, not a job board users recognise.
     *   <li>Jobs that arrived via a {@code linkedin_url} but have no
     *       {@code publisher} value (LinkedIn import, LinkedIn scraper).  These
     *       are counted separately so LinkedIn always appears in the list even
     *       when JSearch does not tag the publisher field explicitly.
     * </ol>
     *
     * <p>Raw strings are normalised via CASE … LIKE so all variants collapse into
     * one canonical {@code (key, label)} pair.  The {@code key} is what the
     * frontend sends as the {@code publisher} query param; the existing
     * {@code filterMulti} ILIKE matching handles it automatically.
     */
    @Query(value = """
        SELECT key, label, count(*) AS cnt
        FROM (
          -- Branch 1: jobs with an explicit publisher value (RemoteOK excluded)
          SELECT
            CASE
              WHEN lower(j.publisher) LIKE '%linkedin%'     THEN 'linkedin'
              WHEN lower(j.publisher) LIKE '%indeed%'       THEN 'indeed'
              WHEN lower(j.publisher) LIKE '%bayt%'         THEN 'bayt'
              WHEN lower(j.publisher) LIKE '%gulftalent%'   THEN 'gulftalent'
              WHEN lower(j.publisher) LIKE '%naukrigulf%'   THEN 'naukrigulf'
              WHEN lower(j.publisher) LIKE '%glassdoor%'    THEN 'glassdoor'
              WHEN lower(j.publisher) LIKE '%ziprecruiter%' THEN 'ziprecruiter'
              WHEN lower(j.publisher) LIKE '%monster%'      THEN 'monster'
              WHEN lower(j.publisher) LIKE '%bebee%'        THEN 'bebee'
              ELSE lower(trim(j.publisher))
            END AS key,
            CASE
              WHEN lower(j.publisher) LIKE '%linkedin%'     THEN 'LinkedIn'
              WHEN lower(j.publisher) LIKE '%indeed%'       THEN 'Indeed'
              WHEN lower(j.publisher) LIKE '%bayt%'         THEN 'Bayt'
              WHEN lower(j.publisher) LIKE '%gulftalent%'   THEN 'GulfTalent'
              WHEN lower(j.publisher) LIKE '%naukrigulf%'   THEN 'Naukrigulf'
              WHEN lower(j.publisher) LIKE '%glassdoor%'    THEN 'Glassdoor'
              WHEN lower(j.publisher) LIKE '%ziprecruiter%' THEN 'ZipRecruiter'
              WHEN lower(j.publisher) LIKE '%monster%'      THEN 'Monster'
              WHEN lower(j.publisher) LIKE '%bebee%'        THEN 'BeBee'
              ELSE trim(j.publisher)
            END AS label
          FROM jobs j
          WHERE j.is_active = true
            AND j.publisher IS NOT NULL AND j.publisher <> ''
            AND lower(j.publisher) NOT LIKE '%remoteok%'

          UNION ALL

          -- Branch 2: LinkedIn jobs that arrived via linkedin_url without a publisher tag
          SELECT 'linkedin' AS key, 'LinkedIn' AS label
          FROM jobs j
          WHERE j.is_active = true
            AND j.linkedin_url IS NOT NULL
            AND (j.publisher IS NULL OR j.publisher = ''
                 OR lower(j.publisher) NOT LIKE '%linkedin%')
        ) sub
        GROUP BY key, label
        HAVING count(*) > :minCount
        ORDER BY cnt DESC
        """, nativeQuery = true)
    java.util.List<PublisherCount> findActivePublishers(@Param("minCount") int minCount);

    /**
     * Full multi-select filter query. Accepts comma-joined strings for each
     * multi-select dimension (empty string = no filter). Supports postedAfter
     * (ISO-8601 timestamp or empty string), salary range, and sort direction.
     *
     * Uses {@code = any(string_to_array(...))} so the GIN index on emirate,
     * job_category, experience_level, and job_type columns is honoured for
     * IN-style matching without client-side post-filtering.
     */
    interface SuggestProjection {
        String getVal();
        long getCnt();
    }

    @Query(value = """
        select j.title as val, count(*) as cnt
        from jobs j
        where j.is_active = true
          and (lower(j.title) like '%' || lower(:q) || '%'
               or (length(:q) >= 3 and word_similarity(lower(:q), lower(j.title)) >= 0.40))
        group by j.title
        order by max(case when lower(j.title) like lower(:q) || '%' then 2
                          when lower(j.title) like '%' || lower(:q) || '%' then 1 else 0 end) desc,
                 max(word_similarity(lower(:q), lower(j.title))) desc,
                 count(*) desc
        limit 5
        """, nativeQuery = true)
    List<SuggestProjection> suggestRoles(@Param("q") String q);

    @Query(value = """
        select j.company_name as val, count(*) as cnt
        from jobs j
        where j.is_active = true
          and (lower(j.company_name) like '%' || lower(:q) || '%'
               or (length(:q) >= 3 and word_similarity(lower(:q), lower(j.company_name)) >= 0.45))
        group by j.company_name
        order by max(case when lower(j.company_name) like lower(:q) || '%' then 2 else 1 end) desc,
                 max(word_similarity(lower(:q), lower(j.company_name))) desc,
                 count(*) desc
        limit 3
        """, nativeQuery = true)
    List<SuggestProjection> suggestCompanies(@Param("q") String q);

    @Query(value = """
        select skill from (
          select distinct jsonb_array_elements_text(j.technologies) as skill
          from jobs j
          where j.is_active = true
        ) t
        where lower(skill) like '%' || lower(:q) || '%'
           or (length(:q) >= 3 and similarity(lower(skill), lower(:q)) >= 0.35)
        order by (case when lower(skill) like lower(:q) || '%' then 0 else 1 end), skill
        limit 4
        """, nativeQuery = true)
    List<String> suggestSkills(@Param("q") String q);

    /**
     * Full multi-select + weighted full-text + prefix + trigram fuzzy search query.
     * <p>
     * {@code q} drives a {@code plainto_tsquery} full-text match when non-empty;
     * when empty the clause is a no-op.  When {@code q} is provided, results are
     * primarily ranked by {@code ts_rank} (relevance) and salary/date ordering
     * becomes a secondary tiebreaker via {@code NULLS LAST}.
     */
    @Query(value = """
        select * from jobs j
        where j.is_active = true
          and (:emirate  = '' or j.emirate          = any(string_to_array(:emirate,  ',')))
          and (:category = '' or j.job_category     = any(string_to_array(:category, ',')))
          and (:levels   = '' or j.experience_level = any(string_to_array(:levels,   ',')))
          and (:jobTypes = '' or j.job_type         = any(string_to_array(:jobTypes, ',')))
          and (cast(:remoteUae       as boolean) is null or j.remote_uae       = :remoteUae)
          and (cast(:immediateJoiner as boolean) is null or j.immediate_joiner = :immediateJoiner)
          and (:postedAfter = '' or coalesce(j.posted_at, j.created_at) >= cast(:postedAfter as timestamptz))
          and (cast(:salaryMin as numeric) is null
               or coalesce(j.salary_min, j.salary_max) >= cast(:salaryMin as numeric))
          and (cast(:salaryMax as numeric) is null
               or coalesce(j.salary_min, j.salary_max) <= cast(:salaryMax as numeric))
          and (:rawQ = '' or (
               (
                 setweight(to_tsvector('english', coalesce(j.title, '')), 'A') ||
                 setweight(to_tsvector('english', coalesce(j.company_name, '') || ' ' || coalesce(j.technologies::text, '')), 'B') ||
                 setweight(to_tsvector('english', coalesce(j.description, '') || ' ' || coalesce(j.requirements, '')), 'C')
               ) @@ websearch_to_tsquery('english', :q)
               or case when :prefixQ != '' then (
                    setweight(to_tsvector('english', coalesce(j.title, '')), 'A') ||
                    setweight(to_tsvector('english', coalesce(j.company_name, '') || ' ' || coalesce(j.technologies::text, '')), 'B') ||
                    setweight(to_tsvector('english', coalesce(j.description, '') || ' ' || coalesce(j.requirements, '')), 'C')
                  ) @@ to_tsquery('english', :prefixQ)
                  else false end
               or (
                 length(:rawQ) >= 3 and (
                   word_similarity(lower(:rawQ), lower(j.title)) >= 0.45
                   or word_similarity(lower(:rawQ), lower(j.company_name)) >= 0.55
                 )
               )
          ))
          and (
            :publishers = ''
            or (select bool_or(
                  coalesce(j.publisher, '')  ilike '%' || t.p || '%'
                  or coalesce(j.apply_url, '') ilike '%' || t.p || '%'
                  or (t.p = 'linkedin' and j.linkedin_url is not null)
                ) from unnest(string_to_array(:publishers, ',')) t(p))
          )
          and (:company = '' or lower(j.company_name) ilike concat('%', lower(:company), '%'))
          and (
            :applyMode = ''
            or (:applyMode = 'easy'     and j.apply_url is null and j.linkedin_url is null)
            or (:applyMode = 'external' and (j.apply_url is not null or j.linkedin_url is not null))
          )
          and (cast(:linkedinEasyApply as boolean) is null or j.linkedin_easy_apply = :linkedinEasyApply)
          and (:visaType = '' or j.visa_type = :visaType)
        order by
          -- Explicit date sort ("Newest first" / "Oldest first") always wins,
          -- even over search relevance below — a user who asked for newest-
          -- first expects exactly that, not relevance with date as an
          -- almost-never-reached tiebreaker.
          -- "Newest first" ranks a job that only carries a title/one-line summary
          -- (description under 300 chars) as if it were 5 days older, so equally
          -- fresh postings with a real description list first without thin ones
          -- disappearing from the 80-row page.
          case when :sortBy = 'relevance' and :rawQ != ''
               then (
                 case when lower(j.title) like '%' || lower(:rawQ) || '%' then 4.0 else 0.0 end
                 + word_similarity(lower(:rawQ), lower(j.title)) * 3.0
                 + ts_rank_cd(
                     setweight(to_tsvector('english', coalesce(j.title, '')), 'A') ||
                     setweight(to_tsvector('english', coalesce(j.company_name, '') || ' ' || coalesce(j.technologies::text, '')), 'B') ||
                     setweight(to_tsvector('english', coalesce(j.description, '') || ' ' || coalesce(j.requirements, '')), 'C'),
                     websearch_to_tsquery('english', :q)
                   ) * 2.0
                 + case when j.emirate is not null then 0.25 else 0.0 end
               )
          end desc nulls last,
          case when :sortBy = 'newest'
               then coalesce(j.posted_at, j.created_at)
                    - case when length(coalesce(j.description, '')) < 300
                           then interval '5 days' else interval '0 days' end
                    - case when j.emirate is null
                           then interval '7 days' else interval '0 days' end
          end desc nulls last,
          case when :sortBy = 'date_asc' then coalesce(j.posted_at, j.created_at) end asc  nulls last,
          case when :rawQ != ''
               then (
                 case when lower(j.title) like '%' || lower(:rawQ) || '%' then 4.0 else 0.0 end
                 + word_similarity(lower(:rawQ), lower(j.title)) * 2.0
                 + ts_rank_cd(
                     setweight(to_tsvector('english', coalesce(j.title, '')), 'A') ||
                     setweight(to_tsvector('english', coalesce(j.company_name, '') || ' ' || coalesce(j.technologies::text, '')), 'B') ||
                     setweight(to_tsvector('english', coalesce(j.description, '') || ' ' || coalesce(j.requirements, '')), 'C'),
                     websearch_to_tsquery('english', :q)
                   )
               )
          end desc nulls last,
          case when :sortBy = 'salary_desc'
               then coalesce(j.salary_max, j.salary_min) end desc nulls last,
          case when :sortBy = 'salary_asc'
               then coalesce(j.salary_min, j.salary_max) end asc  nulls last,
          j.created_at desc
        """,
        countQuery = """
        select count(*) from jobs j
        where j.is_active = true
          and (:emirate  = '' or j.emirate          = any(string_to_array(:emirate,  ',')))
          and (:category = '' or j.job_category     = any(string_to_array(:category, ',')))
          and (:levels   = '' or j.experience_level = any(string_to_array(:levels,   ',')))
          and (:jobTypes = '' or j.job_type         = any(string_to_array(:jobTypes, ',')))
          and (cast(:remoteUae       as boolean) is null or j.remote_uae       = :remoteUae)
          and (cast(:immediateJoiner as boolean) is null or j.immediate_joiner = :immediateJoiner)
          and (:postedAfter = '' or coalesce(j.posted_at, j.created_at) >= cast(:postedAfter as timestamptz))
          and (cast(:salaryMin as numeric) is null
               or coalesce(j.salary_min, j.salary_max) >= cast(:salaryMin as numeric))
          and (cast(:salaryMax as numeric) is null
               or coalesce(j.salary_min, j.salary_max) <= cast(:salaryMax as numeric))
          and (:rawQ = '' or (
               (
                 setweight(to_tsvector('english', coalesce(j.title, '')), 'A') ||
                 setweight(to_tsvector('english', coalesce(j.company_name, '') || ' ' || coalesce(j.technologies::text, '')), 'B') ||
                 setweight(to_tsvector('english', coalesce(j.description, '') || ' ' || coalesce(j.requirements, '')), 'C')
               ) @@ websearch_to_tsquery('english', :q)
               or case when :prefixQ != '' then (
                    setweight(to_tsvector('english', coalesce(j.title, '')), 'A') ||
                    setweight(to_tsvector('english', coalesce(j.company_name, '') || ' ' || coalesce(j.technologies::text, '')), 'B') ||
                    setweight(to_tsvector('english', coalesce(j.description, '') || ' ' || coalesce(j.requirements, '')), 'C')
                  ) @@ to_tsquery('english', :prefixQ)
                  else false end
               or (
                 length(:rawQ) >= 3 and (
                   word_similarity(lower(:rawQ), lower(j.title)) >= 0.45
                   or word_similarity(lower(:rawQ), lower(j.company_name)) >= 0.55
                 )
               )
          ))
          and (
            :publishers = ''
            or (select bool_or(
                  coalesce(j.publisher, '')  ilike '%' || t.p || '%'
                  or coalesce(j.apply_url, '') ilike '%' || t.p || '%'
                  or (t.p = 'linkedin' and j.linkedin_url is not null)
                ) from unnest(string_to_array(:publishers, ',')) t(p))
          )
          and (:company = '' or lower(j.company_name) ilike concat('%', lower(:company), '%'))
          and (
            :applyMode = ''
            or (:applyMode = 'easy'     and j.apply_url is null and j.linkedin_url is null)
            or (:applyMode = 'external' and (j.apply_url is not null or j.linkedin_url is not null))
          )
          and (cast(:linkedinEasyApply as boolean) is null or j.linkedin_easy_apply = :linkedinEasyApply)
          and (:visaType = '' or j.visa_type = :visaType)
        """,
        nativeQuery = true)
    Page<Job> filterMulti(@Param("emirate")        String emirate,
                          @Param("category")       String category,
                          @Param("levels")         String levels,
                          @Param("jobTypes")       String jobTypes,
                          @Param("remoteUae")      Boolean remoteUae,
                          @Param("immediateJoiner") Boolean immediateJoiner,
                          @Param("postedAfter")    String postedAfter,
                          @Param("salaryMin")      Integer salaryMin,
                          @Param("salaryMax")      Integer salaryMax,
                          @Param("sortBy")         String sortBy,
                          @Param("q")              String q,
                          @Param("prefixQ")        String prefixQ,
                          @Param("rawQ")           String rawQ,
                          @Param("publishers")     String publishers,
                          @Param("company")        String company,
                          @Param("applyMode")      String applyMode,
                          @Param("linkedinEasyApply") Boolean linkedinEasyApply,
                          @Param("visaType")       String visaType,
                          Pageable pageable);
}
