package com.visamate.phrase.repository;

import com.visamate.phrase.entity.Phrase;
import com.visamate.phrase.entity.PhraseCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

/**
 * 정렬은 서비스에서 카테고리(enum 선언 순) → sortOrder → id로 맞춘다
 * (category는 문자열로 저장되어 DB 정렬이 알파벳 순이 되기 때문).
 */
public interface PhraseRepository extends JpaRepository<Phrase, Long> {

    List<Phrase> findByCategory(PhraseCategory category);

    @Query("select p from Phrase p where p.taskTemplate.id in :taskTemplateIds")
    List<Phrase> findByTaskTemplateIds(@Param("taskTemplateIds") Collection<Long> taskTemplateIds);

    /** 사용자가 즐겨찾기한 표현 (조인 1번) */
    @Query("select up.phrase from UserPhrase up where up.user.id = :userId")
    List<Phrase> findFavorites(@Param("userId") Long userId);

    /** 카테고리별 표현 수: [PhraseCategory, Long] */
    @Query("select p.category, count(p) from Phrase p group by p.category")
    List<Object[]> countByCategory();

    /** 오늘의 표현: 전체 표현 id (id 순) */
    @Query("select p.id from Phrase p order by p.id")
    List<Long> findAllIdsOrderById();
}
