package com.dailystudy.api.admin.system;

import com.dailystudy.api.common.audit.AuditLogService;
import com.dailystudy.api.common.error.BusinessException;
import com.dailystudy.api.common.error.ErrorCode;
import com.dailystudy.api.common.permission.PermissionService;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 2차 관리 API: 공통코드(AD-08), 메뉴(AD-09), 역할별 메뉴 권한(AD-10). 파일럿은 V2·V3 시드로 운영하며
 * 이 API 로 바꾸면 감사 로그를 남기고 권한 캐시를 바로 다시 읽는다.
 */
@Service
public class MasterDataService {

    public record CodeGroupRow(String groupCode, String groupName, String useYn, Integer codeCount) {
    }

    public record CodeRow(String groupCode, String code, String displayName, Integer sortOrder, String useYn) {
    }

    public record MenuRow(Long menuId, String menuCode, Long parentId, String area, String name, String path,
            Integer sortOrder, String useYn) {
    }

    public record PermissionRow(String role, Long menuId, String menuCode, String menuName, String area,
            boolean canAccess, boolean canRead, boolean canCreate, boolean canUpdate, boolean canDelete) {
    }

    public record PermissionInput(Long menuId, boolean canAccess, boolean canRead, boolean canCreate, boolean canUpdate,
            boolean canDelete) {
    }

    public record MenuInput(String menuCode, Long parentId, String area, String name, String path, Integer sortOrder,
            String useYn) {
    }

    @Mapper
    public interface MasterMapper {
        @Select("""
                SELECT g.GROUP_CODE, g.GROUP_NAME, g.USE_YN,
                       (SELECT COUNT(*) FROM COMMON_CODE c WHERE c.GROUP_CODE = g.GROUP_CODE) AS CODE_COUNT
                FROM COMMON_CODE_GROUP g ORDER BY g.GROUP_CODE
                """)
        List<CodeGroupRow> findGroups();

        @Select("SELECT GROUP_CODE, GROUP_NAME, USE_YN, 0 AS CODE_COUNT FROM COMMON_CODE_GROUP WHERE GROUP_CODE = #{group}")
        CodeGroupRow findGroup(String group);

        @Insert("INSERT INTO COMMON_CODE_GROUP (GROUP_CODE, GROUP_NAME, CREATED_BY) VALUES (#{group}, #{name}, #{actorId})")
        void insertGroup(@Param("group") String group, @Param("name") String name, @Param("actorId") long actorId);

        @Select("SELECT GROUP_CODE, CODE, DISPLAY_NAME, SORT_ORDER, USE_YN FROM COMMON_CODE WHERE GROUP_CODE = #{group} ORDER BY SORT_ORDER, CODE")
        List<CodeRow> findCodes(String group);

        @Select("SELECT GROUP_CODE, CODE, DISPLAY_NAME, SORT_ORDER, USE_YN FROM COMMON_CODE WHERE GROUP_CODE = #{group} AND CODE = #{code}")
        CodeRow findCode(@Param("group") String group, @Param("code") String code);

        @Insert("""
                INSERT INTO COMMON_CODE (GROUP_CODE, CODE, DISPLAY_NAME, SORT_ORDER, CREATED_BY)
                VALUES (#{group}, #{code}, #{name}, #{sortOrder}, #{actorId})
                """)
        void insertCode(@Param("group") String group, @Param("code") String code, @Param("name") String name,
                @Param("sortOrder") int sortOrder, @Param("actorId") long actorId);

        @Update("""
                UPDATE COMMON_CODE SET DISPLAY_NAME = #{name}, SORT_ORDER = #{sortOrder}, USE_YN = #{useYn}, UPDATED_BY = #{actorId}
                WHERE GROUP_CODE = #{group} AND CODE = #{code}
                """)
        void updateCode(@Param("group") String group, @Param("code") String code, @Param("name") String name,
                @Param("sortOrder") int sortOrder, @Param("useYn") String useYn, @Param("actorId") long actorId);

        @Select("SELECT MENU_ID, MENU_CODE, PARENT_ID, AREA, NAME, PATH, SORT_ORDER, USE_YN FROM MENU ORDER BY AREA, SORT_ORDER, MENU_ID")
        List<MenuRow> findMenus();

        @Select("SELECT MENU_ID, MENU_CODE, PARENT_ID, AREA, NAME, PATH, SORT_ORDER, USE_YN FROM MENU WHERE MENU_ID = #{id}")
        MenuRow findMenu(long id);

        @Select("SELECT LAST_INSERT_ID()")
        long lastInsertId();

        @Insert("""
                INSERT INTO MENU (MENU_CODE, PARENT_ID, AREA, NAME, PATH, SORT_ORDER, USE_YN, CREATED_BY)
                VALUES (#{m.menuCode}, #{m.parentId}, #{m.area}, #{m.name}, #{m.path}, #{m.sortOrder}, #{m.useYn}, #{actorId})
                """)
        void insertMenu(@Param("m") MenuInput m, @Param("actorId") long actorId);

        @Update("""
                UPDATE MENU SET PARENT_ID = #{m.parentId}, NAME = #{m.name}, PATH = #{m.path}, SORT_ORDER = #{m.sortOrder},
                       USE_YN = #{m.useYn}, UPDATED_BY = #{actorId}
                WHERE MENU_ID = #{id}
                """)
        void updateMenu(@Param("id") long id, @Param("m") MenuInput m, @Param("actorId") long actorId);

        @Select("SELECT COUNT(*) FROM MENU WHERE PARENT_ID = #{id}")
        int countChildren(long id);

        @Delete("DELETE FROM ROLE_MENU_PERMISSION WHERE MENU_ID = #{id}")
        void deletePermissionsOfMenu(long id);

        @Delete("DELETE FROM MENU WHERE MENU_ID = #{id}")
        void deleteMenu(long id);

        @Select("""
                SELECT #{role} AS ROLE, m.MENU_ID, m.MENU_CODE, m.NAME AS MENU_NAME, m.AREA,
                       COALESCE(p.CAN_ACCESS, 0) AS CAN_ACCESS, COALESCE(p.CAN_READ, 0) AS CAN_READ,
                       COALESCE(p.CAN_CREATE, 0) AS CAN_CREATE, COALESCE(p.CAN_UPDATE, 0) AS CAN_UPDATE,
                       COALESCE(p.CAN_DELETE, 0) AS CAN_DELETE
                FROM MENU m LEFT JOIN ROLE_MENU_PERMISSION p ON p.MENU_ID = m.MENU_ID AND p.ROLE = #{role}
                ORDER BY m.AREA, m.SORT_ORDER, m.MENU_ID
                """)
        List<PermissionRow> findPermissions(String role);

        @Delete("DELETE FROM ROLE_MENU_PERMISSION WHERE ROLE = #{role}")
        void deletePermissions(String role);

        @Insert("""
                INSERT INTO ROLE_MENU_PERMISSION (ROLE, MENU_ID, CAN_ACCESS, CAN_READ, CAN_CREATE, CAN_UPDATE, CAN_DELETE, CREATED_BY)
                VALUES (#{role}, #{p.menuId}, #{p.canAccess}, #{p.canRead}, #{p.canCreate}, #{p.canUpdate}, #{p.canDelete}, #{actorId})
                """)
        void insertPermission(@Param("role") String role, @Param("p") PermissionInput p, @Param("actorId") long actorId);
    }

    private static final Set<String> ROLES = Set.of("STUDENT", "PARENT", "ADMIN");

    private final MasterMapper mapper;
    private final PermissionService permissions;
    private final AuditLogService audit;

    public MasterDataService(MasterMapper mapper, PermissionService permissions, AuditLogService audit) {
        this.mapper = mapper;
        this.permissions = permissions;
        this.audit = audit;
    }

    // ---------------------------------------------------------------- 공통코드

    public List<CodeGroupRow> groups() {
        return mapper.findGroups();
    }

    private CodeGroupRow group(String group) {
        CodeGroupRow row = mapper.findGroup(group);
        if (row == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "코드 그룹을 찾을 수 없습니다.");
        }
        return row;
    }

    @Transactional
    public CodeGroupRow createGroup(String groupCode, String groupName, long actorId) {
        try {
            mapper.insertGroup(groupCode, groupName.trim(), actorId);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.DUPLICATED, "이미 있는 그룹 코드입니다.");
        }
        audit.log(actorId, AuditLogService.Actions.CODE_CHANGE, "COMMON_CODE_GROUP", null, null,
                Map.of("groupCode", groupCode, "groupName", groupName));
        return mapper.findGroup(groupCode);
    }

    public List<CodeRow> codes(String group) {
        group(group);
        return mapper.findCodes(group);
    }

    @Transactional
    public CodeRow createCode(String group, String code, String displayName, Integer sortOrder, long actorId) {
        group(group);
        try {
            mapper.insertCode(group, code, displayName.trim(), sortOrder == null ? 0 : sortOrder, actorId);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.DUPLICATED, "이미 있는 코드입니다.");
        }
        audit.log(actorId, AuditLogService.Actions.CODE_CHANGE, "COMMON_CODE", null, null,
                Map.of("groupCode", group, "code", code, "displayName", displayName));
        return mapper.findCode(group, code);
    }

    /** 코드 값은 바꾸지 않는다(데이터에 저장된 값). 표시명·순서·사용 여부만 바꾼다. */
    @Transactional
    public CodeRow updateCode(String group, String code, String displayName, Integer sortOrder, String useYn, long actorId) {
        CodeRow before = mapper.findCode(group, code);
        if (before == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "코드를 찾을 수 없습니다.");
        }
        mapper.updateCode(group, code, displayName == null ? before.displayName() : displayName.trim(),
                sortOrder == null ? before.sortOrder() : sortOrder, useYn == null ? before.useYn() : useYn, actorId);
        CodeRow after = mapper.findCode(group, code);
        audit.log(actorId, AuditLogService.Actions.CODE_CHANGE, "COMMON_CODE", null, before, after);
        return after;
    }

    // ---------------------------------------------------------------- 메뉴

    public List<MenuRow> menus() {
        return mapper.findMenus();
    }

    private MenuRow menu(long id) {
        MenuRow row = mapper.findMenu(id);
        if (row == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "메뉴를 찾을 수 없습니다.");
        }
        return row;
    }

    private void checkParent(Long parentId, String area, Long selfId) {
        if (parentId == null) {
            return;
        }
        MenuRow parent = menu(parentId);
        if (!parent.area().equals(area)) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "상위 메뉴와 영역(USER/ADMIN)이 같아야 합니다.");
        }
        // 자기 자신이나 자기 하위를 상위로 둘 수 없다
        Long cursor = parentId;
        Set<Long> seen = new HashSet<>();
        while (cursor != null && seen.add(cursor)) {
            if (cursor.equals(selfId)) {
                throw new BusinessException(ErrorCode.VALIDATION_FAILED, "메뉴 계층이 순환합니다.");
            }
            cursor = menu(cursor).parentId();
        }
    }

    @Transactional
    public MenuRow createMenu(MenuInput in, long actorId) {
        checkParent(in.parentId(), in.area(), null);
        MenuInput normalized = new MenuInput(in.menuCode(), in.parentId(), in.area(), in.name().trim(), in.path().trim(),
                in.sortOrder() == null ? 0 : in.sortOrder(), in.useYn() == null ? "Y" : in.useYn());
        try {
            mapper.insertMenu(normalized, actorId);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.DUPLICATED, "이미 있는 메뉴 코드입니다.");
        }
        MenuRow row = mapper.findMenu(mapper.lastInsertId());
        audit.log(actorId, AuditLogService.Actions.MENU_CHANGE, "MENU", row.menuId(), null, row);
        permissions.reload();
        return row;
    }

    @Transactional
    public MenuRow updateMenu(long id, MenuInput in, long actorId) {
        MenuRow before = menu(id);
        Long parentId = in.parentId() == null ? before.parentId() : in.parentId();
        checkParent(parentId, before.area(), id);
        MenuInput merged = new MenuInput(before.menuCode(), parentId, before.area(),
                in.name() == null ? before.name() : in.name().trim(), in.path() == null ? before.path() : in.path().trim(),
                in.sortOrder() == null ? before.sortOrder() : in.sortOrder(), in.useYn() == null ? before.useYn() : in.useYn());
        mapper.updateMenu(id, merged, actorId);
        MenuRow after = mapper.findMenu(id);
        audit.log(actorId, AuditLogService.Actions.MENU_CHANGE, "MENU", id, before, after);
        permissions.reload();
        return after;
    }

    @Transactional
    public void deleteMenu(long id, long actorId) {
        MenuRow before = menu(id);
        if (mapper.countChildren(id) > 0) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "하위 메뉴가 있는 메뉴는 지울 수 없습니다.");
        }
        if (Set.of("AD-09", "AD-10").contains(before.menuCode())) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "메뉴·권한 관리 메뉴는 지울 수 없습니다.");
        }
        mapper.deletePermissionsOfMenu(id);
        mapper.deleteMenu(id);
        audit.log(actorId, AuditLogService.Actions.MENU_CHANGE, "MENU", id, before, null);
        permissions.reload();
    }

    // ---------------------------------------------------------------- 메뉴 권한

    private static void checkRole(String role) {
        if (!ROLES.contains(role)) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "역할은 STUDENT, PARENT, ADMIN 중 하나입니다.");
        }
    }

    public List<PermissionRow> permissionsOf(String role) {
        checkRole(role);
        return mapper.findPermissions(role);
    }

    /**
     * 역할의 권한 전체를 바꾼다(보내지 않은 메뉴는 권한 없음). 메뉴 영역이 역할과 맞아야 하고,
     * 관리자가 권한 관리(AD-10) 수정 권한을 스스로 잃는 변경은 거부한다.
     */
    @Transactional
    public List<PermissionRow> replacePermissions(String role, List<PermissionInput> inputs, long actorId) {
        checkRole(role);
        String area = "ADMIN".equals(role) ? "ADMIN" : "USER";
        Map<Long, MenuRow> menus = new java.util.HashMap<>();
        mapper.findMenus().forEach(m -> menus.put(m.menuId(), m));
        Set<Long> seen = new HashSet<>();
        for (PermissionInput p : inputs) {
            MenuRow m = p.menuId() == null ? null : menus.get(p.menuId());
            if (m == null || !area.equals(m.area())) {
                throw new BusinessException(ErrorCode.VALIDATION_FAILED, "역할 영역(" + area + ")의 메뉴만 지정할 수 있습니다.");
            }
            if (!seen.add(p.menuId())) {
                throw new BusinessException(ErrorCode.VALIDATION_FAILED, "같은 메뉴가 두 번 있습니다.");
            }
        }
        if ("ADMIN".equals(role)) {
            boolean keepsAdmin = inputs.stream().anyMatch(p -> "AD-10".equals(menus.get(p.menuId()).menuCode())
                    && p.canAccess() && p.canUpdate());
            if (!keepsAdmin) {
                throw new BusinessException(ErrorCode.INVALID_STATE, "관리자의 메뉴 권한 관리(AD-10) 수정 권한은 뺄 수 없습니다.");
            }
        }
        List<PermissionRow> before = mapper.findPermissions(role);
        mapper.deletePermissions(role);
        inputs.forEach(p -> mapper.insertPermission(role, p, actorId));
        List<PermissionRow> after = mapper.findPermissions(role);
        audit.log(actorId, AuditLogService.Actions.PERMISSION_CHANGE, "ROLE_MENU_PERMISSION", null,
                Map.of("role", role, "permissions", before), Map.of("role", role, "permissions", after));
        permissions.reload();
        return after;
    }
}
