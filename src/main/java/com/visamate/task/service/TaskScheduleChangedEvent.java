package com.visamate.task.service;

import java.util.Set;

/**
 * 비자의 할 일 일정이 바뀐 뒤 발행된다 (비자 등록으로 생성, 기준일 변경으로 마감일 재계산, 끝난 할 일 다시 열기).
 * task 모듈은 notification을 모르므로, 알림 정리·오늘 분 생성은 notification 쪽 리스너가 같은 트랜잭션에서 처리한다.
 *
 * @param userVisaId         일정이 바뀐 비자
 * @param rescheduledTaskIds 마감일이 실제로 바뀐 할 일 (옛 날짜의 안 읽은 마감 알림 정리 대상, 없으면 빈 집합)
 */
public record TaskScheduleChangedEvent(Long userVisaId, Set<Long> rescheduledTaskIds) {

    public TaskScheduleChangedEvent {
        rescheduledTaskIds = rescheduledTaskIds == null ? Set.of() : Set.copyOf(rescheduledTaskIds);
    }
}
