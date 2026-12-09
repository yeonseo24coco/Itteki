package com.visamate.source.service;

import com.visamate.global.exception.BusinessException;
import com.visamate.global.exception.ErrorCode;
import com.visamate.source.dto.AdminSourceRequest;
import com.visamate.source.dto.AdminSourceResponse;
import com.visamate.source.entity.OfficialSource;
import com.visamate.source.repository.OfficialSourceRepository;
import com.visamate.visa.entity.VisaType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

/**
 * 공식 문서 관리 (관리자). 비자 종류는 호출 측(admin)이 조회해서 넘긴다.
 * AI Q&A는 OfficialSourceService로 매번 DB에서 읽으므로 수정이 즉시 반영된다 (캐시 없음).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OfficialSourceAdminService {

    private final OfficialSourceRepository officialSourceRepository;

    public List<AdminSourceResponse> list(Boolean active, String q) {
        String pattern = q == null || q.isBlank() ? null
                : "%" + q.strip().toLowerCase(Locale.ROOT).replace("\\", "\\\\").replace("%", "\\%")
                .replace("_", "\\_") + "%";
        return officialSourceRepository.searchForAdmin(active, pattern).stream()
                .map(source -> AdminSourceResponse.of(source, false)).toList();
    }

    public AdminSourceResponse get(Long id) {
        return AdminSourceResponse.of(find(id), true);
    }

    @Transactional
    public AdminSourceResponse create(VisaType visaType, AdminSourceRequest request) {
        OfficialSource source = officialSourceRepository.save(OfficialSource.create(visaType, request.title(),
                request.url(), request.publisher(), request.content(), request.retrievedOn()));
        return AdminSourceResponse.of(source, true);
    }

    @Transactional
    public AdminSourceResponse update(Long id, VisaType visaType, AdminSourceRequest request) {
        OfficialSource source = find(id);
        source.update(visaType, request.title(), request.url(), request.publisher(), request.content(),
                request.retrievedOn());
        officialSourceRepository.flush();
        return AdminSourceResponse.of(source, true);
    }

    @Transactional
    public AdminSourceResponse setActive(Long id, boolean active) {
        OfficialSource source = find(id);
        if (active) {
            source.activate();
        } else {
            source.deactivate();
        }
        officialSourceRepository.flush();
        return AdminSourceResponse.of(source, true);
    }

    private OfficialSource find(Long id) {
        return officialSourceRepository.findWithVisaTypeById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.SOURCE_NOT_FOUND));
    }
}
