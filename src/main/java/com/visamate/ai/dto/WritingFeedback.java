package com.visamate.ai.dto;

import java.util.List;

/** 첨삭 결과. WritingDraft.feedbackJson에 이 형태로 저장한다 */
public record WritingFeedback(String summary, List<String> strengths, List<Improvement> improvements) {

    public record Improvement(String point, String suggestion) {
    }
}
