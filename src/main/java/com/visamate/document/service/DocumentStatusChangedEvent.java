package com.visamate.document.service;

/**
 * 서류 상태나 발급일이 실제로 바뀐 뒤 발행된다.
 * notification 쪽이 그 서류의 안 읽은 유효기간 알림을 정리하고, 해당 비자의 오늘 분 알림을 다시 만든다.
 */
public record DocumentStatusChangedEvent(Long documentId, Long userVisaId) {
}
