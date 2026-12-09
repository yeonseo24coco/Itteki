package com.visamate.tip.service;

import com.visamate.tip.dto.TipResponse;
import com.visamate.tip.repository.TipRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Objects;

/**
 * 할 일별 꿀팁 조회. 타임라인(task 모듈)은 tip을 모르므로, 프론트가 타임라인의 taskTemplateId를 모아 한 번에 요청한다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TipService {

    private final TipRepository tipRepository;

    public List<TipResponse> findByTaskTemplateIds(Collection<Long> taskTemplateIds) {
        List<Long> ids = taskTemplateIds == null ? List.of()
                : taskTemplateIds.stream().filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            return List.of();
        }
        return tipRepository.findActiveByTaskTemplateIds(ids).stream().map(TipResponse::from).toList();
    }
}
