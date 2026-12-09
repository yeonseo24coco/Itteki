package com.visamate.community.controller;

import com.visamate.community.dto.CodeLabelResponse;
import com.visamate.community.dto.ReportCreateRequest;
import com.visamate.community.dto.ReportCreatedResponse;
import com.visamate.community.service.ReportService;
import com.visamate.community.service.Viewer;
import com.visamate.global.response.ApiResponse;
import com.visamate.user.service.LoginUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class ReportApiController {

    private final ReportService reportService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ReportCreatedResponse> create(@AuthenticationPrincipal LoginUser loginUser,
                                                     @Valid @RequestBody ReportCreateRequest request) {
        return ApiResponse.ok(reportService.create(Viewer.of(loginUser), request));
    }

    @GetMapping("/reasons")
    public ApiResponse<List<CodeLabelResponse>> reasons() {
        return ApiResponse.ok(reportService.getReasons());
    }
}
