package com.visamate.source.dto;

import com.visamate.source.entity.OfficialSource;

/** 다른 모듈(ai)에 넘기는 근거 문서 값 (엔티티를 모듈 밖으로 내보내지 않는다) */
public record SourceDocument(Long id, String title, String url, String content) {

    public static SourceDocument from(OfficialSource source) {
        return new SourceDocument(source.getId(), source.getTitle(), source.getUrl(), source.getContent());
    }
}
