package com.kbrainc.homepage.post;

import com.kbrainc.homepage.common.Errors;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.HexFormat;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
class PostService {

    private final PostRepository posts;
    private final ImportedArticleRepository importedArticles;
    private final ImportedStylesheetRepository stylesheets;
    private final Clock clock;

    PostService(PostRepository posts, ImportedArticleRepository importedArticles,
            ImportedStylesheetRepository stylesheets, Clock clock) {
        this.posts = posts;
        this.importedArticles = importedArticles;
        this.stylesheets = stylesheets;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    Page<PostRepository.Summary> listPublic(PostCategory category, String keyword, int page, int size) {
        return posts.findPublic(category, blankToNull(keyword), clock.instant(), PageRequest.of(page, size));
    }

    @Transactional(readOnly = true)
    Post getPublic(Long id) {
        return posts.findPublicById(id, clock.instant()).orElseThrow(Errors::notFound);
    }

    @Transactional(readOnly = true)
    Page<PostRepository.Summary> listForAdmin(PostCategory category, PostStatus status, String keyword,
            int page, int size) {
        return posts.findForAdmin(category, status, blankToNull(keyword), PageRequest.of(page, size));
    }

    @Transactional(readOnly = true)
    Post get(Long id) {
        return posts.findById(id).orElseThrow(Errors::notFound);
    }

    void createImported(DaeasyArticle article, String actor) {
        Instant now = clock.instant();
        importedArticles.saveAndFlush(new ImportedArticle(article.url(), now));
        posts.save(Post.imported(article, storeStylesheet(article.css(), now), actor, now));
    }

    @Transactional(readOnly = true)
    String getStylesheet(String id) {
        return stylesheets.findById(id).orElseThrow(Errors::notFound).getContent();
    }

    Post create(PostContent content, String actor) {
        return posts.save(Post.draft(content.sanitized(), actor, clock.instant()));
    }

    Post update(Long id, PostContent content, String actor, boolean publisher) {
        Post post = get(id);
        requireDraftUnlessPublisher(post, publisher);
        if (content.version() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "수정할 글의 version이 필요합니다.");
        }
        Errors.requireSameVersion(content.version(), post.getVersion(), Post.class, id);
        post.edit(post.isImported() ? content.sanitizedKeepingLayout() : content.sanitized(), actor, clock.instant());
        return posts.saveAndFlush(post);
    }

    /** publishAt이 없으면 지금(가져온 글은 원문 날짜로) 게시하고, 미래 시각이면 그때부터 공개한다. */
    Post publish(Long id, Instant publishAt, String actor) {
        Post post = get(id);
        Instant now = clock.instant();
        Instant defaultTime = post.isImported() ? post.getPublishedAt() : now;
        post.publish(publishAt == null ? defaultTime : publishAt, actor, now);
        return posts.saveAndFlush(post);
    }

    Post hide(Long id, String actor) {
        Post post = get(id);
        if (post.isDraft()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "게시한 글만 내릴 수 있습니다.");
        }
        post.hide(actor, clock.instant());
        return posts.saveAndFlush(post);
    }

    void delete(Long id, boolean publisher) {
        Post post = get(id);
        requireDraftUnlessPublisher(post, publisher);
        posts.delete(post);
    }

    private String storeStylesheet(String css, Instant now) {
        String id = sha256(css);
        if (!stylesheets.existsById(id)) {
            stylesheets.saveAndFlush(new ImportedStylesheet(id, css, now));
        }
        return id;
    }

    private static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void requireDraftUnlessPublisher(Post post, boolean publisher) {
        if (!publisher && !post.isDraft()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "게시한 글은 게시 권한이 있어야 바꿀 수 있습니다.");
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
