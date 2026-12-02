// 커뮤니티 컨트롤러 — HTTP 요청을 받아 입력과 인증 정보를 서비스에 전달하고 응답을 반환한다. HTTP 계층과 업무 로직을 분리하기 위한 구조다.
package com.pickme.community;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import com.pickme.member.LoginUser;

@RestController
@RequestMapping("/api/community")
public class CommunityController {

    private final CommunityService community;

    // 커뮤니티 컨트롤러 처리 메서드. 선언된 매개변수: CommunityService community.
    public CommunityController(CommunityService community) {
        this.community = community;
    }

    public record PostRequest(
            String title,
            String content,
            String category,
            List<String> options) {
    }

    public record CommentRequest(String content) {
    }

    @GetMapping("/posts")
    // 피드 처리 메서드.
    public CommunityService.Feed feed(
            @RequestParam(name = "category", defaultValue = "전체") String category,
            @RequestParam(name = "q", defaultValue = "") String q,
            @RequestParam(name = "scope", defaultValue = "all") String scope,
            @RequestParam(name = "page", defaultValue = "1") int page) {

        return community.feed(
                category,
                q,
                LoginUser.currentIdOrNull(),
                scope, page);
    }

    @GetMapping("/posts/{postId}")
    // 상세 처리 메서드. 선언된 매개변수: @PathVariable("postId".
    public CommunityService.PostView detail(@PathVariable("postId") Integer postId) {
        return community.detail(postId, LoginUser.currentIdOrNull());
    }

    @GetMapping("/updates")
    // updates 처리 메서드.
    public Map<String, String> updates() {
        return Map.of("updatedAt", community.latestUpdate());
    }

    @PostMapping("/posts")
    @ResponseStatus(HttpStatus.CREATED)
    // 생성 처리 메서드.
    public Map<String, Object> create(
            @RequestBody PostRequest req) {

        var result = community.createPost(
                LoginUser.requireId(),
                req.title(),
                req.content(),
                req.category(),
                req.options());

        return Map.of(
                "id", result.id(),
                "message", "고민 투표를 등록했습니다.",
                "warning", result.warning());
    }

    @PutMapping("/posts/{postId}")
    // 수정 처리 메서드.
    public Map<String, String> edit(
            @PathVariable("postId") Integer postId,
            @RequestBody PostRequest req) {

        String warning = community.editPost(
                LoginUser.requireId(),
                postId,
                req.title(),
                req.content(),
                req.category());

        return Map.of("message", "게시글을 수정했습니다.", "warning", warning);
    }

    @DeleteMapping("/posts/{postId}")
    // 삭제 처리 메서드.
    public Map<String, String> delete(
            @PathVariable("postId") Integer postId) {

        community.deletePost(
                LoginUser.requireId(),
                postId);

        return Map.of("message", "게시글을 삭제했습니다.");
    }

    @PostMapping("/posts/{postId}/votes/{optionId}")
    // 투표 처리 메서드.
    public Map<String, String> vote(
            @PathVariable("postId") Integer postId,
            @PathVariable("optionId") Integer optionId) {

        community.vote(
                LoginUser.requireId(),
                postId,
                optionId);

        return Map.of("message", "투표가 반영되었습니다.");
    }

    @DeleteMapping("/posts/{postId}/votes")
    // 취소 투표 처리 메서드.
    public Map<String, String> cancelVote(
            @PathVariable("postId") Integer postId) {

        return Map.of(
                "message",
                community.cancelVote(
                        LoginUser.requireId(),
                        postId));
    }

    @PostMapping("/posts/{postId}/like")
    // 좋아요 처리 메서드.
    public Map<String, Boolean> like(
            @PathVariable("postId") Integer postId) {

        return Map.of(
                "liked",
                community.toggleLike(
                        LoginUser.requireId(),
                        postId));
    }

    @PostMapping("/posts/{postId}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    // 댓글 처리 메서드.
    public Map<String, String> comment(
            @PathVariable("postId") Integer postId,
            @RequestBody CommentRequest req) {

        String warning = community.addComment(
                LoginUser.requireId(),
                postId,
                req.content());

        return Map.of("message", "댓글을 등록했습니다.", "warning", warning);
    }

    @PutMapping("/posts/{postId}/comments/{commentId}")
    // 수정 댓글 처리 메서드.
    public Map<String, String> editComment(
            @PathVariable("postId") Integer postId,
            @PathVariable("commentId") Integer commentId,
            @RequestBody CommentRequest req) {

        String warning = community.editComment(
                LoginUser.requireId(),
                postId,
                commentId,
                req.content());

        return Map.of("message", "댓글을 수정했습니다.", "warning", warning);
    }

    @DeleteMapping("/posts/{postId}/comments/{commentId}")
    // 삭제 댓글 처리 메서드.
    public Map<String, String> deleteComment(
            @PathVariable("postId") Integer postId,
            @PathVariable("commentId") Integer commentId) {

        community.deleteComment(
                LoginUser.requireId(),
                postId,
                commentId);

        return Map.of("message", "댓글을 삭제했습니다.");
    }
}
