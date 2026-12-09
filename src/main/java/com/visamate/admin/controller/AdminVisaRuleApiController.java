package com.visamate.admin.controller;

import com.visamate.admin.dto.AdminStageResponse;
import com.visamate.admin.dto.AdminVisaTypeResponse;
import com.visamate.admin.service.AdminVisaRuleService;
import com.visamate.global.response.ApiResponse;
import com.visamate.user.service.LoginUser;
import com.visamate.visa.dto.ActiveRequest;
import com.visamate.visa.dto.AdminCountryResponse;
import com.visamate.visa.dto.OfficeRequest;
import com.visamate.visa.dto.OfficeResponse;
import com.visamate.visa.dto.PeriodRequest;
import com.visamate.visa.dto.PeriodResponse;
import com.visamate.visa.dto.StageRequest;
import com.visamate.visa.dto.VisaTypeCreateRequest;
import com.visamate.visa.dto.VisaTypeUpdateRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 비자 종류·단계·접수 기간·공관 관리 (ADMIN 전용) */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminVisaRuleApiController {

    private final AdminVisaRuleService service;

    @GetMapping("/countries")
    public ApiResponse<List<AdminCountryResponse>> countries() {
        return ApiResponse.ok(service.getCountries());
    }

    // ---- 비자 종류 ----

    @GetMapping("/visa-types")
    public ApiResponse<List<AdminVisaTypeResponse>> visaTypes() {
        return ApiResponse.ok(service.getVisaTypes());
    }

    @PostMapping("/visa-types")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<AdminVisaTypeResponse> createVisaType(@AuthenticationPrincipal LoginUser admin,
                                                             @Valid @RequestBody VisaTypeCreateRequest request) {
        return ApiResponse.ok(service.createVisaType(admin.getId(), request));
    }

    @PutMapping("/visa-types/{id}")
    public ApiResponse<AdminVisaTypeResponse> updateVisaType(@AuthenticationPrincipal LoginUser admin,
                                                             @PathVariable Long id,
                                                             @Valid @RequestBody VisaTypeUpdateRequest request) {
        return ApiResponse.ok(service.updateVisaType(admin.getId(), id, request));
    }

    @PatchMapping("/visa-types/{id}/active")
    public ApiResponse<AdminVisaTypeResponse> setVisaTypeActive(@AuthenticationPrincipal LoginUser admin,
                                                                @PathVariable Long id,
                                                                @Valid @RequestBody ActiveRequest request) {
        return ApiResponse.ok(service.setVisaTypeActive(admin.getId(), id, request.active()));
    }

    // ---- 단계 ----

    @GetMapping("/visa-types/{id}/stages")
    public ApiResponse<List<AdminStageResponse>> stages(@PathVariable Long id) {
        return ApiResponse.ok(service.getStages(id));
    }

    @PostMapping("/visa-types/{id}/stages")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<AdminStageResponse> createStage(@AuthenticationPrincipal LoginUser admin,
                                                       @PathVariable Long id,
                                                       @Valid @RequestBody StageRequest request) {
        return ApiResponse.ok(service.createStage(admin.getId(), id, request));
    }

    @PutMapping("/stages/{id}")
    public ApiResponse<AdminStageResponse> updateStage(@AuthenticationPrincipal LoginUser admin,
                                                       @PathVariable Long id,
                                                       @Valid @RequestBody StageRequest request) {
        return ApiResponse.ok(service.updateStage(admin.getId(), id, request));
    }

    /** 할 일 템플릿이 있으면 409 STAGE_IN_USE */
    @DeleteMapping("/stages/{id}")
    public ApiResponse<Void> deleteStage(@AuthenticationPrincipal LoginUser admin, @PathVariable Long id) {
        service.deleteStage(admin.getId(), id);
        return ApiResponse.ok();
    }

    // ---- 접수 기간 ----

    @GetMapping("/visa-types/{id}/periods")
    public ApiResponse<List<PeriodResponse>> periods(@PathVariable Long id) {
        return ApiResponse.ok(service.getPeriods(id));
    }

    @PostMapping("/visa-types/{id}/periods")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<PeriodResponse> createPeriod(@AuthenticationPrincipal LoginUser admin, @PathVariable Long id,
                                                    @Valid @RequestBody PeriodRequest request) {
        return ApiResponse.ok(service.createPeriod(admin.getId(), id, request));
    }

    @PutMapping("/periods/{id}")
    public ApiResponse<PeriodResponse> updatePeriod(@AuthenticationPrincipal LoginUser admin, @PathVariable Long id,
                                                    @Valid @RequestBody PeriodRequest request) {
        return ApiResponse.ok(service.updatePeriod(admin.getId(), id, request));
    }

    @DeleteMapping("/periods/{id}")
    public ApiResponse<Void> deletePeriod(@AuthenticationPrincipal LoginUser admin, @PathVariable Long id) {
        service.deletePeriod(admin.getId(), id);
        return ApiResponse.ok();
    }

    // ---- 공관 ----

    @GetMapping("/offices")
    public ApiResponse<List<OfficeResponse>> offices() {
        return ApiResponse.ok(service.getOffices());
    }

    @PostMapping("/offices")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<OfficeResponse> createOffice(@AuthenticationPrincipal LoginUser admin,
                                                    @Valid @RequestBody OfficeRequest request) {
        return ApiResponse.ok(service.createOffice(admin.getId(), request));
    }

    @PutMapping("/offices/{id}")
    public ApiResponse<OfficeResponse> updateOffice(@AuthenticationPrincipal LoginUser admin, @PathVariable Long id,
                                                    @Valid @RequestBody OfficeRequest request) {
        return ApiResponse.ok(service.updateOffice(admin.getId(), id, request));
    }
}
