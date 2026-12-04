package com.dailystudy.api.common.logging;

import java.util.List;
import java.util.regex.Pattern;

/**
 * 로그 문자열의 개인정보·비밀값을 가린다 (12_개발기준: 로깅·마스킹).
 * 이메일, 휴대전화 번호, 비밀번호·토큰 계열 키의 값, Bearer 토큰, JWT 를 대상으로 한다.
 * 실수로 남긴 로그를 막는 안전망이며, 애초에 이런 값을 로그에 쓰지 않는 것이 원칙이다.
 */
public final class LogMasking {

    private record Rule(Pattern pattern, String replacement) {
    }

    /** 값을 가릴 키. 앞에 영문·숫자가 붙은 키(errorCode 등)는 대상이 아니다. */
    private static final String KEY =
            "(?<![A-Za-z0-9_])\"?(?:password|passwd|pwd|newpassword|currentpassword|secret|token|accesstoken"
                    + "|refreshtoken|authorization|code|verificationcode)\"?\\s*[:=]\\s*";

    private static final List<Rule> RULES = List.of(
            // Authorization: Bearer xxx
            new Rule(Pattern.compile("(?i)(bearer\\s+)[A-Za-z0-9._~+/=-]+"), "$1****"),
            // "password":"xxx" (따옴표 안 값 전체)
            new Rule(Pattern.compile("(?i)(" + KEY + ")\"[^\"]*\""), "$1\"****\""),
            // password=xxx, secret: xxx
            new Rule(Pattern.compile("(?i)(" + KEY + ")(?![\"*])[^\\s,}&\"]+"), "$1****"),
            // JWT (header.payload.signature)
            new Rule(Pattern.compile("eyJ[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+"), "[JWT]"),
            // 이메일: 앞 2글자만 남긴다
            new Rule(Pattern.compile("([A-Za-z0-9._%+-]{1,2})[A-Za-z0-9._%+-]*@([A-Za-z0-9.-]+\\.[A-Za-z]{2,})"), "$1***@$2"),
            // 휴대전화: 가운데 자리를 가린다
            new Rule(Pattern.compile("(?<!\\d)(01[016789])[-. ]?(\\d{3,4})[-. ]?(\\d{4})(?!\\d)"), "$1-****-$3"));

    private LogMasking() {
    }

    public static String mask(String message) {
        if (message == null || message.isEmpty()) {
            return message;
        }
        String result = message;
        for (Rule rule : RULES) {
            result = rule.pattern().matcher(result).replaceAll(rule.replacement());
        }
        return result;
    }
}
