// 댓글 저장소 — 데이터 조회 및 저장 인터페이스다. 영속성 접근을 분리해 서비스에서 SQL 또는 JPA 세부 구현에 대한 의존을 줄인다.
// Spring Data JPA가 기본 CRUD 구현을 제공하므로 반복적인 저장소 코드를 줄인다.
package com.pickme.community;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CommentRepository extends JpaRepository<Comment, Integer> {

    @Query("select c.postId, count(c) from Comment c where c.postId in :postIds group by c.postId")
    List<Object[]> countByPostIds(@Param("postIds") Collection<Integer> postIds);

    @Query("select c from Comment c join fetch c.author where c.postId in :postIds order by c.createdAt asc, c.id asc")
    List<Comment> findWithAuthorByPostIds(@Param("postIds") Collection<Integer> postIds);
}
