package com.kbrainc.homepage.post;

import com.kbrainc.homepage.common.Errors;
import java.time.Clock;
import java.time.Instant;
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
    private final Clock clock;

    PostService(PostRepository posts, Clock clock) {
        this.posts = posts;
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
        post.edit(content.sanitized(), actor, clock.instant());
        return posts.saveAndFlush(post);
    }

    /** publishAt이 없으면 지금 게시하고, 미래 시각이면 그때부터 공개한다. */
    Post publish(Long id, Instant publishAt, String actor) {
        Post post = get(id);
        Instant now = clock.instant();
        post.publish(publishAt == null ? now : publishAt, actor, now);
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

    private static void requireDraftUnlessPublisher(Post post, boolean publisher) {
        if (!publisher && !post.isDraft()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "게시한 글은 게시 권한이 있어야 바꿀 수 있습니다.");
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
