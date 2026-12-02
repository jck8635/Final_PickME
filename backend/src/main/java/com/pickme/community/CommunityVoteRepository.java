// 커뮤니티 투표 저장소 — 데이터 조회 및 저장 인터페이스다. 영속성 접근을 분리해 서비스에서 SQL 또는 JPA 세부 구현에 대한 의존을 줄인다.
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

public interface CommunityVoteRepository extends JpaRepository<CommunityVote, Integer> {

    Optional<CommunityVote> findByPostIdAndUserId(Integer postId, Integer userId);

    @Query("select v.optionId, count(v.id) from CommunityVote v where v.postId in :postIds group by v.optionId")
    List<Object[]> countByOption(@Param("postIds") Collection<Integer> postIds);

    @Query("select v.postId, v.optionId from CommunityVote v where v.userId = :userId and v.postId in :postIds")
    List<Object[]> myVotes(@Param("userId") Integer userId, @Param("postIds") Collection<Integer> postIds);
}
