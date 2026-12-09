package com.visamate.document.controller;

import com.visamate.document.dto.UserDocumentResponse;
import com.visamate.document.dto.UserDocumentUpdateRequest;
import com.visamate.document.service.UserDocumentService;
import com.visamate.global.response.ApiResponse;
import com.visamate.user.service.LoginUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/documents")
@RequiredArgsConstructor
public class DocumentApiController {

    private final UserDocumentService userDocumentService;

    /** 서류 체크: 상태 + 발급일. 남의 서류·없는 서류면 404 DOCUMENT_NOT_FOUND */
    @PatchMapping("/{id}")
    public ApiResponse<UserDocumentResponse> update(@AuthenticationPrincipal LoginUser loginUser,
                                                    @PathVariable Long id,
                                                    @Valid @RequestBody UserDocumentUpdateRequest request) {
        return ApiResponse.ok(userDocumentService.update(loginUser.getId(), id, request));
    }
}
