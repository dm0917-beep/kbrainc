package com.kbrainc.homepage.content;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface PolicyRepository extends JpaRepository<Policy, Long> {

    Optional<Policy> findFirstByTypeAndEffectiveDateLessThanEqualOrderByEffectiveDateDesc(PolicyType type,
            LocalDate date);

    List<Policy> findByTypeOrderByEffectiveDateDesc(PolicyType type);
}
