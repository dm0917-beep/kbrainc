package com.kbrainc.homepage.common;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.safety.Safelist;

/** 편집기에서 온 HTML 중 허용한 태그만 남긴다. 스크립트와 이벤트 속성은 제거된다. */
public final class HtmlSanitizer {

    private static final Safelist ALLOWED = Safelist.relaxed()
            .addTags("hr", "s", "figure", "figcaption")
            .addEnforcedAttribute("a", "rel", "noopener noreferrer");

    private static final Document.OutputSettings OUTPUT = new Document.OutputSettings().prettyPrint(false);

    private HtmlSanitizer() {
    }

    public static String clean(String html) {
        return Jsoup.clean(html, "", ALLOWED, OUTPUT);
    }
}
