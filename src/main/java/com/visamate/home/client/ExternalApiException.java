package com.visamate.home.client;

/**
 * 외부 API 호출 실패. 메시지에 요청 URL(인증키 포함 가능)·응답 원문을 넣지 않는다.
 */
public class ExternalApiException extends RuntimeException {

    public ExternalApiException(String message) {
        super(message);
    }

    /** 원인 예외의 메시지는 URL을 담을 수 있으므로 클래스 이름만 남긴다 */
    public static ExternalApiException of(String api, Exception cause) {
        return new ExternalApiException(api + " 호출 실패: " + cause.getClass().getSimpleName());
    }
}
