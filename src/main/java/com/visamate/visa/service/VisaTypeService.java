package com.visamate.visa.service;

import com.visamate.global.exception.BusinessException;
import com.visamate.global.exception.ErrorCode;
import com.visamate.task.repository.TaskTemplateRepository;
import com.visamate.task.repository.VisaTypeBaseDate;
import com.visamate.visa.dto.VisaTypeResponse;
import com.visamate.visa.entity.BaseDateType;
import com.visamate.visa.entity.VisaType;
import com.visamate.visa.repository.VisaTypeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class VisaTypeService {

    private final VisaTypeRepository visaTypeRepository;
    private final TaskTemplateRepository taskTemplateRepository;

    public List<VisaTypeResponse> getActiveVisaTypes() {
        List<VisaType> types = visaTypeRepository.findByActiveTrueOrderBySortOrder();
        Map<Long, List<String>> baseDateTypes =
                baseDateTypesByVisaType(types.stream().map(VisaType::getId).toList());
        return types.stream()
                .map(type -> VisaTypeResponse.from(type, baseDateTypes.getOrDefault(type.getId(), List.of())))
                .toList();
    }

    /**
     * 비자 종류별로 활성 할 일 템플릿이 쓰는 기준일 종류 이름. 고정 순서(enum 선언 순), 쿼리 한 번.
     * 템플릿이 없는 비자는 맵에 없다(호출부에서 빈 목록으로 처리).
     */
    public Map<Long, List<String>> baseDateTypesByVisaType(Collection<Long> visaTypeIds) {
        if (visaTypeIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, EnumSet<BaseDateType>> grouped = new HashMap<>();
        for (VisaTypeBaseDate row : taskTemplateRepository.findUsedBaseDateTypes(visaTypeIds)) {
            grouped.computeIfAbsent(row.visaTypeId(), id -> EnumSet.noneOf(BaseDateType.class))
                    .add(row.baseDateType());
        }
        Map<Long, List<String>> result = new HashMap<>();
        grouped.forEach((id, types) -> result.put(id, types.stream().map(BaseDateType::name).toList()));
        return result;
    }

    public VisaType getActiveEntity(Long visaTypeId) {
        return visaTypeRepository.findByIdAndActiveTrue(visaTypeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.VISA_TYPE_NOT_FOUND));
    }
}
