package com.visamate.task.dto;

/**
 * 할 일 템플릿 수동 반영의 영향 미리보기 (읽기 전용).
 *
 * @param openTaskCount          이 템플릿으로 만든 미완료(DONE·SKIPPED 아님) 사용자 할 일 수
 * @param affectedUserCount      그 할 일을 가진 사용자 수
 * @param closedTaskCount        완료·건너뛴 할 일 수 (반영 대상 아님)
 * @param dueDateChangeCount     현재 규칙으로 다시 계산하면 마감일이 달라지는 미완료 할 일 수
 * @param documentsToAddCount    추가될 서류 수 (활성 서류 템플릿 중 해당자 조건에 맞고 아직 없는 것)
 * @param documentsToRemoveCount 제거될 서류 수 (비활성이거나 더 이상 해당 안 되고 사용자가 손대지 않은 것)
 */
public record RuleImpactResponse(long openTaskCount, long affectedUserCount, long closedTaskCount,
                                 long dueDateChangeCount, long documentsToAddCount, long documentsToRemoveCount) {
}
