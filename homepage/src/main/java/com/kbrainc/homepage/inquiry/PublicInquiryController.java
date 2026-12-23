package com.kbrainc.homepage.inquiry;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/public/inquiries")
class PublicInquiryController {

    private final InquiryService inquiries;
    private final InquiryRateLimiter rateLimiter;

    PublicInquiryController(InquiryService inquiries, InquiryRateLimiter rateLimiter) {
        this.inquiries = inquiries;
        this.rateLimiter = rateLimiter;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    void create(@Valid @RequestBody InquiryForm form, HttpServletRequest request) {
        if (!rateLimiter.tryAcquire(request.getRemoteAddr())) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "잠시 후 다시 시도해 주세요.");
        }
        // 자동 등록 프로그램이 우회하지 않도록 성공한 것처럼 응답하고 저장하지 않는다.
        if (!form.looksAutomated()) {
            inquiries.receive(form);
        }
    }
}
