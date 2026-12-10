package com.itteki.community.controller;

import com.itteki.community.dto.CodeLabelResponse;
import com.itteki.community.dto.ReportCreateRequest;
import com.itteki.community.dto.ReportCreatedResponse;
import com.itteki.community.service.ReportService;
import com.itteki.community.service.Viewer;
import com.itteki.global.response.ApiResponse;
import com.itteki.user.service.LoginUser;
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
