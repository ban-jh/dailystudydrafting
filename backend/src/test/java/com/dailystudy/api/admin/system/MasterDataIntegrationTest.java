package com.dailystudy.api.admin.system;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dailystudy.api.support.IntegrationTest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** 2차 관리 API: 공통코드(AD-08), 메뉴(AD-09), 메뉴 권한(AD-10) */
class MasterDataIntegrationTest extends IntegrationTest {

    @Test
    void 공통코드_그룹과_코드_등록_수정() throws Exception {
        String admin = newAdminToken();
        String group = "TEST_" + UUID.randomUUID().toString().substring(0, 6).toUpperCase().replace('-', '_');
        data(doPost("/api/admin/system/code-groups", admin, Map.of("groupCode", group, "groupName", "테스트 그룹")));
        doPost("/api/admin/system/code-groups", admin, Map.of("groupCode", group, "groupName", "중복")).andExpect(status().isConflict());
        data(doPost("/api/admin/system/code-groups/" + group + "/codes", admin, Map.of("code", "A", "displayName", "에이")));
        JsonNode updated = data(doPut("/api/admin/system/code-groups/" + group + "/codes/A", admin,
                Map.of("displayName", "에이(수정)", "useYn", "N")));
        assertThat(updated.path("useYn").asText()).isEqualTo("N");
        assertThat(data(doGet("/api/admin/system/code-groups/" + group + "/codes", admin)).size()).isEqualTo(1);
        // 사용 중지된 코드는 공개 코드 조회에 나오지 않는다
        assertThat(data(doGet("/api/public/codes?groups=" + group, null)).has(group)).isFalse();
        assertThat(data(doGet("/api/admin/system/code-groups", admin)).toString()).contains(group);
    }

    @Test
    void 메뉴_추가_수정_삭제와_메뉴_트리_반영() throws Exception {
        String admin = newAdminToken();
        JsonNode menus = data(doGet("/api/admin/system/menus", admin));
        long systemGroup = -1;
        for (JsonNode m : menus) if (m.path("menuCode").asText().equals("ADG-SYSTEM")) systemGroup = m.path("menuId").asLong();
        String code = "AD-T" + UUID.randomUUID().toString().substring(0, 4);
        JsonNode created = data(doPost("/api/admin/system/menus", admin, Map.of("menuCode", code, "parentId", systemGroup,
                "area", "ADMIN", "name", "테스트 메뉴", "path", "/admin/test", "sortOrder", 99)));
        long id = created.path("menuId").asLong();
        doPost("/api/admin/system/menus", admin, Map.of("menuCode", "X-" + code, "parentId", systemGroup, "area", "USER",
                "name", "영역 다름", "path", "/x")).andExpect(status().isBadRequest());
        data(doPut("/api/admin/system/menus/" + id, admin, Map.of("name", "테스트 메뉴(수정)")));
        doPut("/api/admin/system/menus/" + systemGroup, admin, Map.of("parentId", id)).andExpect(status().isBadRequest());
        doDelete("/api/admin/system/menus/" + systemGroup, admin).andExpect(status().isConflict());
        data(doDelete("/api/admin/system/menus/" + id, admin));
    }

    @Test
    void 역할_권한을_바꾸면_바로_적용되고_관리자_권한_관리는_지킨다() throws Exception {
        String admin = newAdminToken();
        String studentEmail = uniqueEmail("st");
        createStudent(studentEmail, "MIDDLE_1", "ACTIVE");
        String student = login(studentEmail);

        JsonNode before = data(doGet("/api/admin/system/permissions?role=STUDENT", admin));
        List<Map<String, Object>> original = new ArrayList<>();
        List<Map<String, Object>> withoutSt06 = new ArrayList<>();
        for (JsonNode p : before) {
            if (!p.path("canAccess").asBoolean()) continue;
            Map<String, Object> m = Map.of("menuId", p.path("menuId").asLong(), "canAccess", true,
                    "canRead", p.path("canRead").asBoolean(), "canCreate", p.path("canCreate").asBoolean(),
                    "canUpdate", p.path("canUpdate").asBoolean(), "canDelete", p.path("canDelete").asBoolean());
            original.add(m);
            if (!p.path("menuCode").asText().equals("ST-06")) withoutSt06.add(m);
        }
        try {
            data(doPut("/api/admin/system/permissions?role=STUDENT", admin, withoutSt06));
            doGet("/api/user/student/attempts", student).andExpect(status().isForbidden());
            assertThat(data(doGet("/api/user/menus", student)).toString()).doesNotContain("ST-06");
        } finally {
            data(doPut("/api/admin/system/permissions?role=STUDENT", admin, original));
        }
        doGet("/api/user/student/attempts", student).andExpect(status().isOk());

        // 관리자 영역 메뉴를 학생 권한에 넣을 수 없고, 관리자의 AD-10 권한은 뺄 수 없다
        doPut("/api/admin/system/permissions?role=ADMIN", admin, List.of()).andExpect(status().isConflict());
        JsonNode audits = data(doGet("/api/admin/audit-logs?targetType=ROLE_MENU_PERMISSION", admin));
        assertThat(audits.path("totalCount").asInt()).isGreaterThanOrEqualTo(2);
    }
}
