package com.kbrainc.homepage.inquiry;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 방문자가 보내는 문의.
 *
 * @param website 화면에서 숨기는 칸. 사람은 비워 두고 자동 등록 프로그램만 채우므로 스팸을 거르는 데 쓴다.
 */
public record InquiryForm(
        @NotNull InquiryType type,
        @NotBlank @Size(max = 100) String company,
        @NotBlank @Size(max = 50) String name,
        @NotBlank @Email @Size(max = 254) String email,
        @Pattern(regexp = "[0-9+() -]{7,30}", message = "전화번호 형식이 올바르지 않습니다.") String phone,
        @NotBlank @Size(max = 5000) String message,
        @AssertTrue(message = "개인정보 수집과 이용에 동의해 주세요.") boolean privacyAgreed,
        String website) {

    boolean looksAutomated() {
        return website != null && !website.isBlank();
    }
}
