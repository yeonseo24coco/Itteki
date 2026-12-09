package com.visamate.visa.controller;

import com.visamate.global.response.ApiResponse;
import com.visamate.user.service.LoginUser;
import com.visamate.visa.dto.BaseDatesRequest;
import com.visamate.visa.dto.UserVisaCreateRequest;
import com.visamate.visa.dto.UserVisaResponse;
import com.visamate.visa.dto.VisaTypeResponse;
import com.visamate.visa.service.UserVisaService;
import com.visamate.visa.service.VisaTypeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class VisaApiController {

    private final VisaTypeService visaTypeService;
    private final UserVisaService userVisaService;

    /** 등록 가능한 비자 종류 */
    @GetMapping("/visa-types")
    public ApiResponse<List<VisaTypeResponse>> visaTypes() {
        return ApiResponse.ok(visaTypeService.getActiveVisaTypes());
    }

    /** 내 비자 등록 + 할 일 자동 생성 */
    @PostMapping("/user-visas")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<UserVisaResponse> register(@AuthenticationPrincipal LoginUser loginUser,
                                                  @Valid @RequestBody UserVisaCreateRequest request) {
        return ApiResponse.ok(userVisaService.register(loginUser.getId(), request));
    }

    @GetMapping("/user-visas")
    public ApiResponse<List<UserVisaResponse>> myVisas(@AuthenticationPrincipal LoginUser loginUser) {
        return ApiResponse.ok(userVisaService.getMyVisas(loginUser.getId()));
    }

    @GetMapping("/user-visas/{id}")
    public ApiResponse<UserVisaResponse> myVisa(@AuthenticationPrincipal LoginUser loginUser,
                                                @PathVariable Long id) {
        return ApiResponse.ok(userVisaService.getMyVisa(loginUser.getId(), id));
    }

    /** 기준일 변경 → 미완료 할 일 마감일 재계산 */
    @PutMapping("/user-visas/{id}/base-dates")
    public ApiResponse<UserVisaResponse> changeBaseDates(@AuthenticationPrincipal LoginUser loginUser,
                                                         @PathVariable Long id,
                                                         @Valid @RequestBody BaseDatesRequest request) {
        return ApiResponse.ok(userVisaService.changeBaseDates(loginUser.getId(), id, request));
    }
}
