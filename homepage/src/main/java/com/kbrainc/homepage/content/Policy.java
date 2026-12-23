package com.kbrainc.homepage.content;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.Instant;
import java.time.LocalDate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 지난 버전도 보여줘야 하므로 수정하지 않고 새 시행일로 추가한다. */
@Entity
public class Policy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private PolicyType type;

    @Column(columnDefinition = "MEDIUMTEXT")
    private String bodyHtml;

    private LocalDate effectiveDate;
    private String createdBy;
    private Instant createdAt;

    protected Policy() {
    }

    Policy(PolicyType type, String bodyHtml, LocalDate effectiveDate, String createdBy, Instant createdAt) {
        this.type = type;
        this.bodyHtml = bodyHtml;
        this.effectiveDate = effectiveDate;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public PolicyType getType() {
        return type;
    }

    public String getBodyHtml() {
        return bodyHtml;
    }

    public LocalDate getEffectiveDate() {
        return effectiveDate;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
