package com.kbrainc.homepage.post;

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
public class Post {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private PostCategory category;

    private String title;
    private String summary;

    @Column(columnDefinition = "MEDIUMTEXT")
    private String bodyHtml;

    private String thumbnailUrl;
    private String sourceUrl;

    @JdbcTypeCode(SqlTypes.CHAR)
    private String stylesheetId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private PostStatus status;

    private boolean pinned;
    private Instant publishedAt;
    private String createdBy;
    private String updatedBy;
    private Instant createdAt;
    private Instant updatedAt;

    @Version
    private long version;

    protected Post() {
    }

    static Post draft(PostContent content, String actor, Instant now) {
        Post post = new Post();
        post.status = PostStatus.DRAFT;
        post.createdBy = actor;
        post.createdAt = now;
        post.edit(content, actor, now);
        return post;
    }

    /** 게시일은 원문 날짜로 미리 넣어 두고, 게시할 때 그대로 쓴다. */
    static Post imported(DaeasyArticle article, String stylesheetId, String actor, Instant now) {
        Post post = draft(new PostContent(article.category(), article.title(), article.summary(), article.html(),
                article.imageUrl(), false, null), actor, now);
        post.sourceUrl = article.url();
        post.stylesheetId = stylesheetId;
        post.publishedAt = article.publishedAt();
        return post;
    }

    void edit(PostContent content, String actor, Instant now) {
        category = content.category();
        title = content.title();
        summary = content.summary();
        bodyHtml = content.bodyHtml();
        thumbnailUrl = content.thumbnailUrl();
        pinned = content.pinned();
        touch(actor, now);
    }

    void publish(Instant at, String actor, Instant now) {
        status = PostStatus.PUBLISHED;
        publishedAt = at;
        touch(actor, now);
    }

    void hide(String actor, Instant now) {
        status = PostStatus.HIDDEN;
        touch(actor, now);
    }

    private void touch(String actor, Instant now) {
        updatedBy = actor;
        updatedAt = now;
    }

    boolean isImported() {
        return sourceUrl != null;
    }

    boolean isDraft() {
        return status == PostStatus.DRAFT;
    }

    public Long getId() {
        return id;
    }

    public PostCategory getCategory() {
        return category;
    }

    public String getTitle() {
        return title;
    }

    public String getSummary() {
        return summary;
    }

    public String getBodyHtml() {
        return bodyHtml;
    }

    public String getThumbnailUrl() {
        return thumbnailUrl;
    }

    public String getSourceUrl() {
        return sourceUrl;
    }

    public String getStylesheetId() {
        return stylesheetId;
    }

    public PostStatus getStatus() {
        return status;
    }

    public boolean isPinned() {
        return pinned;
    }

    public Instant getPublishedAt() {
        return publishedAt;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public String getUpdatedBy() {
        return updatedBy;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public long getVersion() {
        return version;
    }
}
