package com.visamate.visa.service;

import com.visamate.global.exception.BusinessException;
import com.visamate.global.exception.ErrorCode;
import com.visamate.visa.dto.VisaTypeResponse;
import com.visamate.visa.entity.VisaType;
import com.visamate.visa.repository.VisaTypeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class VisaTypeService {

    private final VisaTypeRepository visaTypeRepository;

    public List<VisaTypeResponse> getActiveVisaTypes() {
        return visaTypeRepository.findByActiveTrueOrderBySortOrder().stream()
                .map(VisaTypeResponse::from)
                .toList();
    }

    public VisaType getActiveEntity(Long visaTypeId) {
        return visaTypeRepository.findByIdAndActiveTrue(visaTypeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.VISA_TYPE_NOT_FOUND));
    }
}
