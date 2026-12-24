package com.kbrainc.homepage.post;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface PostRepository extends JpaRepository<Post, Long> {

    /** 목록에는 본문이 필요 없으므로 읽지 않는다. */
    record Summary(Long id, PostCategory category, String title, String summary, String thumbnailUrl,
                   String sourceUrl, PostStatus status, boolean pinned, Instant publishedAt, String updatedBy, Instant updatedAt) {
    }

    @Query("""
            select new com.kbrainc.homepage.post.PostRepository$Summary(p.id, p.category, p.title, p.summary,
                p.thumbnailUrl, p.sourceUrl, p.status, p.pinned, p.publishedAt, p.updatedBy, p.updatedAt)
            from Post p
            where p.status = com.kbrainc.homepage.post.PostStatus.PUBLISHED and p.publishedAt <= :now
              and (:category is null or p.category = :category)
              and (:keyword is null or locate(:keyword, p.title) > 0 or locate(:keyword, p.summary) > 0)
            order by p.pinned desc, p.publishedAt desc, p.id desc
            """)
    Page<Summary> findPublic(PostCategory category, String keyword, Instant now, Pageable pageable);

    @Query("""
            select p from Post p
            where p.id = :id and p.status = com.kbrainc.homepage.post.PostStatus.PUBLISHED and p.publishedAt <= :now
            """)
    Optional<Post> findPublicById(Long id, Instant now);

    @Query("""
            select new com.kbrainc.homepage.post.PostRepository$Summary(p.id, p.category, p.title, p.summary,
                p.thumbnailUrl, p.sourceUrl, p.status, p.pinned, p.publishedAt, p.updatedBy, p.updatedAt)
            from Post p
            where (:category is null or p.category = :category)
              and (:status is null or p.status = :status)
              and (:keyword is null or locate(:keyword, p.title) > 0)
            order by p.updatedAt desc, p.id desc
            """)
    Page<Summary> findForAdmin(PostCategory category, PostStatus status, String keyword, Pageable pageable);
}
