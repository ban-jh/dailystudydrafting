package com.dailystudy.api.common.permission;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 동의 대기(CONSENT_PENDING) 학생도 쓸 수 있는 학생 API 에 붙인다(12_개발기준 4장).
 * 표시가 없는 학생 API 는 동의 대기 학생에게 403 CONSENT_REQUIRED.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface AllowConsentPending {
}
