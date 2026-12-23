package com.kbrainc.homepage.inquiry;

import com.kbrainc.homepage.config.HomepageProperties;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 같은 IP의 반복 등록을 막는다. 서버마다 따로 세므로 서버가 여러 대면 한도도 그만큼 늘어난다. */
@Component
class InquiryRateLimiter {

    private static final Duration WINDOW = Duration.ofMinutes(10);

    private record Usage(Instant startedAt, int count) {
    }

    private final ConcurrentMap<String, Usage> usages = new ConcurrentHashMap<>();
    private final int limit;
    private final Clock clock;

    InquiryRateLimiter(HomepageProperties properties, Clock clock) {
        this.limit = properties.inquiry().maxPerTenMinutes();
        this.clock = clock;
    }

    boolean tryAcquire(String ip) {
        Instant now = clock.instant();
        Usage usage = usages.compute(ip, (key, current) ->
                current == null || isExpired(current, now)
                        ? new Usage(now, 1)
                        : new Usage(current.startedAt(), current.count() + 1));
        return usage.count() <= limit;
    }

    @Scheduled(fixedDelay = 600_000)
    void removeExpired() {
        Instant now = clock.instant();
        usages.values().removeIf(usage -> isExpired(usage, now));
    }

    private static boolean isExpired(Usage usage, Instant now) {
        return !now.isBefore(usage.startedAt().plus(WINDOW));
    }
}
