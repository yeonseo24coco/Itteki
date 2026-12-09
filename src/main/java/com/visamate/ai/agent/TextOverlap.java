package com.visamate.ai.agent;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * 임베딩 없이 쓰는 간단한 키워드 점수: 공백·문장부호를 뺀 글자 2-gram이 몇 개 겹치는지.
 * 한국어는 조사가 붙어 단어 단위 비교가 잘 안 맞으므로 2-gram을 쓴다 ("비자는" ↔ "비자를"의 "비자").
 */
public final class TextOverlap {

    private TextOverlap() {
    }

    /** question의 서로 다른 2-gram 중 text에도 있는 것의 개수 */
    public static int score(String question, String text) {
        Set<String> q = bigrams(question);
        if (q.isEmpty()) {
            return 0;
        }
        Set<String> t = bigrams(text);
        int score = 0;
        for (String gram : q) {
            if (t.contains(gram)) {
                score++;
            }
        }
        return score;
    }

    static Set<String> bigrams(String text) {
        Set<String> grams = new HashSet<>();
        if (text == null) {
            return grams;
        }
        String normalized = text.toLowerCase(Locale.ROOT).replaceAll("[\\s\\p{Punct}\\p{IsPunctuation}]+", "");
        for (int i = 0; i + 2 <= normalized.length(); i++) {
            grams.add(normalized.substring(i, i + 2));
        }
        return grams;
    }
}
