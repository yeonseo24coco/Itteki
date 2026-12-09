package com.visamate.community.repository;

import com.visamate.community.entity.Post;
import com.visamate.community.entity.PostCategory;
import com.visamate.community.entity.PostStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * 카운트 증감은 모두 벌크 update (동시 요청의 갱신 손실 방지).
 * 벌크 update는 영속성 컨텍스트를 거치지 않으므로 대기 중인 변경을 먼저 flush하고, 끝나면 컨텍스트를 비워
 * 같은 트랜잭션에서 오래된 카운트를 읽지 않게 한다 (호출 측은 이후 이미 읽어 둔 값·스칼라 조회만 쓴다).
 */
public interface PostRepository extends JpaRepository<Post, Long> {

    /** 목록: 작성자 fetch join (N+1 없음). Slice라 COUNT 쿼리가 나가지 않는다. q는 소문자·이스케이프된 like 패턴 */
    @Query("""
            select p from Post p join fetch p.author
            where p.status = :status
              and (:category is null or p.category = :category)
              and (:q is null or lower(p.title) like :q escape '\\' or lower(cast(p.content as String)) like :q escape '\\')
            order by p.createdAt desc, p.id desc
            """)
    Slice<Post> search(@Param("status") PostStatus status, @Param("category") PostCategory category,
                       @Param("q") String q, Pageable pageable);

    @Query("select p from Post p join fetch p.author where p.id = :id")
    Optional<Post> findWithAuthorById(@Param("id") Long id);

    @Query("select p from Post p join fetch p.author where p.id in :ids")
    List<Post> findWithAuthorByIdIn(@Param("ids") Collection<Long> ids);

    @Query("select p.likeCount from Post p where p.id = :id")
    int findLikeCount(@Param("id") Long id);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Post p set p.viewCount = p.viewCount + 1 where p.id = :id")
    int incrementViewCount(@Param("id") Long id);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Post p set p.likeCount = p.likeCount + 1 where p.id = :id")
    int incrementLikeCount(@Param("id") Long id);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Post p set p.likeCount = p.likeCount - 1 where p.id = :id and p.likeCount > 0")
    int decrementLikeCount(@Param("id") Long id);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Post p set p.commentCount = p.commentCount + 1 where p.id = :id")
    int incrementCommentCount(@Param("id") Long id);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Post p set p.commentCount = p.commentCount - 1 where p.id = :id and p.commentCount > 0")
    int decrementCommentCount(@Param("id") Long id);

    /** 홈 인기글: since 이후 작성된 글을 (좋아요×2 + 댓글) 점수 내림차순, 같으면 최신순 */
    @Query("""
            select p from Post p
            where p.status = :status and p.createdAt >= :since
            order by (p.likeCount * 2 + p.commentCount) desc, p.createdAt desc, p.id desc
            """)
    List<Post> findPopularSince(@Param("status") PostStatus status,
                                @Param("since") java.time.LocalDateTime since, Pageable pageable);

    /** 홈 인기글 채우기용: 상태별 최신 글 */
    @Query("select p from Post p where p.status = :status order by p.createdAt desc, p.id desc")
    List<Post> findLatestByStatus(@Param("status") PostStatus status, Pageable pageable);
}
