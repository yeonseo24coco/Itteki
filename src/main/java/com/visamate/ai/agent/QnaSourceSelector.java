package com.visamate.ai.agent;

import com.visamate.source.dto.SourceDocument;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Q&A 근거 문서 고르기 (임베딩 없음).
 *
 * - 후보 전체가 예산(글자 수·개수) 안이면 전부 첨부한다. 문서 조합이 질문마다 같아져 프롬프트 캐시에 잘 맞는다.
 * - 넘치면 질문과의 2-gram 겹침 점수가 높은 순으로 예산 안에서 고른다. 점수 0인 문서는 빼고,
 *   예산보다 긴 문서 하나는 건너뛴다(본문을 자르지 않는다).
 * 결과는 항상 id 오름차순 (같은 조합이면 같은 바이트 → 캐시 적중).
 */
public final class QnaSourceSelector {

    private QnaSourceSelector() {
    }

    public static List<VisaQnaAgent.Source> select(String question, List<SourceDocument> candidates,
                                                   int charBudget, int maxSources) {
        int total = candidates.stream().mapToInt(s -> s.content().length()).sum();
        List<SourceDocument> chosen;
        if (total <= charBudget && candidates.size() <= maxSources) {
            chosen = candidates;
        } else {
            record Scored(SourceDocument doc, int score) {
            }
            List<Scored> ranked = candidates.stream()
                    .map(doc -> new Scored(doc, TextOverlap.score(question, doc.title())
                            * 2 + TextOverlap.score(question, doc.content())))
                    .filter(s -> s.score() > 0)
                    .sorted(Comparator.comparingInt(Scored::score).reversed()
                            .thenComparing(s -> s.doc().id()))
                    .toList();
            chosen = new ArrayList<>();
            int used = 0;
            for (Scored scored : ranked) {
                int length = scored.doc().content().length();
                if (chosen.size() >= maxSources) {
                    break;
                }
                if (used + length > charBudget) {
                    continue;
                }
                chosen.add(scored.doc());
                used += length;
            }
        }
        return chosen.stream()
                .sorted(Comparator.comparing(SourceDocument::id))
                .map(s -> new VisaQnaAgent.Source(s.id(), s.title(), s.url(), s.content()))
                .toList();
    }
}
