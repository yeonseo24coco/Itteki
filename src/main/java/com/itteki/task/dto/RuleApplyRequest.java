package com.itteki.task.dto;

public record RuleApplyRequest(Boolean confirm) {

    public boolean confirmed() {
        return Boolean.TRUE.equals(confirm);
    }
}
