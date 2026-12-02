// 소셜 로그인 테스트 — 자동화 테스트로 입력과 실제 결과를 비교하여 회귀 오류를 발견한다.
// Mockito는 의존 객체의 동작을 대체해 대상 로직을 독립적으로 검증하는 데 사용한다.
package com.pickme.member;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class SocialLoginTest {
    private final UserRepository users = mock(UserRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final MemberService service = new MemberService(users, encoder, mock(UserProfileService.class));

    @Test void sameProviderIdKeepsExistingUserEvenIfEmailChanges() {
        User existing = new User("old@example.com", "old", "hash");
        existing.setId(42);
        when(users.findByProviderAndProviderId("naver", "abc")).thenReturn(Optional.of(existing));
        assertSame(existing, service.socialLogin("naver", "abc", "new@example.com", "new"));
        verify(users, never()).saveAndFlush(any(User.class));
    }
    @Test void sameEmailDoesNotTakeOverExistingAccount() {
        User existing = new User("old@example.com", "old", "hash");
        when(users.findByProviderAndProviderId("kakao", "123")).thenReturn(Optional.empty());
        when(users.findByEmailIgnoreCase("old@example.com")).thenReturn(Optional.of(existing));
        when(encoder.encode(anyString())).thenReturn("random-hash");
        when(users.saveAndFlush(any(User.class))).thenAnswer(i -> i.getArgument(0));
        User created = service.socialLogin("kakao", "123", "old@example.com", null);
        assertNotSame(existing, created);
        assertTrue(created.getEmail().endsWith("@social.invalid"));
        assertEquals("kakao", created.getProvider());
        assertEquals("123", created.getProviderId());
        assertNull(existing.getProvider());
    }
    @Test void missingEmailIsSupported() {
        when(users.findByProviderAndProviderId("kakao", "123")).thenReturn(Optional.empty());
        when(encoder.encode(anyString())).thenReturn("random-hash");
        when(users.saveAndFlush(any(User.class))).thenAnswer(i -> i.getArgument(0));
        assertTrue(service.socialLogin("kakao", "123", null, null).getEmail().endsWith("@social.invalid"));
    }
    @Test void missingProviderIdIsRejected() {
        assertThrows(com.pickme.common.ApiException.class, () -> service.socialLogin("naver", null, null, null));
        verifyNoInteractions(users);
    }
}
