package com.visamate.home.service;

import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

/**
 * 외부 API 결과의 메모리 캐시 (서버 1대 기준, 재시작하면 비워진다).
 * - TTL 안이면 외부를 부르지 않는다 (시각은 Clock 기준이라 테스트에서 조절 가능).
 * - 갱신이 실패하면 마지막 성공 값을 그대로 돌려주고, failureRetry 동안은 다시 부르지 않는다
 *   (외부 장애 때 요청마다 타임아웃을 기다리지 않게).
 * - 동시에 만료되면 한 요청만 갱신한다. 이미 값이 있으면 다른 요청은 기다리지 않고 이전 값을 받는다.
 */
@Slf4j
class RefreshingCache<T> {

    record Entry<T>(T value, Instant fetchedAt) {
    }

    private final String name;
    private final Clock clock;
    private final Duration ttl;
    private final Duration failureRetry;
    private final Supplier<T> loader;
    private final ReentrantLock lock = new ReentrantLock();

    private volatile Entry<T> entry;
    private volatile Instant retryAfter = Instant.MIN;

    RefreshingCache(String name, Clock clock, Duration ttl, Duration failureRetry, Supplier<T> loader) {
        this.name = name;
        this.clock = clock;
        this.ttl = ttl;
        this.failureRetry = failureRetry;
        this.loader = loader;
    }

    /** @return 마지막 성공 값과 시각. 한 번도 성공하지 못했으면 null */
    Entry<T> get() {
        Entry<T> current = entry;
        if (isFresh(current) || clock.instant().isBefore(retryAfter)) {
            return current;
        }
        if (current != null) {
            if (!lock.tryLock()) {
                return current; // 다른 요청이 갱신 중
            }
        } else {
            lock.lock();
        }
        try {
            current = entry;
            if (isFresh(current) || clock.instant().isBefore(retryAfter)) {
                return current;
            }
            try {
                T value = loader.get();
                entry = new Entry<>(value, clock.instant());
                retryAfter = Instant.MIN;
            } catch (RuntimeException e) {
                retryAfter = clock.instant().plus(failureRetry);
                // 예외 메시지에 URL·키가 섞일 수 있는 예외는 클래스 이름만 남긴다
                log.warn("{} 갱신 실패 ({}), {}", name, describe(e),
                        current == null ? "보여줄 캐시 없음" : "이전 캐시 사용");
            }
            return entry;
        } finally {
            lock.unlock();
        }
    }

    private boolean isFresh(Entry<T> current) {
        return current != null && clock.instant().isBefore(current.fetchedAt().plus(ttl));
    }

    private static String describe(RuntimeException e) {
        return e instanceof com.visamate.home.client.ExternalApiException ? e.getMessage() : e.getClass().getSimpleName();
    }
}
