package com.visamate.tip.dto;

import com.visamate.tip.entity.Tip;

public record TipResponse(
        Long id,
        Long taskTemplateId,
        String title,
        String content
) {

    /** taskTemplate은 LAZY 프록시지만 id만 읽으므로 추가 쿼리가 나가지 않는다 */
    public static TipResponse from(Tip tip) {
        return new TipResponse(tip.getId(), tip.getTaskTemplate().getId(), tip.getTitle(), tip.getContent());
    }
}
