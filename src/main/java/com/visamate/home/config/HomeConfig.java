package com.visamate.home.config;

import com.visamate.home.client.EximExchangeClient;
import com.visamate.home.client.NaverNewsClient;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

/**
 * 외부 API 클라이언트. RestClient마다 연결·응답 타임아웃을 따로 건다.
 * 테스트는 클라이언트를 직접 만들고 MockRestServiceServer에 묶은 RestClient를 넘긴다.
 */
@Configuration
@EnableConfigurationProperties(HomeProperties.class)
public class HomeConfig {

    @Bean
    public NaverNewsClient naverNewsClient(RestClient.Builder builder, HomeProperties properties) {
        HomeProperties.News news = properties.news();
        return new NaverNewsClient(build(builder, news.baseUrl(), news.timeout()), news);
    }

    @Bean
    public EximExchangeClient eximExchangeClient(RestClient.Builder builder, HomeProperties properties) {
        HomeProperties.Exchange exchange = properties.exchange();
        return new EximExchangeClient(build(builder, exchange.baseUrl(), exchange.timeout()), exchange);
    }

    private static RestClient build(RestClient.Builder builder, String baseUrl, Duration timeout) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(timeout)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(timeout);
        return builder.clone().baseUrl(baseUrl).requestFactory(factory).build();
    }
}
