package com.kbrainc.homepage.post;

import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.safety.Safelist;

/**
 * 데이지 글의 HTML 구조와 CSS를 홈페이지에서 쓸 수 있게 바꾼다.
 *
 * <p>결과는 Shadow DOM 안에 넣는다. 그래야 데이지 CSS가 홈페이지의 다른 부분에 영향을 주지 않는다.
 * 글을 여닫는 동작은 static/assets/imported-article.js가 data-open 속성을 보고 처리한다.
 */
final class DaeasyMarkup {

    private static final String ROOT_CLASS = "daeasy-page";

    private static final Safelist LAYOUT = Safelist.relaxed()
            .addTags("article", "aside", "button", "figcaption", "figure", "header", "hr", "s", "section", "time")
            .addAttributes(":all", "class", "id", "hidden", "aria-hidden", "aria-label", "aria-live", "aria-expanded",
                    "aria-controls")
            .addAttributes("a", "target")
            .addAttributes("button", "type", "disabled", "data-open", "data-open-all")
            .addAttributes("img", "loading")
            .addAttributes("time", "datetime")
            .addProtocols("a", "href", "#")
            .addEnforcedAttribute("a", "rel", "noopener noreferrer");

    private static final Document.OutputSettings OUTPUT = new Document.OutputSettings().prettyPrint(false);

    // Shadow DOM 안에서는 동작하지 않거나(@font-face, @property) 가리키는 대상이 없는(:root, body) 규칙을 바꾼다.
    // 글꼴 변수가 바깥 상자에 정의되므로, 그 변수를 쓰는 :root 규칙은 바깥 상자에도 적용한다.
    private static final Pattern FONT_FACE = Pattern.compile("@font-face\\s*\\{[^}]*}");
    private static final Pattern PROPERTY = Pattern.compile("@property\\s+[\\w-]+\\s*\\{[^}]*}");
    private static final Pattern ROOT = Pattern.compile("(?<=^|[{};])\\s*:root\\s*(?:,\\s*:host\\s*)?\\{");
    private static final Pattern BODY = Pattern.compile("(?<=^|[{};])\\s*body\\s*\\{");
    // Tailwind가 @property를 모르는 브라우저를 위해 넣어 둔 기본값을 항상 쓰게 한다.
    private static final Pattern PROPERTY_FALLBACK = Pattern.compile("(@layer properties\\s*\\{)\\s*@supports[^{]*\\{");

    private DaeasyMarkup() {
    }

    /** 허용한 태그와 속성만 남긴다. 클래스와 구조는 유지된다. */
    static String sanitize(String html) {
        return Jsoup.clean(html, "", LAYOUT, OUTPUT);
    }

    static String extractArticle(Document page) {
        Element article = page.selectFirst("article");
        if (article == null) {
            throw new IllegalStateException("본문이 없습니다.");
        }
        removeSiteOnlyParts(article);
        connectPanels(article);
        makeUrlsAbsolute(article);

        // 글꼴과 기본 글자색은 html과 body의 클래스로 정해져 있어 바깥 상자에 옮긴다.
        String classes = Stream.of(page.selectFirst("html"), page.body())
                .flatMap(e -> e.classNames().stream())
                .filter(name -> !name.isBlank() && !name.endsWith("h-full"))
                .collect(Collectors.joining(" "));
        Element root = page.body().appendElement("div").attr("class", (ROOT_CLASS + " " + classes).trim());
        root.appendChild(article);
        // 기본 설정은 태그 사이에 줄바꿈을 넣어 글자 간격이 달라진다.
        page.outputSettings(OUTPUT);
        return sanitize(root.outerHtml());
    }

    static String adaptCss(String css) {
        String result = FONT_FACE.matcher(css).replaceAll("");
        result = PROPERTY.matcher(result).replaceAll("");
        result = PROPERTY_FALLBACK.matcher(result).replaceAll("$1@supports (color:red){");
        result = ROOT.matcher(result).replaceAll(":root,:host,." + ROOT_CLASS + "{");
        return BODY.matcher(result).replaceAll("." + ROOT_CLASS + "{");
    }

    /** 홈페이지에서 쓸 수 없는 목록 링크, 조회 수, 좋아요, 뉴스레터 신청을 뺀다. */
    private static void removeSiteOnlyParts(Element article) {
        article.select("script, style").remove();
        article.select("> a:first-child").remove();
        article.select("#top > p").stream()
                .filter(p -> p.text().startsWith("조회"))
                .forEach(Element::remove);
        for (Element like : article.select("button[aria-label=좋아요]")) {
            Element box = like.closest("div.justify-center");
            (box == null ? like : box).remove();
        }
        article.select("section:not(:has(article))").stream()
                .filter(section -> section.selectFirst("button") != null)
                .forEach(Element::remove);
    }

    /** React가 처리하던 버튼에, 어떤 글을 여는지 적어 둔다. */
    private static void connectPanels(Element article) {
        List<Element> panels = article.select("article[id][hidden]");
        List<Element> cards = article.select("button[aria-controls]");
        for (int i = 0; i < Math.min(cards.size(), panels.size()); i++) {
            cards.get(i).attr("data-open", panels.get(i).id());
        }
        for (int i = 0; i < panels.size(); i++) {
            List<Element> moves = panels.get(i).select("button");
            if (moves.size() == 2) {
                if (i > 0) {
                    moves.get(0).attr("data-open", panels.get(i - 1).id());
                }
                if (i < panels.size() - 1) {
                    moves.get(1).attr("data-open", panels.get(i + 1).id());
                }
            }
        }
        article.select("button").stream()
                .filter(button -> button.text().equals("전체 펼쳐 읽기"))
                .forEach(button -> button.attr("data-open-all", ""));
        // 연결하지 못한 버튼은 눌러도 반응이 없으므로 뺀다. 자리 배치용으로 숨겨진 버튼은 둔다.
        article.select("button:not([data-open]):not([data-open-all]):not([disabled])").remove();
    }

    private static void makeUrlsAbsolute(Element article) {
        for (Element link : article.select("a[href]")) {
            if (!link.attr("href").startsWith("#")) {
                link.attr("href", link.absUrl("href"));
            }
        }
        for (Element image : article.select("img[src]")) {
            image.attr("src", image.absUrl("src"));
        }
    }
}
