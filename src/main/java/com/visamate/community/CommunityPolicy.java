package com.visamate.community;

/**
 * 커뮤니티 운영 정책 상수 (한 곳에서 관리).
 */
public final class CommunityPolicy {

    /** 서로 다른 사용자의 대기(PENDING) 신고가 이 수에 이르면 대상을 자동으로 숨긴다 */
    public static final int AUTO_HIDE_REPORT_THRESHOLD = 3;

    /** 목록 페이지 크기 상한 */
    public static final int MAX_PAGE_SIZE = 50;

    /** 목록 미리보기 글자 수 */
    public static final int EXCERPT_LENGTH = 100;

    /** 관리자 신고 목록에서 댓글을 제목 대신 보여줄 글자 수 */
    public static final int COMMENT_TITLE_LENGTH = 50;

    private CommunityPolicy() {
    }

    public static String abbreviate(String text, int length) {
        if (text == null) {
            return null;
        }
        return text.length() <= length ? text : text.substring(0, length);
    }
}
