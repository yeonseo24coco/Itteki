package com.visamate.phrase.dto;

import com.visamate.phrase.entity.PhraseCategory;

public record PhraseCategoryResponse(PhraseCategory code, String label, long count) {

    public static PhraseCategoryResponse of(PhraseCategory category, long count) {
        return new PhraseCategoryResponse(category, category.getLabel(), count);
    }
}
