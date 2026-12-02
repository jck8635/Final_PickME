// Pickme Application Tests — 프로젝트 구성 또는 공통 기능을 담당하는 파일이다.
package com.pickme;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class PickmeApplicationTests {

    @Test
    void contextLoads() {
    }
}
