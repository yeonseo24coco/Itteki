package com.visamate.global.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    // common
    INVALID_INPUT(HttpStatus.BAD_REQUEST, "입력값이 올바르지 않습니다."),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다."),
    TOKEN_EXPIRED(HttpStatus.UNAUTHORIZED, "로그인이 만료되었습니다."),
    FORBIDDEN(HttpStatus.FORBIDDEN, "접근 권한이 없습니다."),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버 오류가 발생했습니다."),

    // user
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "사용자를 찾을 수 없습니다."),
    DUPLICATE_EMAIL(HttpStatus.CONFLICT, "이미 가입된 이메일입니다."),
    LOGIN_FAILED(HttpStatus.UNAUTHORIZED, "이메일 또는 비밀번호가 올바르지 않습니다."),
    INVALID_PASSWORD(HttpStatus.BAD_REQUEST, "비밀번호가 올바르지 않습니다."),

    // visa
    VISA_NOT_FOUND(HttpStatus.NOT_FOUND, "비자 정보를 찾을 수 없습니다."),
    VISA_TYPE_NOT_FOUND(HttpStatus.NOT_FOUND, "지원하지 않는 비자 종류입니다."),

    // task
    TASK_NOT_FOUND(HttpStatus.NOT_FOUND, "할 일을 찾을 수 없습니다."),

    // document
    DOCUMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "서류를 찾을 수 없습니다."),

    // notification
    NOTIFICATION_NOT_FOUND(HttpStatus.NOT_FOUND, "알림을 찾을 수 없습니다."),

    // phrase
    PHRASE_NOT_FOUND(HttpStatus.NOT_FOUND, "표현을 찾을 수 없습니다."),

    // community
    POST_NOT_FOUND(HttpStatus.NOT_FOUND, "게시글을 찾을 수 없습니다."),
    COMMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "댓글을 찾을 수 없습니다."),
    ALREADY_REPORTED(HttpStatus.CONFLICT, "이미 신고한 글입니다."),

    // admin (데이터 관리)
    SOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "공식 문서를 찾을 수 없습니다."),
    COUNTRY_NOT_FOUND(HttpStatus.NOT_FOUND, "국가를 찾을 수 없습니다."),
    STAGE_NOT_FOUND(HttpStatus.NOT_FOUND, "단계를 찾을 수 없습니다."),
    TASK_TEMPLATE_NOT_FOUND(HttpStatus.NOT_FOUND, "할 일 템플릿을 찾을 수 없습니다."),
    DOCUMENT_TEMPLATE_NOT_FOUND(HttpStatus.NOT_FOUND, "서류 템플릿을 찾을 수 없습니다."),
    PERIOD_NOT_FOUND(HttpStatus.NOT_FOUND, "접수 기간을 찾을 수 없습니다."),
    OFFICE_NOT_FOUND(HttpStatus.NOT_FOUND, "공관을 찾을 수 없습니다."),
    DUPLICATE_VISA_CODE(HttpStatus.CONFLICT, "이미 사용 중인 비자 코드입니다."),
    DUPLICATE_PERIOD(HttpStatus.CONFLICT, "같은 연도·회차의 접수 기간이 이미 있습니다."),
    JURISDICTION_CONFLICT(HttpStatus.CONFLICT, "다른 공관이 이미 관할하는 지역이 있습니다."),
    STAGE_IN_USE(HttpStatus.CONFLICT, "할 일 템플릿이 있는 단계는 삭제할 수 없습니다."),

    // ai
    AI_DAILY_LIMIT_EXCEEDED(HttpStatus.TOO_MANY_REQUESTS, "오늘 AI 사용 횟수를 모두 사용했습니다."),
    AI_RESPONSE_INVALID(HttpStatus.BAD_GATEWAY, "AI 응답을 처리하지 못했습니다."),
    AI_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "지금은 AI 기능을 사용할 수 없습니다. 잠시 후 다시 시도해 주세요."),
    WRITING_NOT_FOUND(HttpStatus.NOT_FOUND, "글을 찾을 수 없습니다.");

    private final HttpStatus status;
    private final String message;
}
