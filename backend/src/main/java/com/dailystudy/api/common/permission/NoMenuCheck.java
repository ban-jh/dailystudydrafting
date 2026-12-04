package com.dailystudy.api.common.permission;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** 메뉴 권한 검사 대상이 아닌 보호 API(메뉴 트리 조회처럼 역할만 확인하면 되는 것)에 붙인다. */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface NoMenuCheck {
}
