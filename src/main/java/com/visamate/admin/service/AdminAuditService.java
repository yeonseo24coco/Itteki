package com.visamate.admin.service;

import com.visamate.admin.dto.AuditLogResponse;
import com.visamate.admin.entity.AdminAuditLog;
import com.visamate.admin.entity.AuditAction;
import com.visamate.admin.entity.AuditTargetType;
import com.visamate.admin.repository.AdminAuditLogRepository;
import com.visamate.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminAuditService {

    private static final int MAX_PAGE_SIZE = 100;

    private final AdminAuditLogRepository auditLogRepository;
    private final UserService userService;

    /** 변경과 같은 트랜잭션에 한 줄 남긴다 (변경이 롤백되면 이력도 함께 사라진다) */
    @Transactional
    public void record(Long adminId, AuditAction action, AuditTargetType targetType, Long targetId, String summary) {
        auditLogRepository.save(AdminAuditLog.create(userService.getUserEntity(adminId), action, targetType,
                targetId, summary));
    }

    public AuditLogResponse.Page getLogs(AuditTargetType targetType, int page, int size) {
        Slice<AdminAuditLog> slice = auditLogRepository.findRecent(targetType,
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE)));
        return new AuditLogResponse.Page(slice.getContent().stream().map(AuditLogResponse::from).toList(),
                slice.hasNext());
    }
}
