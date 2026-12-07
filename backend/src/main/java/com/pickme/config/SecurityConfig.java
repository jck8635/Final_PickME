// 보안 설정 — 프레임워크 구성과 객체 연결을 정의한다. 설정을 업무 코드와 분리하기 위한 구조다.
// JWT는 서명 검증을 통해 토큰의 무결성을 확인하는 인증 방식이다.
// try/except 또는 try/catch는 실패 가능성이 있는 처리와 예외 대응을 분리한다.
package com.pickme.config;

import java.io.IOException;
import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.cors.*;
import org.springframework.web.filter.OncePerRequestFilter;

import com.pickme.member.JwtAuthenticationFilter;
import com.pickme.member.TokenService;
import org.springframework.security.config.http.SessionCreationPolicy;
import com.pickme.member.LegacyAwarePasswordEncoder;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            TokenService tokens) throws Exception {

        http
                .csrf(csrf -> csrf.spa())
                .addFilterAfter(new CsrfCookieFilter(), CsrfFilter.class)
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(new JwtAuthenticationFilter(tokens), AuthorizationFilter.class)
                .cors(Customizer.withDefaults())
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/admin/auth/me")
                        .permitAll()
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/admin/auth/login",
                                "/api/admin/auth/logout")
                        .permitAll()
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")

                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/health",
                                "/api/health/test-environment",
                                "/api/ai/health",
                                "/api/auth/me",
                                "/api/auth/oauth/*",
                                "/api/auth/oauth/*/callback")
                        .permitAll()
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/auth/signup",
                                "/api/auth/login",
                                "/api/auth/logout",
                                "/api/auth/refresh")
                        .permitAll()
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/chat",
                                "/api/decisions/consult",
                                "/api/decisions/restyle",
                                "/api/decisions/questions", "/api/decisions/predict-satisfaction")
                        .permitAll()
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/decisions/popular",
                                "/api/community/**")
                        .permitAll()
                        .requestMatchers(
                                "/actuator/health",
                                "/error")
                        .permitAll()
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().denyAll())
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((req, res, e) -> writeJson(
                                res,
                                HttpStatus.UNAUTHORIZED,
                                "로그인이 필요합니다."))
                        .accessDeniedHandler((req, res, e) -> writeJson(
                                res,
                                HttpStatus.FORBIDDEN,
                                "권한이 없거나 요청이 만료되었습니다. 로그인 상태와 권한을 확인해주세요.")));

        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new LegacyAwarePasswordEncoder();
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(PickmeProperties props) {
        CorsConfiguration config = new CorsConfiguration();

        config.setAllowedOrigins(props.corsAllowedOrigins());
        config.setAllowedMethods(
                List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration("/api/**", config);

        return source;
    }

    private static void writeJson(
            HttpServletResponse res,
            HttpStatus status,
            String message) throws IOException {

        res.setStatus(status.value());
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        res.setCharacterEncoding("UTF-8");
        res.getWriter().write("{\"message\":\"" + message + "\"}");
    }

    static final class CsrfCookieFilter extends OncePerRequestFilter {

        @Override
        protected void doFilterInternal(
                HttpServletRequest request,
                HttpServletResponse response,
                FilterChain chain) throws ServletException, IOException {

            CsrfToken token = (CsrfToken) request.getAttribute(CsrfToken.class.getName());

            if (token != null) {
                token.getToken();
            }

            chain.doFilter(request, response);
        }
    }
}
