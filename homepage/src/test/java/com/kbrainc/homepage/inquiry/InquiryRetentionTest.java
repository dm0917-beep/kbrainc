package com.kbrainc.homepage.inquiry;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mariadb.MariaDBContainer;

@SpringBootTest(properties = {
        "homepage.admin.api-key=test-only-key-0123456789-0123456789",
        "homepage.inquiry.retention-days=30"
})
@Testcontainers
class InquiryRetentionTest {

    @Container
    @ServiceConnection
    static final MariaDBContainer DB = new MariaDBContainer("mariadb:11.4");

    @Autowired
    InquiryService inquiries;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void deletesOnlyInquiriesPastRetention() {
        insertReceivedDaysAgo("지난 문의", 31);
        insertReceivedDaysAgo("최근 문의", 29);

        inquiries.deleteExpired();

        assertThat(jdbc.queryForList("SELECT company FROM inquiry", String.class)).containsExactly("최근 문의");
    }

    private void insertReceivedDaysAgo(String company, int days) {
        jdbc.update("""
                INSERT INTO inquiry (type, company, name, email, message, consent_at, status, created_at, updated_at, version)
                VALUES ('ADOPTION', ?, '홍길동', 'hong@example.com', '문의', UTC_TIMESTAMP(6), 'NEW',
                        UTC_TIMESTAMP(6) - INTERVAL ? DAY, UTC_TIMESTAMP(6), 0)""", company, days);
    }
}
