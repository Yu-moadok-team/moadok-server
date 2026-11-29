package com.moadok.server.image;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
public class ServiceIconSearch {
    private static final String COMMONS_API = "https://commons.wikimedia.org/w/api.php";
    private final ObjectMapper json;
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3)).build();

    public ServiceIconSearch(ObjectMapper json) {
        this.json = json;
    }

    /** 지원 서비스면 확인된 아이콘(verified=true)을 1순위로, 그 뒤에 Commons 검색 결과(최대 5개) */
    List<Icon> find(String name) {
        List<Icon> results = new ArrayList<>();
        KnownServiceIcons.find(name).ifPresent(results::add);
        for (Icon icon : search(name)) {
            if (results.stream().noneMatch(known -> known.imageUrl().equals(icon.imageUrl()))) {
                results.add(icon);
            }
        }
        return List.copyOf(results);
    }

    List<Icon> search(String name) {
        String keywords = name.replaceAll("[^\\p{L}\\p{N}]+", " ").strip();
        URI uri = UriComponentsBuilder.fromUriString(COMMONS_API)
                .queryParam("action", "query")
                .queryParam("generator", "search")
                .queryParam("gsrnamespace", 6)
                .queryParam("gsrlimit", 5)
                .queryParam("gsrsearch", "{query}")
                .queryParam("prop", "imageinfo")
                .queryParam("iiprop", "url")
                .queryParam("iiurlwidth", 120)
                .queryParam("format", "json")
                .queryParam("formatversion", 2)
                .encode()
                .buildAndExpand("intitle:" + keywords + " logo")
                .toUri();

        var request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(4))
                .header("User-Agent", "Moadok/1.0 (service icon lookup; github.com/Yu-moadok-team)")
                .GET().build();
        try {
            var response = client.send(request, HttpResponse.BodyHandlers.ofString());
            return response.statusCode() == 200 ? parse(json.readTree(response.body())) : List.of();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return List.of();
        } catch (java.io.IOException | tools.jackson.core.JacksonException e) {
            return List.of();
        }
    }

    static List<Icon> parse(JsonNode root) {
        List<RankedIcon> results = new ArrayList<>();
        for (JsonNode page : root.path("query").path("pages")) {
            JsonNode image = page.path("imageinfo").path(0);
            String thumbnail = image.path("thumburl").asString();
            String source = image.path("descriptionurl").asString();
            if ((thumbnail.startsWith("https://upload.wikimedia.org/")
                    || thumbnail.startsWith("https://thumb.wikimedia.org/"))
                    && source.startsWith("https://commons.wikimedia.org/")) {
                results.add(new RankedIcon(page.path("index").asInt(Integer.MAX_VALUE),
                        new Icon(thumbnail, source, false)));
            }
        }
        return results.stream().sorted(Comparator.comparingInt(RankedIcon::index))
                .map(RankedIcon::icon).toList();
    }

    /** verified: 모아독이 확인한 지원 서비스 아이콘이면 true (앱이 자동 선택), 검색 결과면 false */
    public record Icon(String imageUrl, String sourceUrl, boolean verified) {}
    private record RankedIcon(int index, Icon icon) {}
}
