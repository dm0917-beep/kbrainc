package com.kbrainc.homepage.post;

import com.kbrainc.homepage.common.PageResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/posts")
class AdminPostController {

    record PublishRequest(Instant publishAt) {
    }

    private final PostService posts;
    private final DaeasyImporter daeasyImporter;

    AdminPostController(PostService posts, DaeasyImporter daeasyImporter) {
        this.posts = posts;
        this.daeasyImporter = daeasyImporter;
    }

    @GetMapping
    PageResponse<PostRepository.Summary> list(@RequestParam(required = false) PostCategory category,
            @RequestParam(required = false) PostStatus status,
            @RequestParam(required = false) @Size(max = 100) String keyword,
            @RequestParam(defaultValue = "0") @Min(0) @Max(100_000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return PageResponse.of(posts.listForAdmin(category, status, keyword, page, size));
    }

    @GetMapping("/{id}")
    Post get(@PathVariable Long id) {
        return posts.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Post create(@Valid @RequestBody PostContent content, Authentication actor) {
        return posts.create(content, actor.getName());
    }

    @PutMapping("/{id}")
    Post update(@PathVariable Long id, @Valid @RequestBody PostContent content, Authentication actor) {
        return posts.update(id, content, actor.getName(), isPublisher(actor));
    }

    @PostMapping("/{id}/publish")
    Post publish(@PathVariable Long id, @RequestBody(required = false) PublishRequest request, Authentication actor) {
        return posts.publish(id, request == null ? null : request.publishAt(), actor.getName());
    }

    @PostMapping("/import-daeasy")
    DaeasyImporter.Result importDaeasy(Authentication actor) {
        return daeasyImporter.importNew(actor.getName());
    }

    @PostMapping("/{id}/hide")
    Post hide(@PathVariable Long id, Authentication actor) {
        return posts.hide(id, actor.getName());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable Long id, Authentication actor) {
        posts.delete(id, isPublisher(actor));
    }

    private static boolean isPublisher(Authentication actor) {
        return actor.getAuthorities().stream().anyMatch(a -> "ROLE_PUBLISHER".equals(a.getAuthority()));
    }
}
