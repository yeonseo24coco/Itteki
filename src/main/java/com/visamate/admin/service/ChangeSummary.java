package com.visamate.admin.service;

import java.lang.reflect.RecordComponent;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.StringJoiner;

/**
 * 변경 이력 요약 문장을 만든다. 수정 전·후 응답 record를 비교해 바뀐 필드만 "필드: A → B"로 이어 붙인다.
 * 80자를 넘는 문자열(본문 등)은 값 대신 길이만 적는다. 파생·집계 필드와 id·시각은 비교하지 않는다.
 */
final class ChangeSummary {

    private static final int LONG_TEXT = 80;
    private static final Set<String> IGNORED = Set.of("id", "createdAt", "updatedAt", "contentLength", "sample",
            "userVisaCount", "taskTemplateCount", "userTaskCount", "documents", "visaTypeName", "stageName",
            "countryName", "baseDateLabel", "applicantConditionLabel");

    private ChangeSummary() {
    }

    static String diff(Record before, Record after) {
        StringJoiner joiner = new StringJoiner("; ");
        try {
            for (RecordComponent component : before.getClass().getRecordComponents()) {
                if (IGNORED.contains(component.getName())) {
                    continue;
                }
                Object oldValue = component.getAccessor().invoke(before);
                Object newValue = component.getAccessor().invoke(after);
                if (!Objects.equals(oldValue, newValue)) {
                    joiner.add(component.getName() + ": " + format(oldValue) + " → " + format(newValue));
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        return joiner.length() == 0 ? "변경 없음" : joiner.toString();
    }

    private static String format(Object value) {
        if (value == null) {
            return "(없음)";
        }
        if (value instanceof String text) {
            return text.length() > LONG_TEXT ? text.length() + "자" : text;
        }
        if (value instanceof List<?> list) {
            return list.isEmpty() ? "[]" : list.stream().map(ChangeSummary::formatElement)
                    .collect(java.util.stream.Collectors.joining(", ", "[", "]"));
        }
        return value.toString();
    }

    /** record 원소는 code가 있으면 code만 (예: 관할 지역 SEOUL) */
    private static String formatElement(Object element) {
        if (element instanceof Record record) {
            for (RecordComponent component : record.getClass().getRecordComponents()) {
                if (component.getName().equals("code")) {
                    try {
                        return String.valueOf(component.getAccessor().invoke(record));
                    } catch (ReflectiveOperationException e) {
                        throw new IllegalStateException(e);
                    }
                }
            }
        }
        return String.valueOf(element);
    }
}
