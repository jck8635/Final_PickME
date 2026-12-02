// 사용자 — 프로젝트 구성 또는 공통 기능을 담당하는 파일이다.
package com.pickme.member;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 기존 Flask 의 user 테이블. "user" 는 PostgreSQL/H2 예약어라 따옴표로 감쌉니다.
 * 기존 DB 를 그대로 쓰기 위해 테이블/컬럼 이름을 바꾸지 않았습니다.
 */
@Entity
@Table(name = "\"user\"", uniqueConstraints = @jakarta.persistence.UniqueConstraint(name = "uq_user_provider_provider_id", columnNames = {"provider", "provider_id"}))
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, unique = true, length = 255)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(nullable = false, unique = true, length = 80)
    private String nickname;

    // 구글 카카오 구분
    @Column(length = 20)
    private String provider;

    // 고유번호 같은 사람인지 구별하는데 씀.
    @Column(name = "provider_id", length =100)
    private String providerId;


    // 사용자 처리 메서드. 선언된 매개변수: String email, String nickname, String passwordHash.
    public User(String email, String nickname, String passwordHash) {
        this.email = email;
        this.nickname = nickname;
        this.passwordHash = passwordHash;
    }
}
