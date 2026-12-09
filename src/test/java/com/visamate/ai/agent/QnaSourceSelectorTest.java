package com.visamate.ai.agent;

import com.visamate.source.dto.SourceDocument;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class QnaSourceSelectorTest {

    private static SourceDocument doc(long id, String title, String content) {
        return new SourceDocument(id, title, "https://example.com/" + id, content);
    }

    @Test
    @DisplayName("후보가 예산 안이면 전부 첨부하고 id 순으로 정렬한다 (캐시 접두부 고정)")
    void allWithinBudget() {
        List<SourceDocument> candidates = List.of(doc(3, "c", "은행"), doc(1, "a", "병원"), doc(2, "b", "전혀 무관"));

        List<VisaQnaAgent.Source> selected = QnaSourceSelector.select("은행 계좌", candidates, 1000, 5);

        assertThat(selected).extracting(VisaQnaAgent.Source::id).containsExactly(1L, 2L, 3L);
    }

    @Test
    @DisplayName("예산을 넘으면 키워드 점수 순으로 예산 안에서 고르고, 점수 0은 뺀다")
    void overBudgetUsesKeywordScore() {
        List<SourceDocument> candidates = List.of(
                doc(1, "은행 계좌 개설", "은행 계좌를 만들 때 필요한 것"),
                doc(2, "병원 이용", "병원 접수 방법".repeat(3)),
                doc(3, "계좌 해지", "계좌 해지 안내"),
                doc(4, "무관", "전혀 관련 없는 문서 내용"));

        List<VisaQnaAgent.Source> selected = QnaSourceSelector.select("은행 계좌 만들기", candidates, 30, 2);

        assertThat(selected).extracting(VisaQnaAgent.Source::id).containsExactly(1L, 3L);
    }

    @Test
    @DisplayName("예산보다 긴 문서는 자르지 않고 건너뛴다")
    void skipsTooLong() {
        List<SourceDocument> candidates = List.of(
                doc(1, "은행", "은행 ".repeat(100)),
                doc(2, "은행 안내", "은행 계좌"));

        List<VisaQnaAgent.Source> selected = QnaSourceSelector.select("은행 계좌", candidates, 50, 5);

        assertThat(selected).extracting(VisaQnaAgent.Source::id).containsExactly(2L);
    }

    @Test
    @DisplayName("2-gram 겹침: 조사가 달라도 맞는다")
    void overlap() {
        assertThat(TextOverlap.score("비자는 언제", "비자를 신청")).isEqualTo(1);
        assertThat(TextOverlap.score("", "아무거나")).isZero();
    }

    @Test
    @DisplayName("히라가나 읽기 검증")
    void hiragana() {
        assertThat(PhraseAgent.isHiraganaReading("すみません、おねがいします。")).isTrue();
        assertThat(PhraseAgent.isHiraganaReading("こうざをつくりたいです。ー")).isTrue();
        assertThat(PhraseAgent.isHiraganaReading("口座をつくりたいです")).isFalse();
        assertThat(PhraseAgent.isHiraganaReading("カードをつくりたいです")).isFalse();
        assertThat(PhraseAgent.isHiraganaReading("sumimasen")).isFalse();
        assertThat(PhraseAgent.isHiraganaReading("、。")).isFalse();
    }
}
