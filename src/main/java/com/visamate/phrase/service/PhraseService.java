package com.visamate.phrase.service;

import com.visamate.global.exception.BusinessException;
import com.visamate.global.exception.ErrorCode;
import com.visamate.phrase.dto.FavoriteResponse;
import com.visamate.phrase.dto.PhraseCategoryResponse;
import com.visamate.phrase.dto.PhraseResponse;
import com.visamate.phrase.entity.Phrase;
import com.visamate.phrase.entity.PhraseCategory;
import com.visamate.phrase.entity.UserPhrase;
import com.visamate.phrase.repository.PhraseRepository;
import com.visamate.phrase.repository.UserPhraseRepository;
import com.visamate.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 상황별 일본어 표현 조회·즐겨찾기.
 * favorite 표시는 사용자 즐겨찾기 id 집합을 한 번 조회해서 채운다 (표현마다 조회하지 않음).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PhraseService {

    private static final Comparator<Phrase> ORDER = Comparator
            .comparing((Phrase p) -> p.getCategory().ordinal())
            .thenComparingInt(Phrase::getSortOrder)
            .thenComparing(Phrase::getId);

    private final PhraseRepository phraseRepository;
    private final UserPhraseRepository userPhraseRepository;
    private final UserService userService;

    /** 카테고리 목록 (enum 선언 순, 표현이 없는 카테고리는 count 0) */
    public List<PhraseCategoryResponse> getCategories() {
        Map<PhraseCategory, Long> counts = new EnumMap<>(PhraseCategory.class);
        for (Object[] row : phraseRepository.countByCategory()) {
            counts.put((PhraseCategory) row[0], (Long) row[1]);
        }
        return Arrays.stream(PhraseCategory.values())
                .map(category -> PhraseCategoryResponse.of(category, counts.getOrDefault(category, 0L)))
                .toList();
    }

    /**
     * 표현 목록. 필터는 category / taskTemplateIds / favorite=true 중 하나만, 없으면 전체.
     *
     * @param taskTemplateIds null = 필터 없음, 빈 목록 = 결과 없음
     */
    public List<PhraseResponse> getPhrases(Long userId, PhraseCategory category,
                                           Collection<Long> taskTemplateIds, boolean favoriteOnly) {
        int filters = (category != null ? 1 : 0) + (taskTemplateIds != null ? 1 : 0) + (favoriteOnly ? 1 : 0);
        if (filters > 1) {
            throw new BusinessException(ErrorCode.INVALID_INPUT,
                    "category, taskTemplateIds, favorite 중 하나만 지정할 수 있습니다.");
        }

        List<Phrase> phrases;
        if (category != null) {
            phrases = phraseRepository.findByCategory(category);
        } else if (taskTemplateIds != null) {
            List<Long> ids = taskTemplateIds.stream().filter(Objects::nonNull).distinct().toList();
            phrases = ids.isEmpty() ? List.of() : phraseRepository.findByTaskTemplateIds(ids);
        } else if (favoriteOnly) {
            phrases = phraseRepository.findFavorites(userId);
        } else {
            phrases = phraseRepository.findAll();
        }
        if (phrases.isEmpty()) {
            return List.of();
        }

        Set<Long> favoriteIds = favoriteOnly ? null : new HashSet<>(userPhraseRepository.findPhraseIdsByUserId(userId));
        return phrases.stream()
                .sorted(ORDER)
                .map(phrase -> PhraseResponse.from(phrase, favoriteOnly || favoriteIds.contains(phrase.getId())))
                .toList();
    }

    /** 즐겨찾기 추가. 이미 있으면 그대로 둔다 (멱등) */
    @Transactional
    public FavoriteResponse addFavorite(Long userId, Long phraseId) {
        Phrase phrase = phraseRepository.findById(phraseId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PHRASE_NOT_FOUND));
        if (!userPhraseRepository.existsByUserIdAndPhraseId(userId, phraseId)) {
            userPhraseRepository.save(UserPhrase.create(userService.getUserEntity(userId), phrase));
        }
        return new FavoriteResponse(true);
    }

    /** 즐겨찾기 해제. 없으면 그대로 둔다 (멱등) */
    @Transactional
    public FavoriteResponse removeFavorite(Long userId, Long phraseId) {
        if (!phraseRepository.existsById(phraseId)) {
            throw new BusinessException(ErrorCode.PHRASE_NOT_FOUND);
        }
        userPhraseRepository.deleteByUserIdAndPhraseId(userId, phraseId);
        return new FavoriteResponse(false);
    }

    /**
     * 오늘의 표현: 표현 id 순 목록에서 date.toEpochDay() % 개수 번째. 같은 날짜면 항상 같은 표현 (쿼리 3번).
     * 표현이 하나도 없으면 null.
     */
    public PhraseResponse getPhraseOfTheDay(Long userId, LocalDate date) {
        List<Long> ids = phraseRepository.findAllIdsOrderById();
        if (ids.isEmpty()) {
            return null;
        }
        Long phraseId = ids.get((int) Math.floorMod(date.toEpochDay(), (long) ids.size()));
        Phrase phrase = phraseRepository.findById(phraseId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PHRASE_NOT_FOUND));
        return PhraseResponse.from(phrase, userPhraseRepository.existsByUserIdAndPhraseId(userId, phraseId));
    }
}
