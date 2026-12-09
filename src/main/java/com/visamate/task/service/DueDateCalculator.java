package com.visamate.task.service;

import com.visamate.task.entity.TaskTemplate;
import com.visamate.visa.entity.BaseDates;
import com.visamate.visa.entity.BaseDateType;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * 할 일 마감일 계산. 기한 계산은 이 클래스만 맡고, AI 에이전트는 결과를 설명만 한다.
 */
@Component
public class DueDateCalculator {

    /**
     * @param baseDateType 기준일 종류
     * @param offsetDays   기준일로부터의 일수 (음수 = 기준일 이전)
     * @param baseDates    사용자의 기준일
     * @return 마감일. 기준일이 아직 없으면 null(미정)
     */
    public LocalDate calculate(BaseDateType baseDateType, int offsetDays, BaseDates baseDates) {
        if (baseDateType == null || baseDates == null) {
            return null;
        }
        LocalDate baseDate = baseDates.get(baseDateType);
        return baseDate == null ? null : baseDate.plusDays(offsetDays);
    }

    /**
     * 템플릿 규칙으로 계산. 기한 규칙이 없는 템플릿(예: 귀국 후 할 일)은 null.
     */
    public LocalDate calculate(TaskTemplate template, BaseDates baseDates) {
        if (!template.hasDueDateRule()) {
            return null;
        }
        return calculate(template.getBaseDateType(), template.getOffsetDays(), baseDates);
    }
}
