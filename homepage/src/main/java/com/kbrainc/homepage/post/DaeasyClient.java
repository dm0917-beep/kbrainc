package com.kbrainc.homepage.post;

import com.kbrainc.homepage.config.HomepageProperties;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 데이지에는 RSS나 공개 API가 없어 목록과 글 페이지를 읽는다.
 * 제목과 날짜는 각 글이 검색엔진용으로 제공하는 정보(JSON-LD, Open Graph)에서 가져온다.
 */
@Component
class DaeasyClient {

    private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");
    private static final int MAX_SUMMARY = 500;
    private static final int MAX_TITLE = 200;
    private static final int MAX_URL = 500;

    /** 데이지의 '교육후기'를 홈페이지의 Story로 가져온다. */
    private static final Map<String, PostCategory> SECTIONS = Map.of(
            "/insights", PostCategory.INSIGHT,
            "/cases", PostCategory.STORY);

    /** 목록 화면은 한 쪽만 보여주지만, 페이지에 담긴 데이터에는 모든 글의 주소가 있다. */
    private static final Pattern ARTICLE_PATH = Pattern.compile("(/(?:insights|cases))/([^\"\\\\/?#<>\\s]+)[\"\\\\]");

    private final String baseUrl;
    private final RestClient http;
    private final JsonMapper json;

    DaeasyClient(HomepageProperties properties, JsonMapper json) {
        this.baseUrl = properties.daeasy().baseUrl();
        this.json = json;
        JdkClientHttpRequestFactory requests = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
        requests.setReadTimeout(Duration.ofSeconds(15));
        this.http = RestClient.builder().requestFactory(requests)
                .defaultHeader("User-Agent", "kbrainc-homepage").build();
    }

    /** 사이트맵은 배포할 때만 갱신되어 최근 글이 빠지므로 목록 페이지에서 찾는다. */
    Set<String> findArticleUrls() {
        Set<String> urls = new LinkedHashSet<>();
        for (String section : SECTIONS.keySet()) {
            Matcher path = ARTICLE_PATH.matcher(fetch(baseUrl + section));
            while (path.find()) {
                // 같은 글이 한글 주소와 인코딩된 주소로 함께 나오므로 한 가지로 맞춘다.
                String slug = UriUtils.decode(path.group(2), StandardCharsets.UTF_8);
                urls.add(baseUrl + path.group(1) + "/" + UriUtils.encodePathSegment(slug, StandardCharsets.UTF_8));
            }
        }
        return urls;
    }

    /** @param stylesheets 이번 실행에서 이미 받은 CSS. 글마다 다시 받지 않게 한다. */
    DaeasyArticle read(String url, Map<String, String> stylesheets) {
        Document page = Jsoup.parse(fetch(url), url);
        JsonNode article = page.select("script[type=application/ld+json]").stream()
                .map(script -> json.readTree(script.data()))
                .filter(node -> "Article".equals(node.path("@type").asString("")))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("글 정보가 없습니다."));

        String title = article.path("headline").asString("").replaceFirst("\\s+—\\s+케이브레인컴퍼니\\(데이지\\)$", "");
        if (title.isBlank()) {
            throw new IllegalStateException("제목이 없습니다.");
        }
        // JSON-LD의 이미지 주소는 잘못된 글이 있어 Open Graph 값을 쓴다.
        String image = page.select("meta[property=og:image]").attr("content");
        String css = readCss(page, stylesheets);
        return new DaeasyArticle(url, Objects.requireNonNull(categoryOf(url)), cut(title, MAX_TITLE),
                cut(page.select("meta[property=og:description]").attr("content"), MAX_SUMMARY),
                image.startsWith("https://") && image.length() <= MAX_URL ? image : null,
                parseDate(article.path("datePublished").asString("")),
                DaeasyMarkup.extractArticle(page), css);
    }

    private String readCss(Document page, Map<String, String> stylesheets) {
        return page.select("link[rel=stylesheet][href]").stream()
                .map(link -> link.absUrl("href"))
                .filter(href -> href.startsWith(baseUrl + "/"))
                .map(href -> stylesheets.computeIfAbsent(href, key -> DaeasyMarkup.adaptCss(fetch(key))))
                .collect(Collectors.joining("\n"));
    }

    private PostCategory categoryOf(String url) {
        return SECTIONS.entrySet().stream()
                .filter(section -> url.startsWith(baseUrl + section.getKey() + "/"))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse(null);
    }

    private String fetch(String url) {
        // 주소가 이미 인코딩되어 있으므로 문자열 대신 URI로 넘겨 다시 인코딩되지 않게 한다.
        return Objects.requireNonNull(http.get().uri(URI.create(url)).retrieve().body(String.class));
    }

    private static Instant parseDate(String value) {
        return value.contains("T")
                ? OffsetDateTime.parse(value).toInstant()
                : LocalDate.parse(value).atStartOfDay(KOREA).toInstant();
    }

    private static String cut(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max - 1) + "…";
    }
}
