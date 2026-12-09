package com.visamate.task.service;

/**
 * 할 일이 완료(DONE)되거나 건너뛰어(SKIPPED)진 뒤 발행된다. notification 쪽이 안 읽은 마감 알림을 정리한다.
 */
public record TaskClosedEvent(Long taskId) {
}
