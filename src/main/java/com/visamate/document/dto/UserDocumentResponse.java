package com.visamate.document.dto;

import com.visamate.document.entity.ApplicantCondition;
import com.visamate.document.entity.DocumentStatus;
import com.visamate.document.entity.DocumentTemplate;
import com.visamate.document.entity.UserDocument;
import com.visamate.document.service.DocumentValidity;
import com.visamate.document.service.DocumentValidityChecker;

import java.time.LocalDate;

public record UserDocumentResponse(
        Long id,
        String name,
        String issuer,
        boolean required,
        /** "병역 미필자" 같은 해당자 조건. 모두 해당이면 null */
        String conditionLabel,
        DocumentStatus status,
        LocalDate issuedDate,
        /** 발급일로부터 유효 일수. 유효기간 없는 서류면 null */
        Integer validityDays,
        /** 만료일 (발급일 + validityDays). 판정 불가·해당 없음이면 null */
        LocalDate expiresOn,
        DocumentValidity validity,
        /** 유효기간 안내 문구. NONE이면 null */
        String validityMessage
) {

    /**
     * documentTemplate, userTask가 로딩된 상태에서 호출한다. today는 Clock에서 받는다.
     */
    public static UserDocumentResponse from(UserDocument document, LocalDate today) {
        DocumentTemplate template = document.getDocumentTemplate();
        ApplicantCondition condition = template.getApplicantCondition();
        DocumentValidityChecker.Result validity = DocumentValidityChecker.check(template.getValidityDays(),
                document.getStatus(), document.getIssuedDate(), document.getUserTask().getDueDate(), today);
        return new UserDocumentResponse(
                document.getId(),
                template.getName(),
                template.getIssuer(),
                template.isRequired(),
                condition == ApplicantCondition.ALL ? null : condition.getLabel(),
                document.getStatus(),
                document.getIssuedDate(),
                template.getValidityDays(),
                validity.expiresOn(),
                validity.validity(),
                validity.message());
    }
}
