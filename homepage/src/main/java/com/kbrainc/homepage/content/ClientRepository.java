package com.kbrainc.homepage.content;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

interface ClientRepository extends JpaRepository<Client, Long> {

    List<Client> findByVisibleTrueOrderBySortOrderAscIdAsc();

    List<Client> findAllByOrderBySortOrderAscIdAsc();
}
