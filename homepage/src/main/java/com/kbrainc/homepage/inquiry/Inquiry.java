package com.kbrainc.homepage.inquiry;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Version;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
public class Inquiry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private InquiryType type;

    private String company;
    private String name;
    private String email;
    private String phone;

    @Column(columnDefinition = "TEXT")
    private String message;

    private Long policyId;
    private Instant consentAt;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private InquiryStatus status;

    private String assignee;
    private String memo;
    private Instant createdAt;
    private Instant updatedAt;

    @Version
    private long version;

    protected Inquiry() {
    }

    static Inquiry receive(InquiryForm form, Long policyId, Instant now) {
        Inquiry inquiry = new Inquiry();
        inquiry.type = form.type();
        inquiry.company = form.company().trim();
        inquiry.name = form.name().trim();
        inquiry.email = form.email().trim();
        inquiry.phone = form.phone();
        inquiry.message = form.message();
        inquiry.policyId = policyId;
        inquiry.consentAt = now;
        inquiry.status = InquiryStatus.NEW;
        inquiry.createdAt = now;
        inquiry.updatedAt = now;
        return inquiry;
    }

    void handle(InquiryStatus status, String assignee, String memo, Instant now) {
        this.status = status;
        this.assignee = assignee;
        this.memo = memo;
        this.updatedAt = now;
    }

    public Long getId() {
        return id;
    }

    public InquiryType getType() {
        return type;
    }

    public String getCompany() {
        return company;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public String getMessage() {
        return message;
    }

    public Long getPolicyId() {
        return policyId;
    }

    public Instant getConsentAt() {
        return consentAt;
    }

    public InquiryStatus getStatus() {
        return status;
    }

    public String getAssignee() {
        return assignee;
    }

    public String getMemo() {
        return memo;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public long getVersion() {
        return version;
    }
}
