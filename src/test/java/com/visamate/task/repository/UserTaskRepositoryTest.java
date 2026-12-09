package com.visamate.task.repository;

import com.visamate.document.entity.ApplicantCondition;
import com.visamate.document.entity.DocumentStatus;
import com.visamate.document.entity.DocumentTemplate;
import com.visamate.global.config.JpaAuditingConfig;
import com.visamate.task.entity.TaskStatus;
import com.visamate.task.entity.TaskTemplate;
import com.visamate.task.entity.UserTask;
import com.visamate.user.entity.Region;
import com.visamate.user.entity.User;
import com.visamate.visa.entity.BaseDateType;
import com.visamate.visa.entity.BaseDates;
import com.visamate.visa.entity.Country;
import com.visamate.visa.entity.Office;
import com.visamate.visa.entity.Stage;
import com.visamate.visa.entity.UserVisa;
import com.visamate.visa.entity.VisaType;
import com.visamate.visa.repository.OfficeRepository;
import jakarta.persistence.EntityManager;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import(JpaAuditingConfig.class)
class UserTaskRepositoryTest {

    @Autowired EntityManager em;
    @Autowired UserTaskRepository userTaskRepository;
    @Autowired OfficeRepository officeRepository;

    Country japan;
    UserVisa userVisa;
    TaskTemplate applyTemplate;
    TaskTemplate moveInTemplate;
    DocumentTemplate passport;
    DocumentTemplate militaryPermit;

    @BeforeEach
    void setUp() {
        japan = persist(Country.create("JP", "일본"));
        VisaType wh = persist(VisaType.create(japan, "JP_WORKING_HOLIDAY", "일본 워킹홀리데이", null, 1));
        Stage prepare = persist(Stage.create(wh, "신청 준비", 1));
        Stage settle = persist(Stage.create(wh, "현지 정착", 4));

        // 일부러 정렬 순서와 반대로 저장해서 order by를 검증한다
        moveInTemplate = persist(TaskTemplate.create(wh, settle, "전입신고", null, BaseDateType.ENTRY, 14, 1));
        applyTemplate = persist(TaskTemplate.create(wh, prepare, "비자 신청서 작성", null, BaseDateType.DEPARTURE, -60, 1));
        passport = persist(DocumentTemplate.create(applyTemplate, "여권", null, "외교부", null, ApplicantCondition.ALL, true, 1));
        militaryPermit = persist(DocumentTemplate.create(applyTemplate, "국외여행허가서", null, "병무청", null,
                ApplicantCondition.MILITARY_NOT_COMPLETED, true, 2));

        User user = persist(User.create("test@example.com", "{noop}pw", "tester"));
        userVisa = persist(UserVisa.create(user, wh, null, new BaseDates(LocalDate.of(2027, 4, 1), null, null, null, null)));
    }

    @Test
    @DisplayName("할 일 저장 시 서류가 cascade로 함께 저장되고, 타임라인은 단계 순서로 서류까지 fetch join 된다")
    void timelineFetchJoin() {
        UserTask apply = UserTask.create(userVisa, applyTemplate, LocalDate.of(2027, 1, 31));
        apply.addDocument(passport);
        apply.addDocument(militaryPermit);
        UserTask moveIn = UserTask.create(userVisa, moveInTemplate, null);
        userTaskRepository.saveAll(List.of(moveIn, apply));
        em.flush();
        em.clear();

        List<UserTask> timeline = userTaskRepository.findTimeline(userVisa.getId());

        assertThat(timeline).extracting(t -> t.getTaskTemplate().getTitle())
                .containsExactly("비자 신청서 작성", "전입신고");
        UserTask first = timeline.get(0);
        assertThat(Hibernate.isInitialized(first.getDocuments())).isTrue();
        assertThat(first.getDocuments()).hasSize(2)
                .allSatisfy(d -> assertThat(d.getStatus()).isEqualTo(DocumentStatus.NOT_READY));
        assertThat(timeline.get(1).getDueDate()).isNull();
    }

    @Test
    @DisplayName("변경 감지: 완료한 할 일은 reschedule 해도 기한이 바뀌지 않는다")
    void dirtyCheckingAndReschedule() {
        UserTask open = userTaskRepository.save(UserTask.create(userVisa, moveInTemplate, null));
        UserTask done = userTaskRepository.save(UserTask.create(userVisa, applyTemplate, LocalDate.of(2027, 1, 31)));
        done.complete(LocalDateTime.of(2027, 1, 10, 9, 0));
        em.flush();
        em.clear();

        List<UserTask> targets = userTaskRepository.findOpenByUserVisaId(
                userVisa.getId(), EnumSet.of(TaskStatus.DONE, TaskStatus.SKIPPED));
        assertThat(targets).extracting(UserTask::getId).containsExactly(open.getId());

        targets.forEach(t -> t.reschedule(LocalDate.of(2027, 4, 15)));
        em.flush();
        em.clear();

        assertThat(em.find(UserTask.class, open.getId()).getDueDate()).isEqualTo(LocalDate.of(2027, 4, 15));
        assertThat(em.find(UserTask.class, done.getId()).getDueDate()).isEqualTo(LocalDate.of(2027, 1, 31));
    }

    @Test
    @DisplayName("기준일이 전부 비어 있어도 다시 읽었을 때 BaseDates는 null이 아니다")
    void emptyEmbeddedBaseDates() {
        UserVisa empty = persist(UserVisa.create(userVisa.getUser(), userVisa.getVisaType(), null, null));
        em.flush();
        em.clear();

        UserVisa found = em.find(UserVisa.class, empty.getId());
        assertThat(found.getBaseDates()).isNotNull();
        assertThat(found.getBaseDates().get(BaseDateType.DEPARTURE)).isNull();
        assertThat(found.changeBaseDates(BaseDates.empty())).isFalse();
    }

    @Test
    @DisplayName("값 타입 컬렉션 join으로 거주지 관할 공관을 찾는다")
    void officeByRegion() {
        Office seoul = Office.create(japan, "주한일본대사관", null, null, null);
        seoul.changeJurisdictions(Set.of(Region.SEOUL, Region.GYEONGGI));
        Office busan = Office.create(japan, "주부산일본총영사관", null, null, null);
        busan.changeJurisdictions(Set.of(Region.BUSAN, Region.ULSAN));
        persist(seoul);
        persist(busan);
        em.flush();
        em.clear();

        assertThat(officeRepository.findByCountryAndRegion(japan.getId(), Region.ULSAN))
                .get().extracting(Office::getName).isEqualTo("주부산일본총영사관");
        assertThat(officeRepository.findByCountryAndRegion(japan.getId(), Region.JEJU)).isEmpty();
    }

    private <T> T persist(T entity) {
        em.persist(entity);
        return entity;
    }
}
