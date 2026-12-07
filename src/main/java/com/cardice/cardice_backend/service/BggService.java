package com.cardice.cardice_backend.service;

import com.cardice.cardice_backend.dto.Dtos.BggDetails;
import com.cardice.cardice_backend.dto.Dtos.BggGame;
import com.cardice.cardice_backend.dto.Dtos.BggResult;
import com.cardice.cardice_backend.exception.ApiException;
import com.cardice.cardice_backend.exception.ResourceNotFoundException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.HtmlUtils;
import org.springframework.web.util.UriComponentsBuilder;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Collectors;

/**
 * Cerca i fitxes de jocs a BoardGameGeek (XML API2). La crida es fa sempre des del backend perquè
 * el token no pot quedar dins de l'app. Les respostes es guarden en memòria.
 * Dades de BoardGameGeek: ús no comercial i cal citar-ne la font.
 */
@Service
public class BggService {

    private static final Duration CACHE_TTL = Duration.ofMinutes(10);
    private static final Duration DETAILS_TTL = Duration.ofHours(6);
    private static final int MAX_CACHE_ENTRIES = 500;
    private static final int MAX_RESULTS = 20; // També és el màxim d'ids que admet una crida a "thing"

    private record Cached(Instant at, List<BggResult> results) {
    }

    private record CachedDetails(Instant at, BggDetails details) {
    }

    private static final long MIN_GAP_MS = 5000;

    private final ReentrantLock gate = new ReentrantLock();
    private long lastCallAt = 0;

    private final String token;
    private final String baseUrl;
    private final RestClient client;
    private final Map<String, Cached> cache = new ConcurrentHashMap<>();
    private final Map<Integer, CachedDetails> detailsCache = new ConcurrentHashMap<>();

    public BggService(@Value("${bgg.token:}") String token,
                      @Value("${bgg.base-url:https://boardgamegeek.com/xmlapi2}") String baseUrl) {
        this.token = token == null ? "" : token.trim();
        this.baseUrl = baseUrl;
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory();
        factory.setReadTimeout(Duration.ofSeconds(8));
        this.client = RestClient.builder().requestFactory(factory).build();
    }

    /** Resultats amb foto i autor. Si les fitxes fallen, es retornen igualment sense eixes dades. */
    public List<BggGame> search(String raw) {
        List<BggResult> found = find(raw);
        Map<Integer, BggDetails> details;
        try {
            details = details(found.stream().map(BggResult::id).toList());
        } catch (ApiException e) {
            details = Map.of();
        }
        Map<Integer, BggDetails> known = details;
        return found.stream().map(r -> {
            BggDetails d = known.get(r.id());
            return d == null
                    ? new BggGame(r.id(), r.name(), r.year(), null, List.of())
                    : new BggGame(r.id(), r.name(), r.year(), d.thumbnail(), d.authors());
        }).toList();
    }

    /** Fitxa completa d'un joc. */
    public BggDetails game(Integer bggId) {
        BggDetails found = details(List.of(bggId)).get(bggId);
        if (found == null) {
            throw new ResourceNotFoundException("BoardGameGeek does not have this game");
        }
        return found;
    }

    /** Fitxes per id. Només demana a BGG les que no té guardades, totes en una crida. */
    public Map<Integer, BggDetails> details(List<Integer> ids) {
        Map<Integer, BggDetails> result = new HashMap<>();
        List<Integer> missing = new ArrayList<>();
        for (Integer id : ids.stream().distinct().toList()) {
            CachedDetails cached = detailsCache.get(id);
            if (cached != null && cached.at().plus(DETAILS_TTL).isAfter(Instant.now())) {
                result.put(id, cached.details());
            } else {
                missing.add(id);
            }
        }
        if (missing.isEmpty()) {
            return result;
        }
        requireToken();
        for (int from = 0; from < missing.size(); from += MAX_RESULTS) {
            List<Integer> chunk = missing.subList(from, Math.min(from + MAX_RESULTS, missing.size()));
            URI uri = UriComponentsBuilder.fromUriString(baseUrl + "/thing")
                    .queryParam("id", chunk.stream().map(String::valueOf).collect(Collectors.joining(",")))
                    .queryParam("stats", 1)
                    .build()
                    .toUri();
            for (BggDetails d : parseDetails(fetch(uri))) {
                if (detailsCache.size() >= MAX_CACHE_ENTRIES) {
                    detailsCache.clear();
                }
                detailsCache.put(d.id(), new CachedDetails(Instant.now(), d));
                result.put(d.id(), d);
            }
        }
        return result;
    }

    private List<BggResult> find(String raw) {
        String query = raw == null ? "" : raw.trim();
        if (query.length() < 2) {
            return List.of();
        }
        if (query.length() > 100) {
            query = query.substring(0, 100);
        }
        requireToken();

        String key = query.toLowerCase();
        Cached cached = cache.get(key);
        if (cached != null && cached.at().plus(CACHE_TTL).isAfter(Instant.now())) {
            return cached.results();
        }

        URI uri = UriComponentsBuilder.fromUriString(baseUrl + "/search")
                .queryParam("query", "{q}")
                .queryParam("type", "boardgame")
                .encode()
                .buildAndExpand(query)
                .toUri();
        List<BggResult> results = parse(fetch(uri), query);
        if (cache.size() >= MAX_CACHE_ENTRIES) {
            cache.clear();
        }
        cache.put(key, new Cached(Instant.now(), results));
        return results;
    }

    private void requireToken() {
        if (token.isEmpty()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "BoardGameGeek search is not configured. You can add your own game.");
        }
    }

    /**
     * Resultat d'una cerca recent amb aquest id. Serveix per no fiar-nos del nom que envia el client:
     * només s'accepten jocs de BGG que el servidor ha vist de veritat.
     */
    public java.util.Optional<BggResult> findKnown(Integer bggId) {
        return cache.values().stream()
                .flatMap(c -> c.results().stream())
                .filter(r -> r.id().equals(bggId))
                .findFirst();
    }

    /**
     * BGG limita les peticions (500/503 si n'hi ha massa; demanen ~5 s entre peticions).
     * Totes les crides surten d'una a una i separades; si la cua s'allarga massa, es rebutja.
     */
    private void waitForSlot() {
        ApiException busy = new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                "Too many searches at once. Please try again in a few seconds.");
        try {
            if (!gate.tryLock(8, TimeUnit.SECONDS)) {
                throw busy;
            }
            try {
                long wait = lastCallAt + MIN_GAP_MS - System.currentTimeMillis();
                if (wait > 0) {
                    Thread.sleep(wait);
                }
                lastCallAt = System.currentTimeMillis();
            } finally {
                gate.unlock();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw busy;
        }
    }

    private String fetch(URI uri) {
        waitForSlot();
        try {
            return client.get()
                    .uri(uri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header(HttpHeaders.ACCEPT, "application/xml")
                    .retrieve()
                    .body(String.class);
        } catch (HttpStatusCodeException e) {
            int status = e.getStatusCode().value();
            if (status == 401 || status == 403) {
                throw new ApiException(HttpStatus.BAD_GATEWAY,
                        "BoardGameGeek rejected the token. It needs to be checked or renewed.");
            }
            if (status == 429 || status == 500 || status == 503) {
                throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                        "BoardGameGeek is overloaded. Please try again in a moment.");
            }
            throw new ApiException(HttpStatus.BAD_GATEWAY, "BoardGameGeek responded with an error.");
        } catch (ResourceAccessException e) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Cannot connect to BoardGameGeek.");
        }
    }

    private static ApiException invalidResponse() {
        return new ApiException(HttpStatus.BAD_GATEWAY, "Invalid response from BoardGameGeek.");
    }

    /** Els elements "item" de la resposta XML. */
    private static List<Element> items(String xml) {
        if (xml == null || xml.isBlank()) {
            return List.of();
        }
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            // Evita XXE: res de DOCTYPE ni entitats externes.
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            Document doc = factory.newDocumentBuilder()
                    .parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));

            NodeList nodes = doc.getElementsByTagName("item");
            List<Element> items = new ArrayList<>();
            for (int i = 0; i < nodes.getLength(); i++) {
                items.add((Element) nodes.item(i));
            }
            return items;
        } catch (Exception e) {
            throw invalidResponse();
        }
    }

    /** Converteix la resposta de "search" en resultats, els exactes primer. Visible per a proves. */
    static List<BggResult> parse(String xml, String query) {
        List<BggResult> results = new ArrayList<>();
        for (Element item : items(xml)) {
            Integer id = toInt(item.getAttribute("id"));
            String name = primaryName(item);
            if (id == null || name == null) {
                continue;
            }
            results.add(new BggResult(id, name, intValue(item, "yearpublished")));
        }

        String q = query.toLowerCase();
        results.sort(Comparator
                .comparingInt((BggResult r) -> rank(r.name().toLowerCase(), q))
                .thenComparingInt(r -> r.name().length())
                .thenComparing(BggResult::name));
        return results.size() > MAX_RESULTS ? List.copyOf(results.subList(0, MAX_RESULTS)) : results;
    }

    /** Converteix la resposta de "thing" en fitxes. */
    private static List<BggDetails> parseDetails(String xml) {
        List<BggDetails> result = new ArrayList<>();
        for (Element item : items(xml)) {
            Integer id = toInt(item.getAttribute("id"));
            String name = primaryName(item);
            if (id == null || name == null) {
                continue;
            }
            // BGG envia la descripció amb entitats HTML (&mdash;, &#10;...) dins de l'XML.
            String description = text(item, "description");
            result.add(new BggDetails(id, name,
                    intValue(item, "yearpublished"),
                    imageUrl(item, "thumbnail"),
                    imageUrl(item, "image"),
                    links(item, "boardgamedesigner"),
                    description == null ? null : HtmlUtils.htmlUnescape(description).trim(),
                    intValue(item, "minplayers"),
                    intValue(item, "maxplayers"),
                    intValue(item, "playingtime"),
                    intValue(item, "minage"),
                    decimalValue(item, "average"),
                    decimalValue(item, "averageweight"),
                    links(item, "boardgamecategory"),
                    links(item, "boardgamemechanic"),
                    links(item, "boardgamepublisher")));
        }
        return result;
    }

    private static int rank(String name, String q) {
        if (name.equals(q)) return 0;
        if (name.startsWith(q)) return 1;
        return 2;
    }

    private static String primaryName(Element item) {
        NodeList names = item.getElementsByTagName("name");
        String fallback = null;
        for (int i = 0; i < names.getLength(); i++) {
            Element name = (Element) names.item(i);
            String value = name.getAttribute("value");
            if (value.isBlank()) continue;
            if ("primary".equals(name.getAttribute("type"))) return value;
            if (fallback == null) fallback = value;
        }
        return fallback;
    }

    private static Element first(Element item, String tag) {
        NodeList nodes = item.getElementsByTagName(tag);
        return nodes.getLength() == 0 ? null : (Element) nodes.item(0);
    }

    private static String text(Element item, String tag) {
        Element element = first(item, tag);
        if (element == null || element.getTextContent().isBlank()) return null;
        return element.getTextContent().trim();
    }

    private static String imageUrl(Element item, String tag) {
        String url = text(item, tag);
        return url != null && url.startsWith("https://") ? url : null;
    }

    /** Valor enter de {@code <tag value="..."/>}; BGG usa 0 quan no ho sap. */
    private static Integer intValue(Element item, String tag) {
        Element element = first(item, tag);
        Integer value = element == null ? null : toInt(element.getAttribute("value"));
        return value == null || value == 0 ? null : value;
    }

    /** Nota o dificultat, amb un decimal. */
    private static Double decimalValue(Element item, String tag) {
        Element element = first(item, tag);
        if (element == null) return null;
        try {
            double value = Double.parseDouble(element.getAttribute("value"));
            return value > 0 ? Math.round(value * 10) / 10.0 : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static List<String> links(Element item, String type) {
        List<String> values = new ArrayList<>();
        NodeList links = item.getElementsByTagName("link");
        for (int i = 0; i < links.getLength(); i++) {
            Element link = (Element) links.item(i);
            if (type.equals(link.getAttribute("type"))) {
                values.add(link.getAttribute("value"));
            }
        }
        return values;
    }

    private static Integer toInt(String value) {
        try {
            return Integer.valueOf(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
