package com.kbrainc.homepage.post;

import com.kbrainc.homepage.common.PageResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public/posts")
class PublicPostController {

    /** 작성자 ID 같은 내부 정보는 내보내지 않는다. */
    record Item(Long id, PostCategory category, String title, String summary, String thumbnailUrl,
                boolean pinned, Instant publishedAt) {

        static Item of(PostRepository.Summary post) {
            return new Item(post.id(), post.category(), post.title(), post.summary(), post.thumbnailUrl(),
                    post.pinned(), post.publishedAt());
        }
    }

    record Detail(Long id, PostCategory category, String title, String summary, String bodyHtml,
                  String thumbnailUrl, Instant publishedAt) {

        static Detail of(Post post) {
            return new Detail(post.getId(), post.getCategory(), post.getTitle(), post.getSummary(),
                    post.getBodyHtml(), post.getThumbnailUrl(), post.getPublishedAt());
        }
    }

    private final PostService posts;

    PublicPostController(PostService posts) {
        this.posts = posts;
    }

    @GetMapping
    PageResponse<Item> list(@RequestParam(required = false) PostCategory category,
            @RequestParam(required = false) @Size(max = 100) String keyword,
            @RequestParam(defaultValue = "0") @Min(0) @Max(100_000) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(50) int size) {
        return PageResponse.of(posts.listPublic(category, keyword, page, size).map(Item::of));
    }

    @GetMapping("/{id}")
    Detail get(@PathVariable Long id) {
        return Detail.of(posts.getPublic(id));
    }
}
