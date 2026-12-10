package com.itteki.tip.controller;

import com.itteki.global.response.ApiResponse;
import com.itteki.tip.dto.TipResponse;
import com.itteki.tip.service.TipService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/tips")
@RequiredArgsConstructor
public class TipApiController {

    private final TipService tipService;

    /** GET /api/tips?taskTemplateIds=1,2,3 — 비어 있거나 없으면 [] */
    @GetMapping
    public ApiResponse<List<TipResponse>> list(@RequestParam(required = false) List<Long> taskTemplateIds) {
        return ApiResponse.ok(tipService.findByTaskTemplateIds(taskTemplateIds));
    }
}
