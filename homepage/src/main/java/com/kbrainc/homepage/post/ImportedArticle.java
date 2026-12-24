package com.kbrainc.homepage.post;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Transient;
import java.time.Instant;
import org.springframework.data.domain.Persistable;

/** 한 번이라도 가져온 외부 글의 주소. */
@Entity
public class ImportedArticle implements Persistable<String> {

    @Id
    private String sourceUrl;

    private Instant importedAt;

    // 직접 정한 ID라서, 새 행임을 알려야 이미 있는 주소를 덮어쓰지 않고 중복 오류가 난다.
    @Transient
    private boolean isNew = true;

    protected ImportedArticle() {
    }

    ImportedArticle(String sourceUrl, Instant importedAt) {
        this.sourceUrl = sourceUrl;
        this.importedAt = importedAt;
    }

    @Override
    public String getId() {
        return sourceUrl;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }

    @PostLoad
    @PostPersist
    void markStored() {
        isNew = false;
    }
}
