package com.kbrainc.homepage.inquiry;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 누가 언제 개인정보를 열람하거나 바꿨는지 남긴다. */
@Entity
public class InquiryAccessLog {

    public enum Action {
        VIEW, UPDATE, DELETE
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long inquiryId;
    private String actor;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private Action action;

    private Instant createdAt;

    protected InquiryAccessLog() {
    }

    InquiryAccessLog(Long inquiryId, String actor, Action action, Instant createdAt) {
        this.inquiryId = inquiryId;
        this.actor = actor;
        this.action = action;
        this.createdAt = createdAt;
    }

    public String getActor() {
        return actor;
    }

    public Action getAction() {
        return action;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
