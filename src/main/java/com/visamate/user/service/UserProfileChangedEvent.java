package com.visamate.user.service;

/**
 * 프로필(생년월일·거주지·병역)이 저장된 뒤 발행된다.
 * user 모듈은 visa·task를 모르므로, 등록된 비자의 서류·관할 공관 갱신은 visa 쪽 리스너가 같은 트랜잭션에서 처리한다.
 */
public record UserProfileChangedEvent(Long userId) {
}
