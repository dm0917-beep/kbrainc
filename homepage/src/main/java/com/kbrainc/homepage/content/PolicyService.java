package com.kbrainc.homepage.content;

import com.kbrainc.homepage.common.HtmlSanitizer;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class PolicyService {

    private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");

    private final PolicyRepository policies;
    private final Clock clock;

    PolicyService(PolicyRepository policies, Clock clock) {
        this.policies = policies;
        this.clock = clock;
    }

    /** 한국 날짜로 오늘 시행 중인 약관. */
    @Transactional(readOnly = true)
    public Optional<Policy> findCurrent(PolicyType type) {
        return policies.findFirstByTypeAndEffectiveDateLessThanEqualOrderByEffectiveDateDesc(type,
                LocalDate.now(clock.withZone(KOREA)));
    }

    @Transactional(readOnly = true)
    List<Policy> history(PolicyType type) {
        return policies.findByTypeOrderByEffectiveDateDesc(type);
    }

    Policy add(PolicyType type, String bodyHtml, LocalDate effectiveDate, String actor) {
        return policies.save(new Policy(type, HtmlSanitizer.clean(bodyHtml), effectiveDate, actor, clock.instant()));
    }
}
