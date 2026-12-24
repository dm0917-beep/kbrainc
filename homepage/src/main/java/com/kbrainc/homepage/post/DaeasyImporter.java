package com.kbrainc.homepage.post;

import com.kbrainc.homepage.config.HomepageProperties;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.locks.ReentrantLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** 데이지의 새 글을 초안으로 가져온다. 공개 여부는 직원이 정한다. */
@Component
class DaeasyImporter {

    /** 한 번에 처리할 글 수. 관리 화면에서 눌렀을 때 오래 기다리지 않게 나눈다. */
    private static final int BATCH_SIZE = 20;

    private static final Logger log = LoggerFactory.getLogger(DaeasyImporter.class);

    record Result(int imported, int failed, int remaining) {
    }

    private final DaeasyClient daeasy;
    private final PostService posts;
    private final ImportedArticleRepository importedArticles;
    private final boolean scheduled;
    private final ReentrantLock running = new ReentrantLock();

    DaeasyImporter(DaeasyClient daeasy, PostService posts, ImportedArticleRepository importedArticles,
            HomepageProperties properties) {
        this.daeasy = daeasy;
        this.posts = posts;
        this.importedArticles = importedArticles;
        this.scheduled = properties.daeasy().scheduled();
    }

    @Scheduled(cron = "0 0 * * * *", zone = "Asia/Seoul")
    void importHourly() {
        if (scheduled) {
            importNew("daeasy-import");
        }
    }

    Result importNew(String actor) {
        if (!running.tryLock()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 가져오는 중입니다.");
        }
        try {
            Set<String> known = importedArticles.findAllUrls();
            List<String> fresh = daeasy.findArticleUrls().stream().filter(url -> !known.contains(url)).toList();
            Map<String, String> stylesheets = new HashMap<>();
            int imported = 0;
            int failed = 0;
            for (String url : fresh.subList(0, Math.min(BATCH_SIZE, fresh.size()))) {
                try {
                    posts.createImported(daeasy.read(url, stylesheets), actor);
                    imported++;
                } catch (DataIntegrityViolationException e) {
                    log.info("다른 서버가 먼저 가져온 글입니다: {}", url);
                } catch (RuntimeException e) {
                    // 글 하나의 문제로 나머지를 멈추지 않는다. 다음 실행 때 다시 시도한다.
                    failed++;
                    log.warn("데이지 글을 가져오지 못했습니다: {}", url, e);
                }
            }
            return new Result(imported, failed, Math.max(0, fresh.size() - BATCH_SIZE));
        } finally {
            running.unlock();
        }
    }
}
