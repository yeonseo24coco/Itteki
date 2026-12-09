package com.visamate.phrase.dto;

import com.visamate.phrase.entity.Phrase;
import com.visamate.phrase.entity.PhraseCategory;

public record PhraseResponse(
        Long id,
        PhraseCategory category,
        String categoryLabel,
        String situation,
        String korean,
        String japanese,
        String reading,
        /** 관련 할 일 템플릿 id. 없으면 null */
        Long taskTemplateId,
        /** 로그인 사용자의 즐겨찾기 여부 */
        boolean favorite
) {

    /** taskTemplate은 LAZY 프록시지만 id만 읽으므로 추가 쿼리가 나가지 않는다 */
    public static PhraseResponse from(Phrase phrase, boolean favorite) {
        return new PhraseResponse(
                phrase.getId(),
                phrase.getCategory(),
                phrase.getCategory().getLabel(),
                phrase.getSituation(),
                phrase.getKorean(),
                phrase.getJapanese(),
                phrase.getReading(),
                phrase.getTaskTemplate() == null ? null : phrase.getTaskTemplate().getId(),
                favorite);
    }
}
