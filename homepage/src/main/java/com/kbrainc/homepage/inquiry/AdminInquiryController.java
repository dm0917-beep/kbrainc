package com.kbrainc.homepage.inquiry;

import com.kbrainc.homepage.common.PageResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/inquiries")
class AdminInquiryController {

    record UpdateRequest(@NotNull InquiryStatus status, @Size(max = 100) String assignee,
                         @Size(max = 2000) String memo, @NotNull Long version) {
    }

    private final InquiryService inquiries;

    AdminInquiryController(InquiryService inquiries) {
        this.inquiries = inquiries;
    }

    @GetMapping
    PageResponse<InquiryRepository.Summary> list(@RequestParam(required = false) InquiryType type,
            @RequestParam(required = false) InquiryStatus status,
            @RequestParam(required = false) @Size(max = 100) String company,
            @RequestParam(defaultValue = "0") @Min(0) @Max(100_000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return PageResponse.of(inquiries.search(type, status, company, page, size));
    }

    @GetMapping("/{id}")
    Inquiry get(@PathVariable Long id, Authentication actor) {
        return inquiries.view(id, actor.getName());
    }

    @PutMapping("/{id}")
    Inquiry update(@PathVariable Long id, @Valid @RequestBody UpdateRequest request, Authentication actor) {
        return inquiries.update(id, request.status(), request.assignee(), request.memo(), request.version(),
                actor.getName());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable Long id, Authentication actor) {
        inquiries.delete(id, actor.getName());
    }

    @GetMapping("/{id}/access-logs")
    List<InquiryAccessLog> accessLogs(@PathVariable Long id) {
        return inquiries.accessLogs(id);
    }
}
