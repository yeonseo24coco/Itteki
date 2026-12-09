package com.visamate.notification.entity;

/**
 * 알림을 전달하는 경로. 같은 사건(dedupKey)이라도 채널마다 한 건씩 만든다.
 * 지금은 IN_APP(홈페이지 알림함)만 생성한다.
 */
public enum NotificationChannel {
    IN_APP,
    /** 메일 발송용 (아직 생성하지 않음) */
    EMAIL
}
