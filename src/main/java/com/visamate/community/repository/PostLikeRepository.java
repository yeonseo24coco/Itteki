package com.visamate.community.repository;

import com.visamate.community.entity.PostLike;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PostLikeRepository extends JpaRepository<PostLike, Long> {

    boolean existsByPostIdAndUserId(Long postId, Long userId);

    /** 좋아요 취소 (벌크 delete). 지운 행 수로 카운트 감소 여부를 정해 동시 취소에도 한 번만 줄어든다 */
    @Modifying(flushAutomatically = true)
    @Query("delete from PostLike l where l.post.id = :postId and l.user.id = :userId")
    int deleteByPostIdAndUserId(@Param("postId") Long postId, @Param("userId") Long userId);
}
