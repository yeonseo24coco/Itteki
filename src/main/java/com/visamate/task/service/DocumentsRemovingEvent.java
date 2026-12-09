package com.visamate.task.service;

import java.util.Set;

/**
 * 프로필 동기화로 서류(UserDocument)를 지우기 직전에 발행된다.
 * 서류를 참조하는 다른 모듈(알림)이 삭제 전에 링크를 끊을 수 있게 한다 — 같은 트랜잭션에서 실행된다.
 */
public record DocumentsRemovingEvent(Set<Long> documentIds) {

    public DocumentsRemovingEvent {
        documentIds = Set.copyOf(documentIds);
    }
}
