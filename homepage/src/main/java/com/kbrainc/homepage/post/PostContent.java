package com.kbrainc.homepage.post;

import com.kbrainc.homepage.common.HtmlSanitizer;
import com.kbrainc.homepage.common.HttpUrl;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 직원이 편집하는 값. version은 수정할 때만 필요하다. */
public record PostContent(
        @NotNull PostCategory category,
        @NotBlank @Size(max = 200) String title,
        @Size(max = 500) String summary,
        @NotBlank @Size(max = 500_000) String bodyHtml,
        @HttpUrl String thumbnailUrl,
        boolean pinned,
        Long version) {

    PostContent sanitized() {
        return withBody(HtmlSanitizer.clean(bodyHtml));
    }

    /** 가져온 글은 페이지 구성을 이루는 태그와 클래스를 남긴다. */
    PostContent sanitizedKeepingLayout() {
        return withBody(DaeasyMarkup.sanitize(bodyHtml));
    }

    private PostContent withBody(String html) {
        return new PostContent(category, title, summary, html, thumbnailUrl, pinned, version);
    }
}
