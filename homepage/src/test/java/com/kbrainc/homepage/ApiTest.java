package com.kbrainc.homepage;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.io.UnsupportedEncodingException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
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

    @Autowired
    MockMvcTester mvc;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void clean() {
        for (String table : new String[] {"post", "inquiry", "inquiry_access_log", "project_reference", "client",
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
