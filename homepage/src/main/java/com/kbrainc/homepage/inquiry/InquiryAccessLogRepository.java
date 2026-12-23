package com.kbrainc.homepage.inquiry;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

interface InquiryAccessLogRepository extends JpaRepository<InquiryAccessLog, Long> {

    List<InquiryAccessLog> findByInquiryIdOrderByIdDesc(Long inquiryId);
}
