// Pickme 설정 속성 — 프로젝트 구성 또는 공통 기능을 담당하는 파일이다.
package com.pickme.config;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** application.yml 의 pickme.* 설정 */
@ConfigurationProperties(prefix = "pickme")
public record PickmeProperties(String aiServerUrl, List<String> corsAllowedOrigins) {
}
