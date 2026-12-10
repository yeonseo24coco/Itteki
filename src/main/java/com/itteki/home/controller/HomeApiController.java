package com.itteki.home.controller;

import com.itteki.global.response.ApiResponse;
import com.itteki.home.dto.ExchangeRateResponse;
import com.itteki.home.dto.HomeSummaryResponse;
import com.itteki.home.dto.NewsResponse;
import com.itteki.home.dto.PopularPostResponse;
import com.itteki.home.service.ExchangeRateService;
import com.itteki.home.service.HomeService;
import com.itteki.home.service.NewsService;
import com.itteki.phrase.dto.PhraseResponse;
import com.itteki.user.service.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 홈 화면 위젯 API (모두 로그인 필요) */
@RestController
@RequestMapping("/api/home")
@RequiredArgsConstructor
public class HomeApiController {

    private final HomeService homeService;
    private final NewsService newsService;
    private final ExchangeRateService exchangeRateService;

    @GetMapping("/summary")
    public ApiResponse<HomeSummaryResponse> summary(@AuthenticationPrincipal LoginUser loginUser) {
        return ApiResponse.ok(homeService.getSummary(loginUser.getId()));
    }

    /** 표현이 하나도 없으면 data = null */
    @GetMapping("/phrase-of-the-day")
    public ApiResponse<PhraseResponse> phraseOfTheDay(@AuthenticationPrincipal LoginUser loginUser) {
        return ApiResponse.ok(homeService.getPhraseOfTheDay(loginUser.getId()));
    }

    @GetMapping("/popular-posts")
    public ApiResponse<List<PopularPostResponse>> popularPosts() {
        return ApiResponse.ok(homeService.getPopularPosts());
    }

    @GetMapping("/news")
    public ApiResponse<NewsResponse> news() {
        return ApiResponse.ok(newsService.getNews());
    }

    @GetMapping("/exchange-rate")
    public ApiResponse<ExchangeRateResponse> exchangeRate() {
        return ApiResponse.ok(exchangeRateService.getJpyRate());
    }
}
