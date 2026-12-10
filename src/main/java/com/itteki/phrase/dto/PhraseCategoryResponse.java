package com.itteki.phrase.dto;

import com.itteki.phrase.entity.PhraseCategory;

public record PhraseCategoryResponse(PhraseCategory code, String label, long count) {

    public static PhraseCategoryResponse of(PhraseCategory category, long count) {
        return new PhraseCategoryResponse(category, category.getLabel(), count);
    }
}
