package com.visamate.ai.repository;

import com.visamate.ai.dto.AiDailyStats;
import com.visamate.ai.entity.AgentType;
import com.visamate.ai.entity.AiCallLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface AiCallLogRepository extends JpaRepository<AiCallLog, Long> {

    /** 오늘 이 사용자의 호출 수 (성공·실패·진행 중 모두). 인덱스 (user_id, usage_date) */
    long countByUserIdAndUsageDate(Long userId, LocalDate usageDate);

    /** 오늘 시스템 호출 수 (user 없음, 에이전트별) */
    long countByUserIsNullAndAgentTypeAndUsageDate(AgentType agentType, LocalDate usageDate);

    List<AiCallLog> findByUserIdOrderByIdAsc(Long userId);

    /**
     * 하루 집계 1행. 토큰 합계는 전체, *Billable은 가짜(fake) 호출을 뺀 합계(비용 계산용).
     * 인덱스가 (user_id, usage_date)라 날짜만으로는 전체 스캔이지만 하루 단위 관리자 조회라 허용한다.
     */
    @Query("""
            select new com.visamate.ai.repository.AiDailyTotals(
                count(l),
                coalesce(sum(case when l.success = true then 1 else 0 end), 0),
                coalesce(sum(case when l.user is null then 1 else 0 end), 0),
                coalesce(sum(l.inputTokens), 0), coalesce(sum(l.outputTokens), 0),
                coalesce(sum(l.cacheReadTokens), 0), coalesce(sum(l.cacheCreationTokens), 0),
                coalesce(sum(case when l.model <> :fakeModel then l.inputTokens else 0 end), 0),
                coalesce(sum(case when l.model <> :fakeModel then l.outputTokens else 0 end), 0),
                coalesce(sum(case when l.model <> :fakeModel then l.cacheReadTokens else 0 end), 0),
                coalesce(sum(case when l.model <> :fakeModel then l.cacheCreationTokens else 0 end), 0))
            from AiCallLog l
            where l.usageDate = :date
            """)
    AiDailyTotals sumByDate(@Param("date") LocalDate date, @Param("fakeModel") String fakeModel);

    /** 하루 에이전트별 호출 수 (enum 선언 순) */
    @Query("""
            select new com.visamate.ai.dto.AiDailyStats$AgentCount(l.agentType, count(l))
            from AiCallLog l
            where l.usageDate = :date
            group by l.agentType
            """)
    List<AiDailyStats.AgentCount> countByAgent(@Param("date") LocalDate date);

    List<AiCallLog> findByUserIsNullAndAgentTypeOrderByIdAsc(AgentType agentType);
}
