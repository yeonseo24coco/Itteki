package com.visamate.visa.service;

import com.visamate.user.service.UserProfileChangedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * 프로필 변경을 등록된 비자에 반영한다. 동기 @EventListener라 프로필 저장과 같은 트랜잭션에서 실행된다.
 *
 * 서류 갱신도 여기서 시작한다: 서류는 UserTask 애그리거트에 속하므로 document 모듈이 직접 바꾸면
 * document → task 의존이 생겨 순환이 된다. visa → task(UserTaskService) → document(ChecklistService) 방향을 유지한다.
 */
@Component
@RequiredArgsConstructor
public class UserProfileChangeListener {

    private final UserVisaService userVisaService;

    @EventListener
    public void onProfileChanged(UserProfileChangedEvent event) {
        userVisaService.applyProfileChange(event.userId());
    }
}
