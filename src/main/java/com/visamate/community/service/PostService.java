package com.visamate.community.service;

import com.visamate.community.CommunityPolicy;
import com.visamate.community.dto.CodeLabelResponse;
import com.visamate.community.dto.LikeResponse;
import com.visamate.community.dto.PostDetailResponse;
import com.visamate.community.dto.PostListResponse;
import com.visamate.community.dto.PostSummaryResponse;
import com.visamate.community.dto.PostWriteRequest;
import com.visamate.community.entity.Post;
import com.visamate.community.entity.PostCategory;
import com.visamate.community.entity.PostLike;
import com.visamate.community.entity.PostStatus;
import com.visamate.community.repository.PostLikeRepository;
import com.visamate.community.repository.PostRepository;
import com.visamate.global.exception.BusinessException;
import com.visamate.global.exception.ErrorCode;
import com.visamate.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * 게시글·좋아요. 카운트는 PostRepository의 벌크 update로만 바꾼다 (그 뒤 영속성 컨텍스트가 비워지므로
 * 이미 읽어 둔 엔티티 값 + 증감분, 또는 스칼라 조회로 응답을 만든다).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PostService {

    private final PostRepository postRepository;
    private final PostLikeRepository postLikeRepository;
    private final UserService userService;
    private final Clock clock;

    /** ACTIVE만 최신순. q는 제목·본문 부분 일치(대소문자 무시) */
    public PostListResponse getList(Viewer viewer, PostCategory category, String q, int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0),
                Math.min(Math.max(size, 1), CommunityPolicy.MAX_PAGE_SIZE));
        Slice<Post> slice = postRepository.search(PostStatus.ACTIVE, category, likePattern(q), pageable);
        return new PostListResponse(
                slice.getContent().stream().map(post -> PostSummaryResponse.of(post, viewer.id())).toList(),
                slice.hasNext());
    }

    public List<CodeLabelResponse> getCategories() {
        return Arrays.stream(PostCategory.values())
                .map(category -> new CodeLabelResponse(category.name(), category.getLabel()))
                .toList();
    }

    /** 상세 + 조회수 1 증가 (벌크). HIDDEN은 작성자·관리자만, DELETED는 모두 404 */
    @Transactional
    public PostDetailResponse getDetail(Viewer viewer, Long postId) {
        Post post = getReadablePost(postId, viewer);
        boolean liked = postLikeRepository.existsByPostIdAndUserId(postId, viewer.id());
        postRepository.incrementViewCount(postId);
        return PostDetailResponse.of(post, viewer.id(), liked, post.getLikeCount(), post.getCommentCount(),
                post.getViewCount() + 1);
    }

    @Transactional
    public PostDetailResponse create(Viewer viewer, PostWriteRequest request) {
        Post post = postRepository.save(Post.create(userService.getUserEntity(viewer.id()),
                request.category(), request.title(), request.content()));
        return PostDetailResponse.of(post, viewer.id(), false, 0, 0, 0);
    }

    /** 작성자만 (숨김 상태여도 작성자는 고칠 수 있다) */
    @Transactional
    public PostDetailResponse update(Viewer viewer, Long postId, PostWriteRequest request) {
        Post post = getReadablePost(postId, viewer);
        if (!post.isWrittenBy(viewer.id())) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        post.edit(request.category(), request.title(), request.content(), LocalDateTime.now(clock));
        postRepository.flush(); // updatedAt 반영
        boolean liked = postLikeRepository.existsByPostIdAndUserId(postId, viewer.id());
        return PostDetailResponse.of(post, viewer.id(), liked, post.getLikeCount(), post.getCommentCount(),
                post.getViewCount());
    }

    /** 작성자 또는 관리자. 소프트 삭제 */
    @Transactional
    public void delete(Viewer viewer, Long postId) {
        Post post = getReadablePost(postId, viewer);
        if (!post.isWrittenBy(viewer.id()) && !viewer.admin()) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        post.delete();
    }

    /** 멱등: 이미 눌렀으면 그대로. 중복 행은 사전 확인 + (post, user) 유니크 제약으로 막는다 */
    @Transactional
    public LikeResponse like(Viewer viewer, Long postId) {
        Post post = getReadablePost(postId, viewer);
        if (!postLikeRepository.existsByPostIdAndUserId(postId, viewer.id())) {
            postLikeRepository.save(PostLike.create(post, userService.getUserEntity(viewer.id())));
            postRepository.incrementLikeCount(postId); // 좋아요 insert를 먼저 flush한다
        }
        return new LikeResponse(true, postRepository.findLikeCount(postId));
    }

    /** 멱등: 지운 행이 있을 때만 카운트를 줄인다 */
    @Transactional
    public LikeResponse unlike(Viewer viewer, Long postId) {
        getReadablePost(postId, viewer);
        if (postLikeRepository.deleteByPostIdAndUserId(postId, viewer.id()) > 0) {
            postRepository.decrementLikeCount(postId);
        }
        return new LikeResponse(false, postRepository.findLikeCount(postId));
    }

    /** 요청자가 볼 수 있는 글 (작성자 fetch join). 없거나 삭제됐거나 남의 숨김 글이면 404 */
    Post getReadablePost(Long postId, Viewer viewer) {
        return postRepository.findWithAuthorById(postId)
                .filter(post -> canRead(post, viewer))
                .orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
    }

    static boolean canRead(Post post, Viewer viewer) {
        return switch (post.getStatus()) {
            case ACTIVE -> true;
            case HIDDEN -> viewer.admin() || post.isWrittenBy(viewer.id());
            case DELETED -> false;
        };
    }

    /** 검색어 → 소문자 like 패턴 (%, _, \ 는 이스케이프). 비어 있으면 null = 검색 안 함 */
    static String likePattern(String q) {
        if (q == null || q.isBlank()) {
            return null;
        }
        String escaped = q.strip().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }

    /**
     * 홈 화면 인기글: 최근 days일 ACTIVE 글 중 (좋아요×2 + 댓글) 상위 limit개.
     * 모자라면 최신 ACTIVE 글로 채운다 (중복 제외). 쿼리 1~2번, 작성자는 로딩하지 않는다.
     */
    public List<Post> getPopularPosts(int days, int limit) {
        java.time.LocalDateTime since = LocalDateTime.now(clock).minusDays(days);
        List<Post> popular = postRepository.findPopularSince(PostStatus.ACTIVE, since, PageRequest.of(0, limit));
        if (popular.size() >= limit) {
            return popular;
        }
        java.util.Map<Long, Post> merged = new java.util.LinkedHashMap<>();
        popular.forEach(post -> merged.put(post.getId(), post));
        for (Post post : postRepository.findLatestByStatus(PostStatus.ACTIVE, PageRequest.of(0, limit * 2))) {
            if (merged.size() >= limit) {
                break;
            }
            merged.putIfAbsent(post.getId(), post);
        }
        return List.copyOf(merged.values());
    }
}
