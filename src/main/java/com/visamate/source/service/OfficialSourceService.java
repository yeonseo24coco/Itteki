package com.visamate.source.service;

import com.visamate.source.dto.SourceDocument;
import com.visamate.source.repository.OfficialSourceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OfficialSourceService {

    private final OfficialSourceRepository officialSourceRepository;

    /** 활성 공통 문서 + 지정한 비자 종류의 활성 문서 (id 오름차순). 비자 종류가 없으면 공통만 */
    public List<SourceDocument> findActiveFor(Collection<Long> visaTypeIds) {
        var sources = visaTypeIds == null || visaTypeIds.isEmpty()
                ? officialSourceRepository.findActiveCommon()
                : officialSourceRepository.findActiveForVisaTypes(visaTypeIds);
        return sources.stream().map(SourceDocument::from).toList();
    }
}
