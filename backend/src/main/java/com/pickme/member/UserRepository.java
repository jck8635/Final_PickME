// 사용자 저장소 — 데이터 조회 및 저장 인터페이스다. 영속성 접근을 분리해 서비스에서 SQL 또는 JPA 세부 구현에 대한 의존을 줄인다.
// Spring Data JPA가 기본 CRUD 구현을 제공하므로 반복적인 저장소 코드를 줄인다.
package com.pickme.member;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, Integer> {

    @Query("select u from User u where lower(u.email) = :email")
    Optional<User> findByEmailIgnoreCase(@Param("email") String lowerEmail);
    Optional<User> findByProviderAndProviderId(String provider, String providerId);

    boolean existsByNickname(String nickname);

    boolean existsByNicknameAndIdNot(String nickname, Integer id);
}
