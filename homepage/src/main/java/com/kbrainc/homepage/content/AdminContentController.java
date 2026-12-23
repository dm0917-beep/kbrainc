package com.kbrainc.homepage.content;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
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
@RequestMapping("/api/admin")
class AdminContentController {

    record PolicyRequest(@NotNull PolicyType type, @NotBlank @Size(max = 500_000) String bodyHtml,
                         @NotNull LocalDate effectiveDate) {
    }

    private final ContentService content;
    private final PolicyService policies;

    AdminContentController(ContentService content, PolicyService policies) {
        this.content = content;
        this.policies = policies;
    }

    @GetMapping("/references")
    List<ProjectReference> references() {
        return content.references();
    }

    @PostMapping("/references")
    @ResponseStatus(HttpStatus.CREATED)
    ProjectReference addReference(@Valid @RequestBody ProjectReference.Input input) {
        return content.addReference(input);
    }

    @PutMapping("/references/{id}")
    ProjectReference updateReference(@PathVariable Long id, @Valid @RequestBody ProjectReference.Input input) {
        return content.updateReference(id, input);
    }

    @DeleteMapping("/references/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteReference(@PathVariable Long id) {
        content.deleteReference(id);
    }

    @GetMapping("/clients")
    List<Client> clients() {
        return content.clients();
    }

    @PostMapping("/clients")
    @ResponseStatus(HttpStatus.CREATED)
    Client addClient(@Valid @RequestBody Client.Input input) {
        return content.addClient(input);
    }

    @PutMapping("/clients/{id}")
    Client updateClient(@PathVariable Long id, @Valid @RequestBody Client.Input input) {
        return content.updateClient(id, input);
    }

    @DeleteMapping("/clients/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteClient(@PathVariable Long id) {
        content.deleteClient(id);
    }

    @GetMapping("/histories")
    List<CompanyHistory> histories() {
        return content.histories();
    }

    @PostMapping("/histories")
    @ResponseStatus(HttpStatus.CREATED)
    CompanyHistory addHistory(@Valid @RequestBody CompanyHistory.Input input) {
        return content.addHistory(input);
    }

    @PutMapping("/histories/{id}")
    CompanyHistory updateHistory(@PathVariable Long id, @Valid @RequestBody CompanyHistory.Input input) {
        return content.updateHistory(id, input);
    }

    @DeleteMapping("/histories/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteHistory(@PathVariable Long id) {
        content.deleteHistory(id);
    }

    @GetMapping("/site-info")
    SiteInfo.Values siteInfo() {
        return content.siteInfo();
    }

    @PutMapping("/site-info")
    SiteInfo.Values updateSiteInfo(@Valid @RequestBody SiteInfo.Values values) {
        return content.updateSiteInfo(values);
    }

    @GetMapping("/policies")
    List<Policy> policies(@RequestParam PolicyType type) {
        return policies.history(type);
    }

    @PostMapping("/policies")
    @ResponseStatus(HttpStatus.CREATED)
    Policy addPolicy(@Valid @RequestBody PolicyRequest request, Authentication actor) {
        return policies.add(request.type(), request.bodyHtml(), request.effectiveDate(), actor.getName());
    }
}
