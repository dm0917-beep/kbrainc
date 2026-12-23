package com.kbrainc.homepage.inquiry;

import com.kbrainc.homepage.common.Errors;
import com.kbrainc.homepage.config.HomepageProperties;
import com.kbrainc.homepage.content.Policy;
import com.kbrainc.homepage.content.PolicyService;
import com.kbrainc.homepage.content.PolicyType;
import com.kbrainc.homepage.inquiry.InquiryAccessLog.Action;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
class InquiryService {

    private static final Logger log = LoggerFactory.getLogger(InquiryService.class);

    private final InquiryRepository inquiries;
    private final InquiryAccessLogRepository accessLogs;
    private final PolicyService policies;
    private final Clock clock;
    private final int retentionDays;

    InquiryService(InquiryRepository inquiries, InquiryAccessLogRepository accessLogs, PolicyService policies,
            Clock clock, HomepageProperties properties) {
        this.inquiries = inquiries;
        this.accessLogs = accessLogs;
        this.policies = policies;
        this.clock = clock;
        this.retentionDays = properties.inquiry().retentionDays();
    }

    void receive(InquiryForm form) {
        Long policyId = policies.findCurrent(PolicyType.PRIVACY).map(Policy::getId).orElse(null);
        inquiries.save(Inquiry.receive(form, policyId, clock.instant()));
    }

    @Transactional(readOnly = true)
    Page<InquiryRepository.Summary> search(InquiryType type, InquiryStatus status, String company, int page, int size) {
        String keyword = company == null || company.isBlank() ? null : company.trim();
        return inquiries.search(type, status, keyword, PageRequest.of(page, size));
    }

    Inquiry view(Long id, String actor) {
        Inquiry inquiry = find(id);
        record(id, actor, Action.VIEW);
        return inquiry;
    }

    Inquiry update(Long id, InquiryStatus status, String assignee, String memo, long version, String actor) {
        Inquiry inquiry = find(id);
        Errors.requireSameVersion(version, inquiry.getVersion(), Inquiry.class, id);
        inquiry.handle(status, assignee, memo, clock.instant());
        record(id, actor, Action.UPDATE);
        return inquiries.saveAndFlush(inquiry);
    }

    void delete(Long id, String actor) {
        inquiries.delete(find(id));
        record(id, actor, Action.DELETE);
    }

    @Transactional(readOnly = true)
    List<InquiryAccessLog> accessLogs(Long id) {
        return accessLogs.findByInquiryIdOrderByIdDesc(id);
    }

    @Scheduled(cron = "0 30 3 * * *", zone = "Asia/Seoul")
    void deleteExpired() {
        if (retentionDays == 0) {
            return;
        }
        int deleted = inquiries.deleteReceivedBefore(clock.instant().minus(Duration.ofDays(retentionDays)));
        log.info("보관 기간 {}일이 지난 문의 {}건을 삭제했습니다.", retentionDays, deleted);
    }

    private Inquiry find(Long id) {
        return inquiries.findById(id).orElseThrow(Errors::notFound);
    }

    private void record(Long id, String actor, Action action) {
        accessLogs.save(new InquiryAccessLog(id, actor, action, clock.instant()));
    }
}
