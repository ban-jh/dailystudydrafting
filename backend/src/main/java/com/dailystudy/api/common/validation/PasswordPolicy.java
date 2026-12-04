package com.dailystudy.api.common.validation;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.regex.Pattern;

/** 비밀번호 8~64자, 영문·숫자·특수문자 중 2종 이상 (11_화면컨텐츠 입력 규칙, 프론트 validators.ts 와 같다) */
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = PasswordPolicy.Validator.class)
public @interface PasswordPolicy {

    String message() default "비밀번호는 8~64자, 영문·숫자·특수문자 중 2종 이상이어야 합니다.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<PasswordPolicy, String> {
        private static final Pattern LETTER = Pattern.compile("[A-Za-z]");
        private static final Pattern DIGIT = Pattern.compile("\\d");
        private static final Pattern SPECIAL = Pattern.compile("[^A-Za-z\\d\\s]");

        public static boolean valid(String value) {
            if (value == null || value.length() < 8 || value.length() > 64) {
                return false;
            }
            int kinds = 0;
            if (LETTER.matcher(value).find()) kinds++;
            if (DIGIT.matcher(value).find()) kinds++;
            if (SPECIAL.matcher(value).find()) kinds++;
            return kinds >= 2;
        }

        @Override
        public boolean isValid(String value, ConstraintValidatorContext context) {
            return value == null || valid(value);
        }
    }
}
