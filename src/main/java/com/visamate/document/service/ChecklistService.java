package com.visamate.document.service;

import com.visamate.document.entity.DocumentTemplate;
import com.visamate.document.repository.DocumentTemplateRepository;
import com.visamate.user.entity.UserProfile;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 필요 서류 목록·해당자 필터. (제출 전 점검·유효기간 경고는 M4에서 추가)
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ChecklistService {

    private final DocumentTemplateRepository documentTemplateRepository;

    /**
     * 할 일 템플릿별로, 이 사용자에게 해당하는 서류 템플릿을 IN 쿼리 한 번으로 모아 돌려준다.
     */
    public Map<Long, List<DocumentTemplate>> findApplicableByTaskTemplate(Collection<Long> taskTemplateIds,
                                                                          UserProfile profile) {
        if (taskTemplateIds.isEmpty()) {
            return Map.of();
        }
        return documentTemplateRepository.findByTaskTemplateIds(taskTemplateIds).stream()
                .filter(template -> template.appliesTo(profile))
                .collect(Collectors.groupingBy(template -> template.getTaskTemplate().getId()));
    }
}
