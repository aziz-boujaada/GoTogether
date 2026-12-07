package org.example.gotogether.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.example.gotogether.dto.response.LocationResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;

@Service
public class LocationService {
    private static final int PHOTON_RESULT_LIMIT = 20;
    private static final long RATE_LIMIT_WINDOW_MILLIS = Duration.ofMinutes(1).toMillis();

    private final RestClient photonClient;
    private final int requestsPerMinute;
    private final Cache<String, List<LocationResponse>> searchCache;
    private final Cache<String, RateLimitWindow> rateLimitCache;

    public LocationService(
            RestClient photonClient,
            @Value("${app.locations.rate-limit.requests-per-minute:30}") int requestsPerMinute,
            @Value("${app.locations.cache-ttl-minutes:720}") long cacheTtlMinutes
    ) {
        if (requestsPerMinute < 1 || cacheTtlMinutes < 1) {
            throw new IllegalArgumentException("Location cache and rate-limit settings must be positive");
        }
        this.photonClient = photonClient;
        this.requestsPerMinute = requestsPerMinute;
        this.searchCache = Caffeine.newBuilder()
                .maximumSize(10_000)
                .expireAfterWrite(Duration.ofMinutes(cacheTtlMinutes))
                .build();
        this.rateLimitCache = Caffeine.newBuilder()
                .maximumSize(10_000)
                .expireAfterAccess(Duration.ofMinutes(2))
                .build();
    }

    public List<LocationResponse> search(String query, String clientAddress) {
        String normalizedQuery = normalizeQuery(query);
        enforceRateLimit(clientAddress);

        String cacheKey = normalizedQuery.toLowerCase(Locale.ROOT);
        return searchCache.get(cacheKey, ignored -> fetchLocations(normalizedQuery));
    }

    private String normalizeQuery(String query) {
        if (query == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le paramètre q est requis.");
        }
        String normalized = query.trim().replaceAll("\\s+", " ");
        if (normalized.length() < 3 || normalized.length() > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La recherche doit contenir entre 3 et 100 caractères."
            );
        }
        return normalized;
    }

    private void enforceRateLimit(String clientAddress) {
        String key = clientAddress == null || clientAddress.isBlank() ? "unknown" : clientAddress;
        RateLimitWindow window = rateLimitCache.get(key, ignored -> new RateLimitWindow());
        synchronized (window) {
            long now = System.currentTimeMillis();
            if (now - window.startedAtMillis >= RATE_LIMIT_WINDOW_MILLIS) {
                window.startedAtMillis = now;
                window.requestCount = 0;
            }
            if (window.requestCount >= requestsPerMinute) {
                throw new ResponseStatusException(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "Trop de recherches de lieux. Veuillez réessayer dans une minute."
                );
            }
            window.requestCount++;
        }
    }

    private List<LocationResponse> fetchLocations(String query) {
        JsonNode response;
        try {
            response = photonClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .queryParam("q", query)
                            .queryParam("countrycode", "MA")
                            .queryParam("lang", "fr")
                            .queryParam("limit", PHOTON_RESULT_LIMIT)
                            .build())
                    .retrieve()
                    .body(JsonNode.class);
        } catch (ResourceAccessException exception) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Le service de recherche de lieux ne répond pas.",
                    exception
            );
        } catch (RestClientResponseException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Le service de recherche de lieux a renvoyé une erreur.",
                    exception
            );
        } catch (RestClientException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "La réponse du service de recherche de lieux est invalide.",
                    exception
            );
        }

        JsonNode features = response == null ? null : response.get("features");
        if (features == null || !features.isArray()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "La réponse du service de recherche de lieux est invalide."
            );
        }

        Map<String, LocationResponse> locations = new LinkedHashMap<>();
        for (JsonNode feature : features) {
            LocationResponse location = toLocation(feature);
            if (location != null) {
                locations.putIfAbsent(location.sourceId(), location);
            }
        }
        return List.copyOf(new ArrayList<>(locations.values()));
    }

    private LocationResponse toLocation(JsonNode feature) {
        JsonNode properties = feature.path("properties");
        String placeKey = text(properties, "osm_key");
        String placeType = text(properties, "osm_value");
        if (!"place".equals(placeKey)
                || !List.of("city", "town", "village").contains(placeType)
                || !"MA".equalsIgnoreCase(text(properties, "countrycode"))) {
            return null;
        }

        String name = firstNonBlank(
                text(properties, "name"),
                text(properties, "city"),
                text(properties, "town"),
                text(properties, "village"),
                text(properties, "locality")
        );
        String osmType = text(properties, "osm_type");
        String osmId = text(properties, "osm_id");
        JsonNode coordinates = feature.path("geometry").path("coordinates");
        if (name == null || osmType == null || osmId == null || !coordinates.isArray()
                || coordinates.size() < 2
                || !coordinates.get(0).isNumber()
                || !coordinates.get(1).isNumber()) {
            return null;
        }

        double longitude = coordinates.get(0).asDouble();
        double latitude = coordinates.get(1).asDouble();
        if (!Double.isFinite(latitude) || !Double.isFinite(longitude)
                || latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180) {
            return null;
        }

        return new LocationResponse(
                name,
                firstNonBlank(text(properties, "state"), text(properties, "region"), text(properties, "county")),
                latitude,
                longitude,
                osmType + ":" + osmId
        );
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() || !value.isValueNode() ? null : value.asText();
    }

    private static String firstNonBlank(String... candidates) {
        for (String candidate : candidates) {
            if (candidate != null && !candidate.isBlank()) {
                return candidate.trim();
            }
        }
        return null;
    }

    private static final class RateLimitWindow {
        private long startedAtMillis = System.currentTimeMillis();
        private int requestCount;
    }
}
