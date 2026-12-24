package com.kbrainc.homepage.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("homepage")
public record HomepageProperties(@Valid @NotNull Admin admin, @Valid @NotNull Inquiry inquiry,
                                 @Valid @NotNull Daeasy daeasy) {

    public record Admin(@NotNull String apiKey) {

        // 로그에 키가 그대로 찍히지 않게 한다.
        @Override
        public String toString() {
            return "Admin[apiKey=****]";
        }
    }

    public record Inquiry(@PositiveOrZero int retentionDays, @Min(1) int maxPerTenMinutes) {
    }

    public record Daeasy(@NotNull String baseUrl, boolean scheduled) {
    }
}
