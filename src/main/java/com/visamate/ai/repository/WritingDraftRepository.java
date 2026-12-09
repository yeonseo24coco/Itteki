package com.visamate.ai.repository;

import com.visamate.ai.entity.WritingDraft;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WritingDraftRepository extends JpaRepository<WritingDraft, Long> {

    List<WritingDraft> findByUserIdOrderByUpdatedAtDescIdDesc(Long userId);

    /** 소유자 검증을 겸한 조회. 남의 초안이면 empty → 404 */
    Optional<WritingDraft> findByIdAndUserId(Long id, Long userId);
}
