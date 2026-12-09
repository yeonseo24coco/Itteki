package com.visamate.phrase.repository;

import com.visamate.phrase.entity.UserPhrase;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface UserPhraseRepository extends JpaRepository<UserPhrase, Long> {

    /** 목록의 favorite 표시용: 사용자 즐겨찾기 표현 id 전체 (쿼리 1번, N+1 방지) */
    @Query("select up.phrase.id from UserPhrase up where up.user.id = :userId")
    List<Long> findPhraseIdsByUserId(@Param("userId") Long userId);

    boolean existsByUserIdAndPhraseId(Long userId, Long phraseId);

    @Modifying(flushAutomatically = true)
    @Query("delete from UserPhrase up where up.user.id = :userId and up.phrase.id = :phraseId")
    int deleteByUserIdAndPhraseId(@Param("userId") Long userId, @Param("phraseId") Long phraseId);
}
