package com.dailystudy.api.common.permission;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 권한 2단계(메뉴 권한). 이 API 가 어느 메뉴(화면 ID)의 어떤 동작인지 적는다.
 * 역할별 권한(ROLE_MENU_PERMISSION)에 해당 동작이 없으면 403 FORBIDDEN.
 * /api/user/**, /api/admin/** 의 모든 API 는 이 표시가 있어야 한다(없으면 403, 테스트로 강제).
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface MenuAccess {

    /** 메뉴 코드(화면 ID). 예) "AD-02" */
    String value();

    Action action() default Action.READ;

    enum Action {
        ACCESS, READ, CREATE, UPDATE, DELETE
    }
}
