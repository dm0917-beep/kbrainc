package com.kbrainc.homepage.common;

import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.server.ResponseStatusException;

public final class Errors {

    private Errors() {
    }

    public static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "찾을 수 없습니다.");
    }

    /** 편집을 시작할 때 읽은 버전과 현재 버전이 다르면 덮어쓰지 않는다. */
    public static void requireSameVersion(long expected, long actual, Class<?> type, Long id) {
        if (expected != actual) {
            throw new ObjectOptimisticLockingFailureException(type, id);
        }
    }
}
