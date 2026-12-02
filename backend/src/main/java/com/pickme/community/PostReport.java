// 게시글 신고 — 프로젝트 구성 또는 공통 기능을 담당하는 파일이다.
package com.pickme.community;

import java.time.Instant;

import com.pickme.member.User;

import jakarta.persistence.*;
import lombok.*;

import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Table(name = "post_reports", uniqueConstraints = @UniqueConstraint(name = "uq_post_reports_post_reporter", columnNames = {
        "post_id", "reporter_id" }))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PostReport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "post_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Post post;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reporter_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User reporter;

    @Column(nullable = false, length = 500)
    private String reason;

    @Column(nullable = false, length = 20)
    private String status = "PENDING";

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    // 게시글 신고 처리 메서드. 선언된 매개변수: Post post, User reporter, String reason.
    public PostReport(Post post, User reporter, String reason) {
        this.post = post;
        this.reporter = reporter;
        this.reason = reason;
    }

    // reject 처리 메서드.
    public void reject() {
        status = "REJECTED";
    }
}
