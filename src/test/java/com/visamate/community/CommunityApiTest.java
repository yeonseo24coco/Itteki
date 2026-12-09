package com.visamate.community;

import com.jayway.jsonpath.JsonPath;
import com.visamate.community.service.ReportCreatedEvent;
import com.visamate.user.dto.SignupRequest;
import com.visamate.user.dto.UserResponse;
import com.visamate.user.service.CustomUserDetailsService;
import com.visamate.user.service.LoginUser;
import com.visamate.user.service.UserService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 커뮤니티(M7): 게시글·좋아요·댓글·신고·자동 숨김·관리자 신고 처리.
 * 목록 N+1 확인을 위해 Hibernate 통계를 켠다 (테스트 전용 속성).
 */
@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@AutoConfigureMockMvc
@Transactional
@RecordApplicationEvents
class CommunityApiTest {

    @Autowired MockMvc mockMvc;
    @Autowired UserService userService;
    @Autowired CustomUserDetailsService userDetailsService;
    @Autowired EntityManager entityManager;
    @Autowired EntityManagerFactory entityManagerFactory;
    @Autowired ApplicationEvents events;

    RequestPostProcessor me;
    RequestPostProcessor other;
    RequestPostProcessor admin;

    @BeforeEach
    void setUp() {
        me = login("me@example.com", "글쓴이");
        other = login("other@example.com", "다른사람");
        UserResponse adminUser = userService.signup(new SignupRequest("admin@example.com", "password123", "관리자"));
        userService.grantAdmin(adminUser.id());
        admin = user((LoginUser) userDetailsService.loadUserByUsername("admin@example.com"));
    }

    @Test
    @DisplayName("글 작성·조회(조회수)·수정·삭제와 권한: 남의 글 수정 403, 삭제된 글 404")
    void postCrud() throws Exception {
        long postId = createPost(me, "QNA", "잔고증명 질문", "얼마나 필요한가요?");

        mockMvc.perform(get("/api/posts/{id}", postId).with(me))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.categoryLabel").value("질문"))
                .andExpect(jsonPath("$.data.authorNickname").value("글쓴이"))
                .andExpect(jsonPath("$.data.mine").value(true))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.viewCount").value(1))
                .andExpect(jsonPath("$.data.edited").value(false))
                .andExpect(jsonPath("$.data.authorId").doesNotExist());
        mockMvc.perform(get("/api/posts/{id}", postId).with(other))
                .andExpect(jsonPath("$.data.mine").value(false))
                .andExpect(jsonPath("$.data.viewCount").value(2));

        String body = """
                {"category": "FREE", "title": "수정한 제목", "content": "수정한 본문"}
                """;
        mockMvc.perform(put("/api/posts/{id}", postId).with(other).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
        mockMvc.perform(put("/api/posts/{id}", postId).with(me).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("수정한 제목"))
                .andExpect(jsonPath("$.data.category").value("FREE"))
                .andExpect(jsonPath("$.data.edited").value(true))
                .andExpect(jsonPath("$.data.viewCount").value(2));

        mockMvc.perform(post("/api/posts").with(me).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"category\": \"FREE\", \"title\": \" \", \"content\": \"x\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));

        mockMvc.perform(delete("/api/posts/{id}", postId).with(other)).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/posts/{id}", postId).with(me)).andExpect(status().isOk());
        mockMvc.perform(get("/api/posts/{id}", postId).with(me))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("POST_NOT_FOUND"));
        mockMvc.perform(get("/api/posts").with(me))
                .andExpect(jsonPath("$.data.items[*].id", not(hasItem((int) postId))));
    }

    @Test
    @DisplayName("목록: ACTIVE만 최신순, 카테고리·검색어(제목·본문) 필터, 발췌 100자, hasNext")
    void list() throws Exception {
        long first = createPost(me, "FREE", "첫 글", "가".repeat(150));
        long second = createPost(other, "REVIEW", "도쿄 후기", "Shibuya 근처 셰어하우스");
        long third = createPost(me, "REVIEW", "오사카 후기", "본문 100%_완료");

        mockMvc.perform(get("/api/posts").param("size", "50").with(me))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[?(@.id == %d)].excerpt".formatted(first)).value("가".repeat(100)))
                .andExpect(jsonPath("$.data.items[?(@.id == %d)].mine".formatted(second)).value(false))
                .andExpect(jsonPath("$.data.items[?(@.id == %d)].categoryLabel".formatted(third)).value("후기"));
        mockMvc.perform(get("/api/posts").param("category", "REVIEW").param("size", "50").with(me))
                .andExpect(jsonPath("$.data.items[*].category", not(hasItem("FREE"))))
                .andExpect(jsonPath("$.data.items[*].id", hasItems((int) second, (int) third)));
        mockMvc.perform(get("/api/posts").param("q", "shibuya").with(me))
                .andExpect(jsonPath("$.data.items[*].id", contains((int) second)));
        mockMvc.perform(get("/api/posts").param("q", "100%_").with(me))
                .andExpect(jsonPath("$.data.items[*].id", contains((int) third)));
        mockMvc.perform(get("/api/posts").param("q", "후기").with(me))
                .andExpect(jsonPath("$.data.items[*].id", contains((int) third, (int) second)));
        mockMvc.perform(get("/api/posts").param("q", "후기").param("size", "1").with(me))
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.hasNext").value(true));
        mockMvc.perform(get("/api/posts/categories").with(me))
                .andExpect(jsonPath("$.data[0].code").value("FREE"))
                .andExpect(jsonPath("$.data[0].label").value("자유"));
    }

    @Test
    @DisplayName("좋아요는 멱등: 두 번 눌러도 1, 취소도 두 번 해도 한 번만 줄어든다")
    void likeIsIdempotent() throws Exception {
        long postId = createPost(me, "FREE", "좋아요 테스트", "본문");

        mockMvc.perform(put("/api/posts/{id}/like", postId).with(other))
                .andExpect(jsonPath("$.data.liked").value(true))
                .andExpect(jsonPath("$.data.likeCount").value(1));
        mockMvc.perform(put("/api/posts/{id}/like", postId).with(other))
                .andExpect(jsonPath("$.data.likeCount").value(1));
        mockMvc.perform(put("/api/posts/{id}/like", postId).with(me))
                .andExpect(jsonPath("$.data.likeCount").value(2));
        mockMvc.perform(get("/api/posts/{id}", postId).with(other))
                .andExpect(jsonPath("$.data.liked").value(true))
                .andExpect(jsonPath("$.data.likeCount").value(2));

        mockMvc.perform(delete("/api/posts/{id}/like", postId).with(other))
                .andExpect(jsonPath("$.data.liked").value(false))
                .andExpect(jsonPath("$.data.likeCount").value(1));
        mockMvc.perform(delete("/api/posts/{id}/like", postId).with(other))
                .andExpect(jsonPath("$.data.likeCount").value(1));
        mockMvc.perform(get("/api/posts/{id}", postId).with(other))
                .andExpect(jsonPath("$.data.liked").value(false))
                .andExpect(jsonPath("$.data.likeCount").value(1));
        mockMvc.perform(get("/api/posts").with(other))
                .andExpect(jsonPath("$.data.items[?(@.id == %d)].likeCount".formatted(postId)).value(1));
    }

    @Test
    @DisplayName("댓글 트리(1단계)·삭제 표시·commentCount, 수정·삭제 권한")
    void commentTree() throws Exception {
        long postId = createPost(me, "QNA", "댓글 테스트", "본문");
        long otherPostId = createPost(other, "QNA", "다른 글", "본문");

        long top1 = createComment(me, postId, "첫 댓글", null);
        long reply1 = createComment(other, postId, "답글", top1);
        // 대댓글에 단 답글 → 원 댓글(top1)에 붙는다
        long reply2 = createComment(me, postId, "답글의 답글", reply1);
        long top2 = createComment(other, postId, "두 번째 댓글", null);

        mockMvc.perform(get("/api/posts/{id}", postId).with(me)).andExpect(jsonPath("$.data.commentCount").value(4));
        mockMvc.perform(get("/api/posts/{id}/comments", postId).with(me))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].id", contains((int) top1, (int) top2)))
                .andExpect(jsonPath("$.data[0].mine").value(true))
                .andExpect(jsonPath("$.data[0].replies[*].id", contains((int) reply1, (int) reply2)))
                .andExpect(jsonPath("$.data[0].replies[0].authorNickname").value("다른사람"))
                .andExpect(jsonPath("$.data[0].replies[0].mine").value(false))
                .andExpect(jsonPath("$.data[1].replies", hasSize(0)));

        // 다른 글의 댓글을 부모로 지정할 수 없다
        mockMvc.perform(post("/api/posts/{id}/comments", otherPostId).with(me).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\": \"x\", \"parentId\": %d}".formatted(top1)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("COMMENT_NOT_FOUND"));

        mockMvc.perform(put("/api/comments/{id}", top1).with(other).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\": \"남의 댓글 수정\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/comments/{id}", top1).with(me).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\": \"고친 댓글\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").value("고친 댓글"));

        mockMvc.perform(delete("/api/comments/{id}", top2).with(me)).andExpect(status().isForbidden());
        // 답글이 남은 댓글 삭제 → 자리는 남고 내용은 null
        mockMvc.perform(delete("/api/comments/{id}", top1).with(me)).andExpect(status().isOk());
        // 관리자는 남의 댓글도 삭제 → 답글 없는 삭제 댓글은 목록에서 빠진다
        mockMvc.perform(delete("/api/comments/{id}", top2).with(admin)).andExpect(status().isOk());
        mockMvc.perform(delete("/api/comments/{id}", top2).with(admin)).andExpect(status().isNotFound());

        mockMvc.perform(get("/api/posts/{id}/comments", postId).with(other))
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].id").value((int) top1))
                .andExpect(jsonPath("$.data[0].deleted").value(true))
                .andExpect(jsonPath("$.data[0].content").value(nullValue()))
                .andExpect(jsonPath("$.data[0].replies", hasSize(2)));
        mockMvc.perform(get("/api/posts/{id}", postId).with(me)).andExpect(jsonPath("$.data.commentCount").value(2));
    }

    @Test
    @DisplayName("신고: 2명까지는 유지, 서로 다른 3명이 신고하면 자동 숨김(작성자·관리자만 보임). 중복 409·자기 글 400·없는 대상 404")
    void reportAutoHidesPost() throws Exception {
        long postId = createPost(me, "FREE", "신고될 글", "광고");
        RequestPostProcessor r1 = login("r1@example.com", "신고자1");
        RequestPostProcessor r2 = login("r2@example.com", "신고자2");
        RequestPostProcessor r3 = login("r3@example.com", "신고자3");

        report(r1, "POST", postId, "SPAM", "광고 글입니다").andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").isNumber());
        report(r1, "POST", postId, "ABUSE", null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("ALREADY_REPORTED"));
        report(me, "POST", postId, "SPAM", null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
        report(r1, "POST", 999_999L, "SPAM", null)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("POST_NOT_FOUND"));
        report(r2, "POST", postId, "ABUSE", null).andExpect(status().isCreated());

        // 2명 → 그대로
        mockMvc.perform(get("/api/posts/{id}", postId).with(other))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));

        report(r3, "POST", postId, "SPAM", null).andExpect(status().isCreated());

        mockMvc.perform(get("/api/posts/{id}", postId).with(other))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("POST_NOT_FOUND"));
        mockMvc.perform(get("/api/posts").with(other))
                .andExpect(jsonPath("$.data.items[*].id", not(hasItem((int) postId))));
        mockMvc.perform(get("/api/posts/{id}", postId).with(me))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("HIDDEN"));
        mockMvc.perform(get("/api/posts/{id}", postId).with(admin)).andExpect(status().isOk());
        mockMvc.perform(get("/api/posts/{id}/comments", postId).with(other)).andExpect(status().isNotFound());

        assertThat(events.stream(ReportCreatedEvent.class)).hasSize(3);
        mockMvc.perform(get("/api/reports/reasons").with(me))
                .andExpect(jsonPath("$.data[*].code", contains("SPAM", "ABUSE", "ADULT", "FALSE_INFO", "ETC")));
    }

    @Test
    @DisplayName("댓글도 3명 신고 시 숨김: 자리는 남고 hidden=true, content=null")
    void reportAutoHidesComment() throws Exception {
        long postId = createPost(me, "FREE", "글", "본문");
        long commentId = createComment(other, postId, "나쁜 댓글", null);
        for (int i = 1; i <= 3; i++) {
            report(login("c" + i + "@example.com", "신고자" + i), "COMMENT", commentId, "ABUSE", null)
                    .andExpect(status().isCreated());
        }
        mockMvc.perform(get("/api/posts/{id}/comments", postId).with(me))
                .andExpect(jsonPath("$.data[0].hidden").value(true))
                .andExpect(jsonPath("$.data[0].deleted").value(false))
                .andExpect(jsonPath("$.data[0].content").value(nullValue()));
        // 숨겨진 댓글은 더 신고할 수 없다
        report(me, "COMMENT", commentId, "ABUSE", null).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("관리자: 대상별로 묶은 신고 목록, HIDE → ACCEPTED, RESTORE → REJECTED. 일반 사용자는 403")
    void adminResolve() throws Exception {
        long postId = createPost(me, "FREE", "문제 글", "문제 본문");
        long commentId = createComment(me, postId, "문제 댓글입니다", null);
        RequestPostProcessor r1 = login("r1@example.com", "신고자1");
        RequestPostProcessor r2 = login("r2@example.com", "신고자2");
        report(r1, "COMMENT", commentId, "FALSE_INFO", null).andExpect(status().isCreated());
        report(r1, "POST", postId, "SPAM", "광고").andExpect(status().isCreated());
        report(r2, "POST", postId, "ABUSE", "욕설").andExpect(status().isCreated());
        report(other, "POST", postId, "SPAM", null).andExpect(status().isCreated()); // 3명 → 자동 숨김

        mockMvc.perform(get("/api/admin/reports").with(me))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
        mockMvc.perform(post("/api/admin/reports/resolve").with(me).contentType(MediaType.APPLICATION_JSON)
                        .content(resolveBody("POST", postId, "RESTORE")))
                .andExpect(status().isForbidden());

        String postPath = "$.data.items[?(@.targetType == 'POST' && @.targetId == %d)]".formatted(postId);
        String commentPath = "$.data.items[?(@.targetType == 'COMMENT' && @.targetId == %d)]".formatted(commentId);
        mockMvc.perform(get("/api/admin/reports").with(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(2)))
                .andExpect(jsonPath("$.data.hasNext").value(false))
                .andExpect(jsonPath(postPath + ".reportCount").value(3))
                .andExpect(jsonPath(postPath + ".reasons.SPAM").value(2))
                .andExpect(jsonPath(postPath + ".reasons.ABUSE").value(1))
                .andExpect(jsonPath(postPath + ".details[*]").value(hasItems("광고", "욕설")))
                .andExpect(jsonPath(postPath + ".title").value("문제 글"))
                .andExpect(jsonPath(postPath + ".content").value("문제 본문"))
                .andExpect(jsonPath(postPath + ".authorNickname").value("글쓴이"))
                .andExpect(jsonPath(postPath + ".targetStatus").value("HIDDEN"))
                .andExpect(jsonPath(postPath + ".postId").value((int) postId))
                .andExpect(jsonPath(postPath + ".aiSummary").value(hasItem(nullValue())))
                .andExpect(jsonPath(commentPath + ".postId").value((int) postId))
                .andExpect(jsonPath(commentPath + ".title").value("문제 댓글입니다"))
                .andExpect(jsonPath(commentPath + ".targetStatus").value("ACTIVE"));

        // 자동 숨김된 글을 복구 → 신고 REJECTED
        mockMvc.perform(post("/api/admin/reports/resolve").with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(resolveBody("POST", postId, "RESTORE")))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/posts/{id}", postId).with(other))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));

        // 댓글 숨김 → 신고 ACCEPTED
        mockMvc.perform(post("/api/admin/reports/resolve").with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(resolveBody("COMMENT", commentId, "HIDE")))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/posts/{id}/comments", postId).with(other))
                .andExpect(jsonPath("$.data[0].hidden").value(true));

        mockMvc.perform(get("/api/admin/reports").with(admin))
                .andExpect(jsonPath("$.data.items", hasSize(0)));
        mockMvc.perform(get("/api/admin/reports").param("status", "REJECTED").with(admin))
                .andExpect(jsonPath("$.data.items[*].targetType", contains("POST")))
                .andExpect(jsonPath("$.data.items[0].reportCount").value(3))
                .andExpect(jsonPath("$.data.items[0].targetStatus").value("ACTIVE"));
        mockMvc.perform(get("/api/admin/reports").param("status", "ACCEPTED").with(admin))
                .andExpect(jsonPath("$.data.items[*].targetType", contains("COMMENT")))
                .andExpect(jsonPath("$.data.items[0].targetStatus").value("HIDDEN"));

        // 관리자는 남의 글도 삭제
        mockMvc.perform(delete("/api/posts/{id}", postId).with(admin)).andExpect(status().isOk());
        mockMvc.perform(get("/api/posts/{id}", postId).with(admin)).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("목록·댓글 조회는 작성자 수와 무관하게 쿼리 수가 일정하다 (N+1 없음)")
    void noNPlusOne() throws Exception {
        long postId = 0;
        for (int i = 0; i < 5; i++) {
            RequestPostProcessor writer = login("w" + i + "@example.com", "작성자" + i);
            postId = createPost(writer, "FREE", "글 " + i, "본문 " + i);
            createComment(writer, postId, "댓글 " + i, null);
            createComment(login("cw" + i + "@example.com", "댓글러" + i), postId, "댓글 b" + i, null);
        }
        entityManager.flush();
        entityManager.clear();

        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        mockMvc.perform(get("/api/posts").with(me))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].authorNickname").value("작성자4"));
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);

        entityManager.clear();
        statistics.clear();
        mockMvc.perform(get("/api/posts/{id}/comments", postId).with(me))
                .andExpect(jsonPath("$.data", hasSize(2)));
        assertThat(statistics.getPrepareStatementCount()).isLessThanOrEqualTo(2);
    }

    private long createPost(RequestPostProcessor who, String category, String title, String content) throws Exception {
        String response = mockMvc.perform(post("/api/posts").with(who).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"category": "%s", "title": "%s", "content": "%s"}
                                """.formatted(category, title, content)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.likeCount").value(0))
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(response, "$.data.id")).longValue();
    }

    private long createComment(RequestPostProcessor who, long postId, String content, Long parentId) throws Exception {
        String response = mockMvc.perform(post("/api/posts/{id}/comments", postId).with(who)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\": \"%s\", \"parentId\": %s}".formatted(content, parentId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.mine").value(true))
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(response, "$.data.id")).longValue();
    }

    private ResultActions report(RequestPostProcessor who, String type, long targetId, String reason, String detail)
            throws Exception {
        String detailJson = detail == null ? "null" : "\"" + detail + "\"";
        return mockMvc.perform(post("/api/reports").with(who).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"targetType": "%s", "targetId": %d, "reason": "%s", "detail": %s}
                        """.formatted(type, targetId, reason, detailJson)));
    }

    private static String resolveBody(String type, long targetId, String action) {
        return """
                {"targetType": "%s", "targetId": %d, "action": "%s"}
                """.formatted(type, targetId, action);
    }

    private RequestPostProcessor login(String email, String nickname) {
        userService.signup(new SignupRequest(email, "password123", nickname));
        return user((LoginUser) userDetailsService.loadUserByUsername(email));
    }
}
