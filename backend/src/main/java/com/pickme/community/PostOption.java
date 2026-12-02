// 게시글 선택지 — 프로젝트 구성 또는 공통 기능을 담당하는 파일이다.
package com.pickme.community;

import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "post_options")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PostOption {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "post_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Post post;

    @Column(name = "post_id", insertable = false, updatable = false)
    private Integer postId;

    @Column(nullable = false, length = 120)
    private String name;

    // 게시글 선택지 처리 메서드. 선언된 매개변수: Post post, String name.
    public PostOption(Post post, String name) {
        this.post = post;
        this.name = name;
    }
}
