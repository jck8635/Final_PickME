// Pickme Application — 프로젝트 구성 또는 공통 기능을 담당하는 파일이다.
package com.pickme;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class PickmeApplication {

    // 진입점 처리 메서드. 선언된 매개변수: String[] args.
    public static void main(String[] args) {
        SpringApplication.run(PickmeApplication.class, args);
    }
}
