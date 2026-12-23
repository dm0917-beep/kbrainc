package com.kbrainc.homepage.content;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface ProjectReferenceRepository extends JpaRepository<ProjectReference, Long> {

    @Query("""
            select r from ProjectReference r
            where r.visible = true
              and (:featured is null or r.featured = :featured)
              and (:category is null or r.category = :category)
            order by r.sortOrder, r.startYear desc, r.id desc
            """)
    List<ProjectReference> findPublic(Boolean featured, String category);

    @Query("select r from ProjectReference r order by r.sortOrder, r.startYear desc, r.id desc")
    List<ProjectReference> findAllInOrder();
}
