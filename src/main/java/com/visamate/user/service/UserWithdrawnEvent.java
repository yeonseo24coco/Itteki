package com.visamate.user.service;

/**
 * 회원 탈퇴(개인정보 익명화·refresh token 전부 revoke) 뒤 같은 트랜잭션에서 발행된다.
 * user 모듈은 다른 모듈을 모르므로, 알림 중단·AI 기록 정리 등 모듈별 정리는 각 모듈이 리스너로 처리한다.
 */
public record UserWithdrawnEvent(Long userId) {
}
