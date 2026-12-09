package com.visamate.task.dto;

/** @param updatedTasks 마감일이 바뀌었거나 서류가 추가·제거된 미완료 할 일 수 */
public record RuleApplyResponse(long updatedTasks, long addedDocuments, long removedDocuments, long skippedClosed) {
}
