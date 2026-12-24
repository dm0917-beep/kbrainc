package com.kbrainc.homepage.post;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 가져온 글에 적용할 CSS. 같은 내용은 한 번만 저장한다. */
@Entity
public class ImportedStylesheet {

    @Id
    @JdbcTypeCode(SqlTypes.CHAR)
    private String id;

    @Column(columnDefinition = "MEDIUMTEXT")
    private String content;

    private Instant createdAt;

    protected ImportedStylesheet() {
    }

    ImportedStylesheet(String id, String content, Instant createdAt) {
        this.id = id;
        this.content = content;
        this.createdAt = createdAt;
    }

    public String getContent() {
        return content;
    }
}
