package com.visamate.community.repository;

import com.visamate.community.entity.Comment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CommentRepository extends JpaRepository<Comment, Long> {

    /** 게시글의 모든 댓글(대댓글 포함)을 한 번에: 작성자 fetch join, 오래된 순. 트리는 서비스에서 parent id로 묶는다 */
    @Query("""
            select c from Comment c join fetch c.author
            where c.post.id = :postId
            order by c.createdAt asc, c.id asc
            """)
    List<Comment> findAllWithAuthorByPostId(@Param("postId") Long postId);

    @Query("select c from Comment c join fetch c.post where c.id = :id")
    Optional<Comment> findWithPostById(@Param("id") Long id);

    @Query("select c from Comment c join fetch c.author join fetch c.post where c.id in :ids")
    List<Comment> findWithAuthorAndPostByIdIn(@Param("ids") Collection<Long> ids);
}
