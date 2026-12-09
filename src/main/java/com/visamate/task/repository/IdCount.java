package com.visamate.task.repository;

/** id별 개수 (GROUP BY 결과) */
public record IdCount(Long id, long count) {
}
