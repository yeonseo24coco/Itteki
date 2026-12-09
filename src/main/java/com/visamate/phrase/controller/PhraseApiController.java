package com.visamate.phrase.controller;

import com.visamate.global.response.ApiResponse;
import com.visamate.phrase.dto.FavoriteResponse;
import com.visamate.phrase.dto.PhraseCategoryResponse;
import com.visamate.phrase.dto.PhraseResponse;
import com.visamate.phrase.entity.PhraseCategory;
import com.visamate.phrase.service.PhraseService;
import com.visamate.user.service.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/phrases")
@RequiredArgsConstructor
public class PhraseApiController {

    private final PhraseService phraseService;

    @GetMapping("/categories")
    public ApiResponse<List<PhraseCategoryResponse>> categories() {
        return ApiResponse.ok(phraseService.getCategories());
    }

    /**
     * GET /api/phrases?category=BANK | ?taskTemplateIds=1,2 | ?favorite=true (하나만, 없으면 전체).
     * favorite=false는 필터 없음으로 본다.
     */
    @GetMapping
    public ApiResponse<List<PhraseResponse>> list(@AuthenticationPrincipal LoginUser loginUser,
                                                  @RequestParam(required = false) PhraseCategory category,
                                                  @RequestParam(required = false) List<Long> taskTemplateIds,
                                                  @RequestParam(defaultValue = "false") boolean favorite) {
        return ApiResponse.ok(phraseService.getPhrases(loginUser.getId(), category, taskTemplateIds, favorite));
    }

    @PutMapping("/{id}/favorite")
    public ApiResponse<FavoriteResponse> addFavorite(@AuthenticationPrincipal LoginUser loginUser,
                                                     @PathVariable Long id) {
        return ApiResponse.ok(phraseService.addFavorite(loginUser.getId(), id));
    }

    @DeleteMapping("/{id}/favorite")
    public ApiResponse<FavoriteResponse> removeFavorite(@AuthenticationPrincipal LoginUser loginUser,
                                                        @PathVariable Long id) {
        return ApiResponse.ok(phraseService.removeFavorite(loginUser.getId(), id));
    }
}
