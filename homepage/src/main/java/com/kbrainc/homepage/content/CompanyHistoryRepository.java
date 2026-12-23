package com.kbrainc.homepage.content;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface CompanyHistoryRepository extends JpaRepository<CompanyHistory, Long> {

    @Query("select h from CompanyHistory h order by h.year desc, h.month desc, h.sortOrder, h.id")
    List<CompanyHistory> findAllInOrder();
}
