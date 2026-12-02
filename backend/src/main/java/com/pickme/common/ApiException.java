// Api 예외 — 프로젝트 구성 또는 공통 기능을 담당하는 파일이다.
package com.pickme.common;

import org.springframework.http.HttpStatus;

/** 화면에 그대로 보여줄 수 있는 메시지를 가진 예외. {"message": "..."} 로 응답됩니다. */
public class ApiException extends RuntimeException {

    private final HttpStatus status;

    // Api 예외 처리 메서드. 선언된 매개변수: HttpStatus status, String message.
    public ApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    // 조회 Status 처리 메서드.
    public HttpStatus getStatus() {
        return status;
    }

    // bad 요청 처리 메서드. 선언된 매개변수: String message.
    public static ApiException badRequest(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, message);
    }

    // not Found 처리 메서드. 선언된 매개변수: String message.
    public static ApiException notFound(String message) {
        return new ApiException(HttpStatus.NOT_FOUND, message);
    }

    // forbidden 처리 메서드. 선언된 매개변수: String message.
    public static ApiException forbidden(String message) {
        return new ApiException(HttpStatus.FORBIDDEN, message);
    }

    // conflict 처리 메서드. 선언된 매개변수: String message.
    public static ApiException conflict(String message) {
        return new ApiException(HttpStatus.CONFLICT, message);
    }
}
