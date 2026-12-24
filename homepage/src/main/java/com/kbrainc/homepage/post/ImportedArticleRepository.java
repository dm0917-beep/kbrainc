package com.kbrainc.homepage.post;

import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface ImportedArticleRepository extends JpaRepository<ImportedArticle, String> {

    @Query("select a.sourceUrl from ImportedArticle a")
    Set<String> findAllUrls();
}
