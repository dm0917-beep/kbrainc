package com.kbrainc.homepage;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mariadb.MariaDBContainer;

@SpringBootTest(properties = {
        "homepage.admin.api-key=" + ApiTest.KEY,
        "homepage.inquiry.max-per-ten-minutes=3"
})
@AutoConfigureMockMvc
@Testcontainers
class ApiTest {

    static final String KEY = "test-only-key-0123456789-0123456789";

    @Container
    @ServiceConnection
    static final MariaDBContainer DB = new MariaDBContainer("mariadb:11.4");

    /** 데이지 사이트를 흉내 내는 서버. 경로별 응답을 담는다. */
    static final Map<String, String> DAEASY_PAGES = new ConcurrentHashMap<>();
    static final HttpServer DAEASY = startDaeasy();

    @DynamicPropertySource
    static void daeasy(DynamicPropertyRegistry registry) {
        registry.add("homepage.daeasy.base-url", ApiTest::daeasyUrl);
    }

    @AfterAll
    static void stopDaeasy() {
        DAEASY.stop(0);
    }

    @Autowired
    MockMvcTester mvc;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void clean() {
        for (String table : new String[] {"post", "imported_article", "imported_stylesheet", "inquiry", "inquiry_access_log", "project_reference", "client",
                "company_history", "policy"}) {
            jdbc.execute("DELETE FROM " + table);
        }
    }

    // 접근 권한

    @Test
    void adminApiRequiresKeyAndActor() {
        assertThat(mvc.get().uri("/api/admin/posts")).hasStatus(401);
        assertThat(mvc.get().uri("/api/admin/posts").header("X-Api-Key", KEY).header("X-Actor-Roles", "PUBLISHER"))
                .hasStatus(401);
        assertThat(mvc.get().uri("/api/admin/posts").header("X-Api-Key", "wrong").header("X-Actor-Id", "kim")
                .header("X-Actor-Roles", "PUBLISHER")).hasStatus(401);
        assertThat(mvc.get().uri("/anything-else")).hasStatus(403);
    }

    @Test
    void rolesLimitWhatStaffCanDo() {
        long id = createPost("AUTHOR", "초안");
        assertThat(admin(HttpMethod.POST, "/api/admin/posts/" + id + "/publish", "AUTHOR", null)).hasStatus(403);
        assertThat(admin(HttpMethod.GET, "/api/admin/inquiries", "AUTHOR,PUBLISHER", null)).hasStatus(403);
        assertThat(admin(HttpMethod.GET, "/api/admin/posts", "INQUIRY", null)).hasStatus(403);
        assertThat(admin(HttpMethod.PUT, "/api/admin/site-info", "AUTHOR", "{}")).hasStatus(403);
        assertThat(admin(HttpMethod.GET, "/api/admin/posts", "SUPERUSER", null)).hasStatus(403);
    }

    // 소식

    @Test
    void draftBecomesPublicOnlyWhilePublished() {
        long id = createPost("AUTHOR", "새 소식");
        assertThat(mvc.get().uri("/api/public/posts/" + id)).hasStatus(404);

        assertThat(admin(HttpMethod.POST, "/api/admin/posts/" + id + "/publish", "PUBLISHER", null)).hasStatusOk();
        assertThat(mvc.get().uri("/api/public/posts/" + id)).hasStatusOk()
                .bodyJson().doesNotHavePath("$.createdBy").extractingPath("$.title").isEqualTo("새 소식");

        assertThat(admin(HttpMethod.POST, "/api/admin/posts/" + id + "/hide", "PUBLISHER", null)).hasStatusOk();
        assertThat(mvc.get().uri("/api/public/posts/" + id)).hasStatus(404);
    }

    @Test
    void scheduledPostStaysHiddenUntilItsTime() {
        long id = createPost("PUBLISHER", "예약");
        String tomorrow = Instant.now().plus(1, ChronoUnit.DAYS).toString();
        assertThat(admin(HttpMethod.POST, "/api/admin/posts/" + id + "/publish", "PUBLISHER",
                "{\"publishAt\":\"" + tomorrow + "\"}")).hasStatusOk();
        assertThat(mvc.get().uri("/api/public/posts/" + id)).hasStatus(404);
        assertThat(mvc.get().uri("/api/public/posts")).bodyJson().extractingPath("$.totalItems").isEqualTo(0);

        jdbc.update("UPDATE post SET published_at = UTC_TIMESTAMP(6) - INTERVAL 1 MINUTE WHERE id = ?", id);
        assertThat(mvc.get().uri("/api/public/posts/" + id)).hasStatusOk();
    }

    @Test
    void listFiltersByCategoryAndKeywordWithPinnedFirst() {
        publish(createPost("PUBLISHER", "고정 100% 할인", "NEWS", true));
        publish(createPost("PUBLISHER", "일반", "NEWS", false));
        publish(createPost("PUBLISHER", "공지", "NOTICE", false));

        assertThat(mvc.get().uri("/api/public/posts?category=NEWS")).bodyJson()
                .extractingPath("$.items[*].title").asArray().containsExactly("고정 100% 할인", "일반");
        assertThat(mvc.get().uri("/api/public/posts").param("keyword", "0%")).bodyJson()
                .extractingPath("$.totalItems").isEqualTo(1);
        assertThat(mvc.get().uri("/api/public/posts").param("keyword", "%")).bodyJson()
                .extractingPath("$.totalItems").isEqualTo(1);
        assertThat(mvc.get().uri("/api/public/posts?category=UNKNOWN")).hasStatus(400);
        assertThat(mvc.get().uri("/api/public/posts?size=1000")).hasStatus(400);
    }

    @Test
    void scriptsAreRemovedFromBody() {
        long id = createPost("AUTHOR", "본문", "NEWS", false,
                "<p onclick='x()'>안녕<script>alert(1)</script></p><a href='javascript:x()'>링크</a>");
        assertThat(admin(HttpMethod.GET, "/api/admin/posts/" + id, "AUTHOR", null)).bodyJson()
                .extractingPath("$.bodyHtml").asString()
                .contains("<p>안녕</p>").doesNotContain("script", "onclick");
    }

    @Test
    void staleEditIsRejected() {
        long id = createPost("AUTHOR", "처음");
        assertThat(admin(HttpMethod.PUT, "/api/admin/posts/" + id, "AUTHOR", post("두 번째", "NEWS", false, "<p>b</p>", 0L)))
                .hasStatusOk().bodyJson().extractingPath("$.version").isEqualTo(1);
        assertThat(admin(HttpMethod.PUT, "/api/admin/posts/" + id, "AUTHOR", post("늦은 저장", "NEWS", false, "<p>b</p>", 0L)))
                .hasStatus(409);
        assertThat(admin(HttpMethod.PUT, "/api/admin/posts/" + id, "AUTHOR", post("버전 없음", "NEWS", false, "<p>b</p>", null)))
                .hasStatus(400);
    }

    @Test
    void authorCannotChangePublishedPost() {
        long id = createPost("AUTHOR", "글");
        publish(id);
        assertThat(admin(HttpMethod.PUT, "/api/admin/posts/" + id, "AUTHOR", post("수정", "NEWS", false, "<p>b</p>", 1L)))
                .hasStatus(403);
        assertThat(admin(HttpMethod.DELETE, "/api/admin/posts/" + id, "AUTHOR", null)).hasStatus(403);
        assertThat(admin(HttpMethod.DELETE, "/api/admin/posts/" + id, "PUBLISHER", null)).hasStatus(204);
    }

    // 데이지에서 가져오기

    @Test
    void daeasyPostsBecomeDrafts() {
        DAEASY_PAGES.clear();
        // 목록에는 같은 글이 한글 주소와 인코딩된 주소로 함께 나온다.
        DAEASY_PAGES.put("/insights", "<a href=\"/insights/2026-12-24-%EA%B8%80\"></a>"
                + "<script>push(\"{\\\"href\\\":\\\"/insights/2026-12-24-글\\\"}\")</script>");
        DAEASY_PAGES.put("/cases", list("/cases/challenge", "/cases/broken"));
        DAEASY_PAGES.put("/insights/2026-12-24-%EA%B8%80", daeasyPage("인사이트 글", "2026-12-24", "<p>본문</p>"));
        DAEASY_PAGES.put("/cases/challenge", daeasyPage("현장 이야기 — 케이브레인컴퍼니(데이지)", "2026-12-07", "<p>본문</p>"));
        DAEASY_PAGES.put("/cases/broken", "<html></html>");
        DAEASY_PAGES.put("/a.css", ".grid{display:grid}");

        assertThat(importDaeasy()).bodyJson().isLenientlyEqualTo("{\"imported\":2,\"failed\":1,\"remaining\":0}");
        assertThat(mvc.get().uri("/api/public/posts")).bodyJson().extractingPath("$.totalItems").isEqualTo(0);

        long story = importedId("STORY");
        publish(story);
        assertThat(mvc.get().uri("/api/public/posts")).bodyJson().isLenientlyEqualTo("""
                {"items":[{"title":"현장 이야기","summary":"요약","thumbnailUrl":"https://cdn.example.com/a.jpg",
                 "sourceUrl":"%s/cases/challenge","publishedAt":"2026-12-06T15:00:00Z"}]}""".formatted(daeasyUrl()));

        assertThat(admin(HttpMethod.DELETE, "/api/admin/posts/" + importedId("INSIGHT"), "AUTHOR", null)).hasStatus(204);
        assertThat(importDaeasy()).bodyJson().isLenientlyEqualTo("{\"imported\":0,\"failed\":1,\"remaining\":0}");
    }

    @Test
    void daeasyPostKeepsItsLayoutAndStylesheet() throws Exception {
        DAEASY_PAGES.clear();
        DAEASY_PAGES.put("/insights", list("/insights/tabs"));
        DAEASY_PAGES.put("/cases", list());
        DAEASY_PAGES.put("/a.css", ":root{--ink:#111}body{color:red}@property --x{syntax:\"*\"}.grid{display:grid}");
        DAEASY_PAGES.put("/insights/tabs", daeasyPage("탭 글", "2026-12-24", """
                <a href="/insights">목록으로</a>
                <header id="top"><h1>제목</h1><p>조회 10</p></header>
                <div class="grid xl:grid-cols-5">
                <button type="button" aria-controls="insight-panel" aria-expanded="false" onclick="x()">1</button>
                <button type="button" aria-controls="insight-panel" aria-expanded="false">2</button></div>
                <button>전체 펼쳐 읽기</button>
                <section id="insight-panel"><article id="one" hidden><img src="/reviews/a.jpg">
                <button disabled>이전</button><button>다음</button></article>
                <article id="two" hidden><button>이전</button><button disabled>다음</button></article></section>
                <div class="flex justify-center"><button aria-label="좋아요">좋아요</button></div>
                <section>뉴스레터<button disabled>확인 중...</button></section>
                <a href="/courses/python">과정 보기</a><script>alert(1)</script>"""));
        assertThat(importDaeasy()).bodyJson().isLenientlyEqualTo("{\"imported\":1,\"failed\":0}");

        long id = importedId("INSIGHT");
        MvcTestResult draft = admin(HttpMethod.GET, "/api/admin/posts/" + id, "AUTHOR", null);
        String html = JsonPath.read(draft.getResponse().getContentAsString(StandardCharsets.UTF_8), "$.bodyHtml");
        assertThat(html)
                .contains("class=\"daeasy-page font-sans text-ink-warm\"", "class=\"grid xl:grid-cols-5\"")
                .contains("aria-expanded=\"false\" data-open=\"one\"", "aria-expanded=\"false\" data-open=\"two\"")
                .contains("<button data-open=\"two\">다음", "<button data-open=\"one\">이전", "data-open-all")
                .contains("<article id=\"one\" hidden", daeasyUrl() + "/reviews/a.jpg", daeasyUrl() + "/courses/python")
                .doesNotContain("목록으로", "조회", "좋아요", "뉴스레터", "script", "onclick");

        // 직원이 고쳐도 구성은 남고 스크립트는 빠진다.
        String edited = "<div class='grid' id='x' onclick='y()'>고침</div><script>alert(1)</script>";
        assertThat(admin(HttpMethod.PUT, "/api/admin/posts/" + id, "AUTHOR", post("고친 제목", "INSIGHT", false, edited, 0L)))
                .hasStatusOk();
        publish(id);
        MvcTestResult published = mvc.get().uri("/api/public/posts/" + id).exchange();
        assertThat(published).bodyJson().isLenientlyEqualTo(
                "{\"title\":\"고친 제목\",\"bodyHtml\":\"<div class=\\\"grid\\\" id=\\\"x\\\">고침</div>\"}");

        String css = JsonPath.read(published.getResponse().getContentAsString(StandardCharsets.UTF_8), "$.stylesheetUrl");
        assertThat(mvc.get().uri(css)).hasContentTypeCompatibleWith("text/css")
                .bodyText().isEqualTo(":root,:host,.daeasy-page{--ink:#111}.daeasy-page{color:red}.grid{display:grid}");
    }

    @Test
    void daeasyImportRunsInBatchesAndNeedsPublisher() {
        DAEASY_PAGES.clear();
        String[] paths = new String[23];
        for (int i = 0; i < paths.length; i++) {
            paths[i] = "/insights/" + i;
            DAEASY_PAGES.put(paths[i], daeasyPage("글 " + i, "2026-12-02T23:00:00+00:00", "<p>본문</p>"));
        }
        DAEASY_PAGES.put("/insights", list(paths));
        DAEASY_PAGES.put("/cases", list());
        DAEASY_PAGES.put("/a.css", ".grid{display:grid}");
        assertThat(importDaeasy()).bodyJson().isLenientlyEqualTo("{\"imported\":20,\"remaining\":3}");
        assertThat(importDaeasy()).bodyJson().isLenientlyEqualTo("{\"imported\":3,\"remaining\":0}");
        assertThat(admin(HttpMethod.POST, "/api/admin/posts/import-daeasy", "AUTHOR", null)).hasStatus(403);
    }

    @Test
    void ordinaryPostNeedsBody() {
        assertThat(admin(HttpMethod.POST, "/api/admin/posts", "AUTHOR", post("빈 글", "NEWS", false, " ", null)))
                .hasStatus(400);
    }

    // 문의

    @Test
    void inquiryIsReceivedHandledAndLogged() {
        assertThat(inquire("10.1.0.1", inquiry(true, ""))).hasStatus(201);
        MvcTestResult list = admin(HttpMethod.GET, "/api/admin/inquiries?status=NEW", "INQUIRY", null);
        assertThat(list).bodyJson().doesNotHavePath("$.items[0].email").doesNotHavePath("$.items[0].name");
        long id = id(list, "$.items[0].id");

        String url = "/api/admin/inquiries/" + id;
        assertThat(admin(HttpMethod.GET, url, "INQUIRY", null)).bodyJson()
                .extractingPath("$.email").isEqualTo("hong@example.com");
        assertThat(admin(HttpMethod.PUT, url, "INQUIRY",
                "{\"status\":\"DONE\",\"assignee\":\"kim\",\"memo\":\"회신함\",\"version\":0}")).hasStatusOk()
                .bodyJson().extractingPath("$.status").isEqualTo("DONE");
        assertThat(admin(HttpMethod.DELETE, url, "INQUIRY", null)).hasStatus(204);

        assertThat(admin(HttpMethod.GET, url + "/access-logs", "INQUIRY", null)).bodyJson()
                .extractingPath("$[*].action").asArray().containsExactly("DELETE", "UPDATE", "VIEW");
    }

    @Test
    void inquiryRequiresConsentAndIgnoresBots() {
        assertThat(inquire("10.1.0.2", inquiry(false, ""))).hasStatus(400)
                .bodyJson().extractingPath("$.errors[0].field").isEqualTo("privacyAgreed");
        assertThat(inquire("10.1.0.2", inquiry(true, "http://spam.example"))).hasStatus(201);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM inquiry", Integer.class)).isZero();
    }

    @Test
    void omittedFlagsAreReadAsFalse() {
        assertThat(admin(HttpMethod.POST, "/api/admin/posts", "AUTHOR",
                "{\"category\":\"NEWS\",\"title\":\"제목\",\"bodyHtml\":\"<p>본문</p>\"}")).hasStatus(201)
                .bodyJson().extractingPath("$.pinned").isEqualTo(false);
        assertThat(inquire("10.1.0.5", "{\"type\":\"ADOPTION\",\"company\":\"c\",\"name\":\"n\","
                + "\"email\":\"a@example.com\",\"message\":\"m\"}")).hasStatus(400)
                .bodyJson().extractingPath("$.errors[0].field").isEqualTo("privacyAgreed");
    }

    @Test
    void repeatedInquiriesFromOneAddressAreLimited() {
        for (int i = 0; i < 3; i++) {
            assertThat(inquire("10.1.0.3", inquiry(true, ""))).hasStatus(201);
        }
        assertThat(inquire("10.1.0.3", inquiry(true, ""))).hasStatus(429);
        assertThat(inquire("10.1.0.4", inquiry(true, ""))).hasStatus(201);
    }

    // 실적, 고객사, 기본 정보

    @Test
    void onlyVisibleReferencesAndClientsArePublic() {
        String reference = """
                {"title":"%s","clientName":"기관","category":"시스템","startYear":2025,"endYear":%s,
                 "featured":true,"visible":%s,"sortOrder":0}""";
        assertThat(admin(HttpMethod.POST, "/api/admin/references", "PUBLISHER", reference.formatted("공개", "null", true)))
                .hasStatus(201);
        assertThat(admin(HttpMethod.POST, "/api/admin/references", "PUBLISHER", reference.formatted("비공개", "2025", false)))
                .hasStatus(201);
        assertThat(admin(HttpMethod.POST, "/api/admin/references", "PUBLISHER", reference.formatted("역순", "2020", true)))
                .hasStatus(400);
        assertThat(mvc.get().uri("/api/public/references?featured=true")).bodyJson()
                .extractingPath("$[*].title").asArray().containsExactly("공개");

        assertThat(admin(HttpMethod.POST, "/api/admin/clients", "PUBLISHER",
                "{\"name\":\"고객\",\"logoUrl\":\"javascript:alert(1)\",\"visible\":true,\"sortOrder\":0}")).hasStatus(400);
        assertThat(admin(HttpMethod.POST, "/api/admin/clients", "PUBLISHER",
                "{\"name\":\"고객\",\"logoUrl\":\"https://cdn.example.com/a.png\",\"visible\":true,\"sortOrder\":0}"))
                .hasStatus(201);
        assertThat(mvc.get().uri("/api/public/clients")).bodyJson()
                .extractingPath("$[*].name").asArray().containsExactly("고객");
    }

    @Test
    void historyAndSiteInfoCanBeEdited() {
        long id = id(admin(HttpMethod.POST, "/api/admin/histories", "PUBLISHER",
                "{\"year\":2024,\"month\":3,\"content\":\"설립\",\"sortOrder\":0}"), "$.id");
        assertThat(admin(HttpMethod.PUT, "/api/admin/histories/" + id, "PUBLISHER",
                "{\"year\":2023,\"content\":\"창립\",\"sortOrder\":0}")).hasStatusOk();
        assertThat(mvc.get().uri("/api/public/histories")).bodyJson().extractingPath("$[0].year").isEqualTo(2023);

        assertThat(admin(HttpMethod.PUT, "/api/admin/site-info", "PUBLISHER", "{\"phone\":\"02-0000-0000\"}"))
                .hasStatusOk();
        assertThat(mvc.get().uri("/api/public/site-info")).bodyJson()
                .extractingPath("$.phone").isEqualTo("02-0000-0000");
    }

    @Test
    void currentPolicyIsTheLatestInEffect() {
        String policy = "{\"type\":\"PRIVACY\",\"bodyHtml\":\"<p>%s</p>\",\"effectiveDate\":\"%s\"}";
        assertThat(mvc.get().uri("/api/public/policies/PRIVACY")).hasStatus(404);
        for (String[] p : new String[][] {{"이전", "2020-01-01"}, {"현재", "2021-01-01"}, {"미래", "2999-01-01"}}) {
            assertThat(admin(HttpMethod.POST, "/api/admin/policies", "PUBLISHER", policy.formatted(p[0], p[1])))
                    .hasStatus(201);
        }
        assertThat(mvc.get().uri("/api/public/policies/PRIVACY")).bodyJson()
                .extractingPath("$.bodyHtml").isEqualTo("<p>현재</p>");
        assertThat(admin(HttpMethod.POST, "/api/admin/policies", "PUBLISHER", policy.formatted("중복", "2021-01-01")))
                .hasStatus(409);
    }

    // 도우미

    private static HttpServer startDaeasy() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/", exchange -> {
                String page = DAEASY_PAGES.get(exchange.getRequestURI().getRawPath());
                byte[] body = (page == null ? "" : page).getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "text/html; charset=utf-8");
                exchange.sendResponseHeaders(page == null ? 404 : 200, body.length == 0 ? -1 : body.length);
                exchange.getResponseBody().write(body);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String daeasyUrl() {
        return "http://localhost:" + DAEASY.getAddress().getPort();
    }

    private static String list(String... paths) {
        StringBuilder html = new StringBuilder("<main></main>");
        for (String path : paths) {
            html.append("<a href=\"").append(path).append("\"></a>");
        }
        return html.toString();
    }

    private static String daeasyPage(String title, String date, String article) {
        return """
                <html class="h-full font-sans"><head>
                <link rel="stylesheet" href="/a.css"/>
                <meta property="og:description" content="요약"/>
                <meta property="og:image" content="https://cdn.example.com/a.jpg"/>
                <script type="application/ld+json">{"@type":"BreadcrumbList"}</script>
                <script type="application/ld+json">{"@type":"Article","headline":"%s","datePublished":"%s"}</script>
                </head><body class="min-h-full text-ink-warm"><article>%s</article></body></html>"""
                .formatted(title, date, article);
    }

    private long importedId(String category) {
        return id(admin(HttpMethod.GET, "/api/admin/posts?category=" + category, "AUTHOR", null), "$.items[0].id");
    }

    private MvcTestResult importDaeasy() {
        return admin(HttpMethod.POST, "/api/admin/posts/import-daeasy", "PUBLISHER", null);
    }

    private MvcTestResult admin(HttpMethod method, String uri, String roles, String json) {
        var request = mvc.method(method).uri(uri)
                .header("X-Api-Key", KEY).header("X-Actor-Id", "kim").header("X-Actor-Roles", roles);
        if (json != null) {
            request = request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return request.exchange();
    }

    private MvcTestResult inquire(String ip, String json) {
        return mvc.post().uri("/api/public/inquiries").contentType(MediaType.APPLICATION_JSON).content(json)
                .with(request -> {
                    request.setRemoteAddr(ip);
                    return request;
                }).exchange();
    }

    private static String inquiry(boolean agreed, String website) {
        return """
                {"type":"ADOPTION","company":"테스트 회사","name":"홍길동","email":"hong@example.com",
                 "phone":"010-0000-0000","message":"문의합니다","privacyAgreed":%s,"website":"%s"}"""
                .formatted(agreed, website);
    }

    private long createPost(String role, String title) {
        return createPost(role, title, "NEWS", false);
    }

    private long createPost(String role, String title, String category, boolean pinned) {
        return createPost(role, title, category, pinned, "<p>본문</p>");
    }

    private long createPost(String role, String title, String category, boolean pinned, String body) {
        MvcTestResult result = admin(HttpMethod.POST, "/api/admin/posts", role, post(title, category, pinned, body, null));
        assertThat(result).hasStatus(201);
        return id(result, "$.id");
    }

    private void publish(long id) {
        assertThat(admin(HttpMethod.POST, "/api/admin/posts/" + id + "/publish", "PUBLISHER", null)).hasStatusOk();
    }

    private static String post(String title, String category, boolean pinned, String body, Long version) {
        return """
                {"category":"%s","title":"%s","bodyHtml":"%s","pinned":%s,"version":%s}"""
                .formatted(category, title, body, pinned, version);
    }

    private static long id(MvcTestResult result, String path) {
        try {
            return ((Number) JsonPath.read(result.getResponse().getContentAsString(), path)).longValue();
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }
}
