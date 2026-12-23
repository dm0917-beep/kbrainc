package com.kbrainc.homepage.inquiry;

import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface InquiryRepository extends JpaRepository<Inquiry, Long> {

    /** 열람 기록이 남지 않는 목록에는 이름, 이메일, 전화번호를 넣지 않는다. */
    record Summary(Long id, InquiryType type, String company, InquiryStatus status, String assignee,
                   Instant createdAt) {
    }

    @Query("""
            select new com.kbrainc.homepage.inquiry.InquiryRepository$Summary(i.id, i.type, i.company, i.status,
                i.assignee, i.createdAt)
            from Inquiry i
            where (:type is null or i.type = :type)
              and (:status is null or i.status = :status)
              and (:company is null or locate(:company, i.company) > 0)
            order by i.createdAt desc, i.id desc
            """)
    Page<Summary> search(InquiryType type, InquiryStatus status, String company, Pageable pageable);

    @Modifying
    @Query("delete from Inquiry i where i.createdAt < :before")
    int deleteReceivedBefore(Instant before);
}
