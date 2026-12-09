package com.visamate.ai.repository;

import com.visamate.ai.entity.AgentType;
import com.visamate.ai.entity.ChatHistory;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatHistoryRepository extends JpaRepository<ChatHistory, Long> {

    /** 최신순은 Pageable의 Sort로. Slice라 COUNT 쿼리가 없다 */
    Slice<ChatHistory> findByUserIdAndAgentType(Long userId, AgentType agentType, Pageable pageable);
}
