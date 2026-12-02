// 사용자 프로필 컨트롤러 — HTTP 요청을 받아 입력과 인증 정보를 서비스에 전달하고 응답을 반환한다. HTTP 계층과 업무 로직을 분리하기 위한 구조다.

package com.pickme.member;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

@RestController
@RequestMapping("/api/users/me/profile")
public class UserProfileController {

    private final UserProfileService profileService;

    // 사용자 프로필 컨트롤러 처리 메서드. 선언된 매개변수: UserProfileService profileService.
    public UserProfileController(UserProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping
    // 조회 프로필 처리 메서드.
    public UserProfileService.ProfileResponse getProfile() {
        Integer userId = LoginUser.requireId();
        return profileService.getProfile(userId);
    }

    @PutMapping
    // 갱신 프로필 처리 메서드.
    public UserProfileService.ProfileResponse updateProfile(
            @RequestBody UserProfileService.ProfileUpdateRequest req) {
        Integer userId = LoginUser.requireId();
        return profileService.updateProfile(userId, req);
    }

}
