package com.uaeitjobs.controller;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * Caching proxy for company logos ({@code GET /api/v1/logos/{domain}}).
 *
 * <p>Avoids calling {@code img.logo.dev} directly from every visitor's browser
 * (which burns upstream quota on every page view and exposes the publishable
 * token). Each unique domain is fetched at most once, stored in Caffeine
 * memory and on disk under {@code ${app.upload-dir}/logos/}, and served with
 * a 30-day immutable {@code Cache-Control} header. Negative misses (404s) are
 * cached for 7 days so guessed domains don't re-hit upstream either.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/logos")
public class LogoCacheController {

    private static final Pattern VALID_DOMAIN = Pattern.compile("^[a-z0-9.-]+\\.[a-z]{2,}$");
    private static final byte[] MISS_SENTINEL = new byte[0];
    private static final Duration NEGATIVE_TTL = Duration.ofDays(7);

    private final Cache<String, byte[]> memoryCache = Caffeine.newBuilder()
            .maximumSize(2_000)
            .expireAfterWrite(30, TimeUnit.DAYS)
            .build();

    private final ConcurrentHashMap<String, Object> domainLocks = new ConcurrentHashMap<>();
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    @Value("${app.logo.dev-key:}")
    private String logoDevKey;

    @Value("${app.upload-dir:uploads}")
    private String uploadDir;

    @GetMapping("/{domain:.+}")
    public ResponseEntity<byte[]> getLogo(
            @PathVariable String domain,
            @RequestParam(required = false) String name) {
        String clean = domain == null ? "" : domain.trim().toLowerCase(Locale.ROOT);
        if (clean.length() > 120 || clean.contains("..") || !VALID_DOMAIN.matcher(clean).matches()) {
            return ResponseEntity.badRequest().build();
        }

        byte[] cached = memoryCache.getIfPresent(clean);
        if (cached != null) {
            return buildResponse(cached, clean, name);
        }

        Object lock = domainLocks.computeIfAbsent(clean, k -> new Object());
        try {
            synchronized (lock) {
                cached = memoryCache.getIfPresent(clean);
                if (cached != null) {
                    return buildResponse(cached, clean, name);
                }
                byte[] loaded = loadFromDiskOrFetch(clean);
                memoryCache.put(clean, loaded);
                return buildResponse(loaded, clean, name);
            }
        } finally {
            domainLocks.remove(clean, lock);
        }
    }

    private ResponseEntity<byte[]> buildResponse(byte[] bytes, String domain, String name) {
        if (bytes.length == 0) {
            // Return a clean 200 SVG initials badge instead of 404 so browsers
            // never log red 404 network errors while still caching the miss.
            String svg = fallbackSvg(name, domain);
            return ResponseEntity.ok()
                    .contentType(MediaType.valueOf("image/svg+xml"))
                    .cacheControl(CacheControl.maxAge(7, TimeUnit.DAYS).cachePublic())
                    .header("X-Content-Type-Options", "nosniff")
                    .body(svg.getBytes(StandardCharsets.UTF_8));
        }
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .cacheControl(CacheControl.maxAge(30, TimeUnit.DAYS).cachePublic().immutable())
                .header("X-Content-Type-Options", "nosniff")
                .body(bytes);
    }

    private static String fallbackSvg(String name, String domain) {
        String src = (name != null && !name.isBlank()) ? name.trim() : domain.replaceFirst("\\.[^.]+$", "");
        String[] words = src.replaceAll("[^A-Za-z0-9\\s]", " ").trim().split("\\s+");
        String initials;
        if (words.length >= 2 && !words[0].isEmpty() && !words[1].isEmpty()) {
            initials = ("" + words[0].charAt(0) + words[1].charAt(0)).toUpperCase(Locale.ROOT);
        } else if (!words[0].isEmpty()) {
            initials = words[0].substring(0, Math.min(2, words[0].length())).toUpperCase(Locale.ROOT);
        } else {
            initials = "IT";
        }
        return "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 64 64\">"
                + "<rect width=\"64\" height=\"64\" rx=\"14\" fill=\"#f1f5f9\"/>"
                + "<text x=\"32\" y=\"39\" text-anchor=\"middle\" "
                + "font-family=\"system-ui,-apple-system,sans-serif\" font-size=\"24\" font-weight=\"700\" fill=\"#334155\">"
                + initials + "</text></svg>";
    }

    private byte[] loadFromDiskOrFetch(String domain) {
        Path dir = Path.of(uploadDir, "logos");
        Path imgPath = dir.resolve(domain + ".png");
        Path missPath = dir.resolve(domain + ".miss");

        try {
            if (Files.isRegularFile(imgPath) && Files.size(imgPath) > 0) {
                return Files.readAllBytes(imgPath);
            }
            if (Files.isRegularFile(missPath)) {
                Instant mtime = Files.getLastModifiedTime(missPath).toInstant();
                if (mtime.plus(NEGATIVE_TTL).isAfter(Instant.now())) {
                    return MISS_SENTINEL;
                }
            }
        } catch (IOException e) {
            log.debug("Logo disk read failed for {}: {}", domain, e.getMessage());
        }

        byte[] fetched = fetchUpstream(domain);
        try {
            Files.createDirectories(dir);
            if (fetched.length > 0) {
                Path tmp = dir.resolve(domain + ".png.tmp");
                Files.write(tmp, fetched);
                Files.move(tmp, imgPath, StandardCopyOption.REPLACE_EXISTING);
                Files.deleteIfExists(missPath);
            } else {
                Files.writeString(missPath, Instant.now().toString());
            }
        } catch (IOException e) {
            log.debug("Logo disk write failed for {}: {}", domain, e.getMessage());
        }
        return fetched;
    }

    private byte[] fetchUpstream(String domain) {
        String upstreamUrl = (logoDevKey != null && !logoDevKey.isBlank())
                ? "https://img.logo.dev/" + domain + "?token=" + logoDevKey + "&size=200&format=png&fallback=404"
                : "https://www.google.com/s2/favicons?sz=128&domain=" + domain;
        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(upstreamUrl))
                    .timeout(Duration.ofSeconds(8))
                    .GET()
                    .build();
            HttpResponse<byte[]> resp = http.send(req, HttpResponse.BodyHandlers.ofByteArray());
            if (resp.statusCode() == 200 && resp.body() != null && resp.body().length > 0) {
                return resp.body();
            }
        } catch (Exception e) {
            log.debug("Upstream logo fetch failed for {}: {}", domain, e.getMessage());
        }
        return MISS_SENTINEL;
    }
}
