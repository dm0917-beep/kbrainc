package com.kbrainc.homepage.post;

import java.time.Instant;

/**
 * 데이지에서 읽은 글.
 *
 * @param html 페이지 구성과 클래스를 유지한 본문
 * @param css html에 적용할 CSS
 */
record DaeasyArticle(String url, PostCategory category, String title, String summary, String imageUrl,
                     Instant publishedAt, String html, String css) {
}
