// 소셜 인증 컨트롤러 — HTTP 요청을 받아 입력과 인증 정보를 서비스에 전달하고 응답을 반환한다. HTTP 계층과 업무 로직을 분리하기 위한 구조다.
// Redis는 메모리 기반 데이터 저장소로 빠른 조회가 필요한 상태 관리에 활용된다.
// try/except 또는 try/catch는 실패 가능성이 있는 처리와 예외 대응을 분리한다.
package com.pickme.member;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import jakarta.servlet.http.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.*;
import org.springframework.util.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

@RestController
@RequestMapping("/api/auth/oauth")
public class SocialAuthController {
    private final MemberService members;
    private final TokenService tokens;
    private final StringRedisTemplate redis;
    @Value("${pickme.oauth.google.client-id:}") private String googleClientId;
    @Value("${pickme.oauth.google.client-secret:}") private String googleClientSecret;
    @Value("${pickme.oauth.kakao.client-id:}") private String kakaoClientId;
    @Value("${pickme.oauth.kakao.client-secret:}") private String kakaoClientSecret;
    @Value("${pickme.oauth.naver.client-id:}") private String naverClientId;
    @Value("${pickme.oauth.naver.client-secret:}") private String naverClientSecret;
    @Value("${pickme.frontend-url:http://localhost:5173}") private String frontendUrl;
    @Value("${pickme.cookie-secure:false}") private boolean secure;
    // 소셜 인증 컨트롤러 처리 메서드. 선언된 매개변수: MemberService members, TokenService tokens, StringRedisTemplate redis.
    public SocialAuthController(MemberService members, TokenService tokens, StringRedisTemplate redis) {
        this.members = members; this.tokens = tokens; this.redis = redis;
    }
    // 클라이언트 Id 처리 메서드. 선언된 매개변수: String provider.
    private String clientId(String provider) {
        return switch (provider) { case "google" -> googleClientId; case "kakao" -> kakaoClientId; case "naver" -> naverClientId; default -> ""; };
    }
    // redirect Uri 처리 메서드. 선언된 매개변수: String provider.
    private String redirectUri(String provider) { return frontendUrl + "/api/auth/oauth/" + provider + "/callback"; }
    // state Cookie 처리 메서드. 선언된 매개변수: HttpServletResponse response, String value, long seconds.
    private void stateCookie(HttpServletResponse response, String value, long seconds) {
        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from("PICKME_OAUTH_STATE", value)
                .httpOnly(true).secure(secure).sameSite("Lax").path("/api/auth/oauth").maxAge(seconds).build().toString());
    }
    @GetMapping("/{provider}")
    // start 처리 메서드. 선언된 매개변수: @PathVariable("provider".
    public void start(@PathVariable("provider") String provider, HttpServletResponse response) throws IOException {
        String id = clientId(provider);
        if (id.isBlank()) { response.sendRedirect(frontendUrl + "/login?error=oauth"); return; }
        String state = TokenService.random();
        redis.opsForValue().set("pickme:oauth:state:" + state, provider, Duration.ofMinutes(10));
        stateCookie(response, state, 600);
        String url = switch (provider) {
            case "google" -> "https://accounts.google.com/o/oauth2/v2/auth";
            case "kakao" -> "https://kauth.kakao.com/oauth/authorize";
            default -> "https://nid.naver.com/oauth2.0/authorize";
        };
        var uri = UriComponentsBuilder.fromUriString(url).queryParam("response_type", "code")
                .queryParam("client_id", id).queryParam("redirect_uri", redirectUri(provider)).queryParam("state", state);
        if ("google".equals(provider)) uri.queryParam("scope", "openid email profile");
        response.setHeader("Cache-Control", "no-store");
        response.sendRedirect(uri.build().encode().toUriString());
    }
    @GetMapping("/{provider}/callback")
    // callback 처리 메서드. 선언된 매개변수: @PathVariable("provider".
    public void callback(@PathVariable("provider") String provider,
            @RequestParam(name="code", required=false) String code,
            @RequestParam(name="state", required=false) String state,
            @CookieValue(name="PICKME_OAUTH_STATE", required=false) String browserState,
            HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setHeader("Cache-Control", "no-store");
        stateCookie(response, "", 0);
        if (clientId(provider).isBlank() || state == null || !state.equals(browserState) || code == null || code.isBlank()
                || !provider.equals(redis.opsForValue().getAndDelete("pickme:oauth:state:" + state))) {
            response.sendRedirect(frontendUrl + "/login?error=oauth"); return;
        }
        try {
            SocialUser profile = fetchSocialUser(provider, code, redirectUri(provider), state);
            User user = members.socialLogin(provider, profile.providerId(), profile.email(), profile.nickname());
            tokens.issue(tokens.member(user), request, response);
        } catch (org.springframework.data.redis.RedisConnectionFailureException e) { throw e; }
        catch (RuntimeException e) {
            org.slf4j.LoggerFactory.getLogger(SocialAuthController.class).warn("OAuth callback failed: {} ({})", provider, e.getClass().getSimpleName());
            response.sendRedirect(frontendUrl + "/login?error=oauth"); return; }
        // Access token is restored by existing frontend refresh flow; never put it in URL.
        response.sendRedirect(frontendUrl + "/");
    }
    private record SocialUser(String providerId, String email, String nickname) {}

    // 구글/카카오에 code를 보내 access token을 받고, 그 token으로 사용자 정보를 가져옵니다.
    // 조회 요청 소셜 사용자 처리 메서드. 선언된 매개변수: String provider, String code, String redirectUri, String state.
    private SocialUser fetchSocialUser(String provider, String code, String redirectUri, String state) {
        boolean google = "google".equals(provider);
        boolean naver = "naver".equals(provider);

        RestClient http = RestClient.create();

        // 1) code → access token (임시 번호표를 열쇠로 바꾸기)
        String tokenUrl = google ? "https://oauth2.googleapis.com/token" 
                     : naver ? "https://nid.naver.com/oauth2.0/token"
                     : "https://kauth.kakao.com/oauth/token";

   // 토큰 발급 요청에 필요한 파라미터(구글/네이버/카카오별 client_id, client_secret 포함) 담기
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("client_id", google ? googleClientId : naver ? naverClientId : kakaoClientId);
        String secret = google ? googleClientSecret : naver ? naverClientSecret : kakaoClientSecret;
        if (!secret.isBlank()) form.add("client_secret", secret);
        form.add("redirect_uri", redirectUri);
        form.add("code", code);
        if (naver) form.add("state", state);
        Map<?, ?> token = http.post().uri(tokenUrl)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form).retrieve().body(Map.class);
        if (token == null || !(token.get("access_token") instanceof String accessToken) || accessToken.isBlank()) throw new IllegalStateException("OAuth token missing");

        // 2) access token → 사용자 정보 (열쇠로 명단 정보 받기)
        String userUrl = google ?"https://openidconnect.googleapis.com/v1/userinfo"
                : naver ? "https://openapi.naver.com/v1/nid/me"
                : "https://kapi.kakao.com/v2/user/me";
        Map<?, ?> me = http.get().uri(userUrl)
                .header("Authorization", "Bearer " + accessToken)
                .retrieve().body(Map.class);

        if (me == null) throw new IllegalStateException("OAuth profile missing");
        if (google) {
            return new SocialUser(String.valueOf(me.get("sub")), (String) me.get("email"), (String) me.get("name"));
        }
        // 네이버는 실제 사용자 정보가 "response" 맵 안에 감싸져 내려옴
        if (naver) {
            Map<?, ?> res = (Map<?, ?>) me.get("response");
            String id = res == null ? null : String.valueOf(res.get("id"));
            String email = res == null ? null : (String) res.get("email");
            String nickname = res == null ? null : (String) res.get("nickname");
            if (nickname == null || nickname.isBlank()) {
                nickname = (email != null && email.contains("@")) ? email.split("@")[0] : "naver_" + id;
            }
            return new SocialUser(id, email, nickname);
        }
        // 카카오는 이메일과 닉네임이 한 칸 안에 한 번 더 들어 있습니다.
        Map<?, ?> account = (Map<?, ?>) me.get("kakao_account");
        Map<?, ?> props = (Map<?, ?>) me.get("properties");
        String email = account == null ? null : (String) account.get("email");
        String nickname = props == null ? null : (String) props.get("nickname");
        return new SocialUser(String.valueOf(me.get("id")), email, nickname);
    }
    
    

}
