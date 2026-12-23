package com.kbrainc.homepage.content;

import com.kbrainc.homepage.common.Errors;
import java.time.LocalDate;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public")
class PublicContentController {

    record ReferenceView(Long id, String title, String clientName, String category, Integer startYear,
                         Integer endYear, String imageUrl) {
    }

    record ClientView(Long id, String name, String logoUrl) {
    }

    record PolicyView(PolicyType type, String bodyHtml, LocalDate effectiveDate) {
    }

    private final ContentService content;
    private final PolicyService policies;

    PublicContentController(ContentService content, PolicyService policies) {
        this.content = content;
        this.policies = policies;
    }

    @GetMapping("/references")
    List<ReferenceView> references(@RequestParam(required = false) Boolean featured,
            @RequestParam(required = false) String category) {
        return content.publicReferences(featured, category).stream()
                .map(r -> new ReferenceView(r.getId(), r.getTitle(), r.getClientName(), r.getCategory(),
                        r.getStartYear(), r.getEndYear(), r.getImageUrl()))
                .toList();
    }

    @GetMapping("/clients")
    List<ClientView> clients() {
        return content.publicClients().stream()
                .map(c -> new ClientView(c.getId(), c.getName(), c.getLogoUrl()))
                .toList();
    }

    @GetMapping("/histories")
    List<CompanyHistory> histories() {
        return content.histories();
    }

    @GetMapping("/site-info")
    SiteInfo.Values siteInfo() {
        return content.siteInfo();
    }

    @GetMapping("/policies/{type}")
    PolicyView policy(@PathVariable PolicyType type) {
        return policies.findCurrent(type)
                .map(p -> new PolicyView(p.getType(), p.getBodyHtml(), p.getEffectiveDate()))
                .orElseThrow(Errors::notFound);
    }
}
