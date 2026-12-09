package com.visamate.global.init;

import com.visamate.community.dto.CommentCreateRequest;
import com.visamate.community.dto.CommentResponse;
import com.visamate.community.dto.PostDetailResponse;
import com.visamate.community.dto.PostWriteRequest;
import com.visamate.community.entity.PostCategory;
import com.visamate.community.service.CommentService;
import com.visamate.community.service.PostService;
import com.visamate.community.service.Viewer;
import com.visamate.global.exception.BusinessException;
import com.visamate.user.dto.SignupRequest;
import com.visamate.user.dto.UserResponse;
import com.visamate.user.service.UserService;
import com.visamate.visa.dto.BaseDatesRequest;
import com.visamate.visa.dto.UserVisaCreateRequest;
import com.visamate.visa.repository.VisaTypeRepository;
import com.visamate.visa.service.UserVisaService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDate;

/**
 * 로컬 개발용 데모 계정 (H2 메모리 DB라 서버를 켤 때마다 다시 만든다).
 * 워킹홀리데이 비자 1개를 오늘 기준 날짜로 등록해 타임라인·알림이 바로 보이게 한다.
 * 관리자 데모 계정(신고 처리 화면용)과 커뮤니티 샘플 글·댓글도 함께 만든다.
 *
 * ⚠ local 프로필 전용 테스트 계정이다. 실제 서비스 계정으로 쓰지 말 것.
 * 비밀번호는 소스에 두지 않는다:
 *  - 환경변수 DEMO_USER_PASSWORD / DEMO_ADMIN_PASSWORD (영문+숫자 포함 8자 이상)로 고정하거나,
 *  - 지정하지 않으면 서버를 켤 때마다 무작위로 만들어 이 로컬 콘솔 로그에만 한 번 출력한다.
 * 테스트에서는 src/test/resources/config/application.properties 로 꺼 둔다.
 */
@Slf4j
@Component
@Profile("local")
@ConditionalOnProperty(name = "visamate.demo.enabled", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
public class DemoAccountLoader {

    public static final String DEMO_EMAIL = "demo@visamate.test";
    private static final String DEMO_NICKNAME = "데모";
    public static final String ADMIN_EMAIL = "admin@visamate.test";
    private static final String ADMIN_NICKNAME = "운영자";

    /** 프로젝트 루트(서버 실행 위치)에 생기는 로컬 파일. .gitignore 대상 */
    static final String CREDENTIALS_FILE = ".demo-credentials.local";

    private static final String PASSWORD_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserService userService;
    private final UserVisaService userVisaService;
    private final VisaTypeRepository visaTypeRepository;
    private final PostService postService;
    private final CommentService commentService;
    private final Clock clock;

    @Value("${DEMO_USER_PASSWORD:}")
    private String configuredUserPassword;

    @Value("${DEMO_ADMIN_PASSWORD:}")
    private String configuredAdminPassword;

    /** 샘플 규칙 데이터(SampleDataLoader, ApplicationRunner)가 들어간 뒤에 실행된다 */
    @EventListener(ApplicationReadyEvent.class)
    public void createDemoAccount() {
        String userPassword = passwordOrRandom(configuredUserPassword);
        UserResponse user;
        try {
            user = userService.signup(new SignupRequest(DEMO_EMAIL, userPassword, DEMO_NICKNAME));
        } catch (BusinessException alreadyExists) {
            return; // 이미 있으면 (MySQL 등 영속 DB) 아무것도 하지 않는다
        }

        LocalDate today = LocalDate.now(clock);
        visaTypeRepository.findByCode("JP_WORKING_HOLIDAY").ifPresent(wh -> userVisaService.register(user.id(),
                new UserVisaCreateRequest(wh.getId(),
                        new BaseDatesRequest(today.plusDays(97), today.plusDays(97), null, null, null))));
        logCredentials("demo", DEMO_EMAIL, userPassword, configuredUserPassword);

        String adminPassword = passwordOrRandom(configuredAdminPassword);
        UserResponse admin;
        try {
            admin = userService.signup(new SignupRequest(ADMIN_EMAIL, adminPassword, ADMIN_NICKNAME));
        } catch (BusinessException alreadyExists) {
            return;
        }
        userService.grantAdmin(admin.id());
        logCredentials("admin", ADMIN_EMAIL, adminPassword, configuredAdminPassword);
        writeCredentialsFile(userPassword, adminPassword);

        createSamplePosts(new Viewer(user.id(), false), new Viewer(admin.id(), true));
    }

    /** 환경변수로 지정한 값이 있으면 그것을, 없으면 영문+숫자가 섞인 무작위 12자를 쓴다 */
    private static String passwordOrRandom(String configured) {
        if (configured != null && !configured.isBlank()) {
            return configured;
        }
        while (true) {
            StringBuilder sb = new StringBuilder(12);
            for (int i = 0; i < 12; i++) {
                sb.append(PASSWORD_CHARS.charAt(RANDOM.nextInt(PASSWORD_CHARS.length())));
            }
            String candidate = sb.toString();
            if (candidate.chars().anyMatch(Character::isLetter) && candidate.chars().anyMatch(Character::isDigit)) {
                return candidate;
            }
        }
    }

    /** 무작위로 만든 비밀번호는 이 로컬 콘솔에만 한 번 보여 준다. 환경변수로 정한 값은 출력하지 않는다. */
    /**
     * 시험해 볼 수 있도록 이번 실행의 데모 계정 정보를 로컬 파일에 적어 둔다 (서버를 켤 때마다 덮어씀).
     * 이 파일은 .gitignore 대상이라 저장소에 올라가지 않는다. local 프로필 전용.
     */
    private void writeCredentialsFile(String userPassword, String adminPassword) {
        String content = "VisaMate 로컬 데모 계정 — 서버를 켤 때마다 새로 만들어집니다. (git에 올라가지 않는 파일)\n\n"
                + "[일반 사용자]  " + DEMO_EMAIL + "  /  " + shown(userPassword, configuredUserPassword) + "\n"
                + "[관리자]       " + ADMIN_EMAIL + "  /  " + shown(adminPassword, configuredAdminPassword) + "\n";
        try {
            Files.writeString(Path.of(CREDENTIALS_FILE), content, StandardCharsets.UTF_8);
        } catch (IOException e) {
            log.warn("Could not write {}: {}", CREDENTIALS_FILE, e.getMessage());
        }
    }

    private static String shown(String password, String configured) {
        return configured != null && !configured.isBlank() ? "(환경변수로 정한 값)" : password;
    }

    private static void logCredentials(String kind, String email, String password, String configured) {
        if (configured != null && !configured.isBlank()) {
            log.info("Local {} account ready: {} (password from environment variable)", kind, email);
        } else {
            log.info("Local {} account ready: {} / {}  (random for this run; set DEMO_USER_PASSWORD or "
                    + "DEMO_ADMIN_PASSWORD to fix it)", kind, email, password);
        }
    }

    /** 커뮤니티가 비어 보이지 않게 샘플 글·댓글 ("[샘플]" 표시) */
    private void createSamplePosts(Viewer demo, Viewer admin) {
        PostDetailResponse notice = postService.create(admin, new PostWriteRequest(PostCategory.FREE,
                "[샘플] 커뮤니티 이용 안내",
                "비자 준비 경험과 정보를 자유롭게 나눠 주세요.\n\n"
                        + "- 개인정보(여권 번호, 연락처 등)는 올리지 마세요.\n"
                        + "- 비자 규정은 바뀔 수 있으니 공식 출처를 꼭 함께 확인해 주세요.\n"
                        + "- 부적절한 글은 신고해 주세요. 여러 명이 신고하면 자동으로 숨겨집니다."));
        commentService.create(demo, notice.id(), new CommentCreateRequest("안내 감사합니다!", null));

        PostDetailResponse question = postService.create(demo, new PostWriteRequest(PostCategory.QNA,
                "[샘플] 워홀 비자 신청할 때 잔고증명은 얼마나 필요한가요?",
                "다음 달에 신청하려고 하는데 잔고증명 금액 기준이 헷갈려요. 최근에 신청하신 분 계신가요?"));
        CommentResponse answer = commentService.create(admin, question.id(), new CommentCreateRequest(
                "공관마다 안내가 조금씩 다를 수 있어요. 관할 영사관 공지를 먼저 확인해 보세요.", null));
        commentService.create(demo, question.id(), new CommentCreateRequest(
                "확인해 볼게요, 감사합니다!", answer.id()));

        postService.create(demo, new PostWriteRequest(PostCategory.REVIEW,
                "[샘플] 도쿄 도착 첫 주 후기",
                "전입신고, 휴대폰 개통, 은행 계좌 개설까지 첫 주에 끝냈어요. "
                        + "구청은 오전에 가면 대기가 짧았습니다."));
        PostDetailResponse housing = postService.create(admin, new PostWriteRequest(PostCategory.HOUSING,
                "[샘플] 셰어하우스 고를 때 확인할 점",
                "초기 비용(보증금·청소비), 최소 계약 기간, 역까지 거리, 주소 등록 가능 여부를 꼭 확인하세요."));
        commentService.create(demo, housing.id(), new CommentCreateRequest("주소 등록 여부는 생각 못 했네요.", null));
        postService.create(demo, new PostWriteRequest(PostCategory.JOB,
                "[샘플] 아르바이트 구할 때 자주 쓰는 일본어",
                "면접 때 「シフトはどのくらい入れますか？」 같은 질문을 많이 받았어요."));
    }
}
