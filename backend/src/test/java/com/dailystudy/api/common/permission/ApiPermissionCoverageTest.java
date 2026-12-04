package com.dailystudy.api.common.permission;

import static org.assertj.core.api.Assertions.assertThat;

import com.dailystudy.api.support.IntegrationTest;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * 권한 2단계가 빠진 API 가 없는지 확인한다.
 * /api/user/**, /api/admin/** 의 모든 API 는 {@link MenuAccess}(또는 {@link NoMenuCheck})를 가져야 하고,
 * 메뉴 코드는 MENU 에 있어야 하며 경로 영역과 맞아야 한다(학생=ST, 학부모=PA, 관리자=AD).
 */
class ApiPermissionCoverageTest extends IntegrationTest {

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping mapping;

    @Test
    void 보호_API는_모두_메뉴_권한이_지정되어_있다() {
        Set<String> menuCodes = new HashSet<>(jdbc.queryForList("SELECT MENU_CODE FROM MENU", String.class));
        List<String> problems = new ArrayList<>();
        int checked = 0;
        for (var entry : mapping.getHandlerMethods().entrySet()) {
            HandlerMethod method = entry.getValue();
            for (String path : entry.getKey().getPatternValues()) {
                boolean protectedArea = path.startsWith("/api/user/")
                        || (path.startsWith("/api/admin/") && !path.startsWith("/api/admin/auth/"));
                if (!protectedArea) continue;
                checked++;
                if (method.hasMethodAnnotation(NoMenuCheck.class)) continue;
                MenuAccess access = method.getMethodAnnotation(MenuAccess.class);
                if (access == null) {
                    problems.add("메뉴 권한 없음: " + path);
                    continue;
                }
                if (!menuCodes.contains(access.value())) {
                    problems.add("없는 메뉴 코드 " + access.value() + ": " + path);
                }
                String prefix = path.startsWith("/api/user/student/") ? "ST-" : path.startsWith("/api/user/parent/") ? "PA-" : "AD-";
                if (!access.value().startsWith(prefix)) {
                    problems.add("영역이 다른 메뉴 코드 " + access.value() + ": " + path);
                }
            }
        }
        assertThat(checked).isGreaterThan(80);
        assertThat(problems).isEmpty();
    }
}
