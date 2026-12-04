package com.dailystudy.api.common.permission;

import com.dailystudy.api.common.security.Role;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * 메뉴와 역할별 권한을 메모리에 두고 권한 검사·메뉴 트리를 만든다.
 * 파일럿은 시드로만 바뀌므로 60초 주기로 다시 읽고, 2차 관리 API 가 바꾸면 즉시 {@link #reload()} 한다.
 * MENU.USE_YN 은 메뉴 트리 노출 여부만 정한다(권한 검사는 ROLE_MENU_PERMISSION 으로 한다).
 */
@Service
public class PermissionService {

    public record MenuRow(Long menuId, String menuCode, Long parentId, String area, String name, String path,
            Integer sortOrder, String useYn) {
    }

    public record PermissionRow(String role, Long menuId, boolean canAccess, boolean canRead, boolean canCreate,
            boolean canUpdate, boolean canDelete) {
    }

    public record MenuNode(String menuCode, String name, String path, List<String> actions, List<MenuNode> children) {
    }

    @Mapper
    public interface MenuMapper {
        @Select("SELECT MENU_ID, MENU_CODE, PARENT_ID, AREA, NAME, PATH, SORT_ORDER, USE_YN FROM MENU ORDER BY SORT_ORDER, MENU_ID")
        List<MenuRow> findMenus();

        @Select("""
                SELECT ROLE, MENU_ID, CAN_ACCESS, CAN_READ, CAN_CREATE, CAN_UPDATE, CAN_DELETE
                FROM ROLE_MENU_PERMISSION
                """)
        List<PermissionRow> findPermissions();

        @Select("""
                SELECT ROLE, MENU_ID, CAN_ACCESS, CAN_READ, CAN_CREATE, CAN_UPDATE, CAN_DELETE
                FROM ROLE_MENU_PERMISSION WHERE ROLE = #{role}
                """)
        List<PermissionRow> findPermissionsByRole(@Param("role") String role);
    }

    private final MenuMapper mapper;
    private volatile List<MenuRow> menus = List.of();
    private volatile Map<String, Map<String, PermissionRow>> byRoleAndCode = Map.of();

    public PermissionService(MenuMapper mapper) {
        this.mapper = mapper;
    }

    @Scheduled(initialDelay = 0, fixedDelay = 60_000)
    public synchronized void reload() {
        List<MenuRow> loadedMenus = mapper.findMenus();
        Map<Long, String> codeById = new HashMap<>();
        loadedMenus.forEach(m -> codeById.put(m.menuId(), m.menuCode()));
        Map<String, Map<String, PermissionRow>> next = new HashMap<>();
        for (PermissionRow p : mapper.findPermissions()) {
            String code = codeById.get(p.menuId());
            if (code != null) {
                next.computeIfAbsent(p.role(), r -> new HashMap<>()).put(code, p);
            }
        }
        menus = loadedMenus;
        byRoleAndCode = next;
    }

    private void ensureLoaded() {
        if (menus.isEmpty()) {
            reload();
        }
    }

    public boolean allows(Role role, String menuCode, MenuAccess.Action action) {
        ensureLoaded();
        PermissionRow p = byRoleAndCode.getOrDefault(role.name(), Map.of()).get(menuCode);
        if (p == null || !p.canAccess()) {
            return false;
        }
        return switch (action) {
            case ACCESS -> true;
            case READ -> p.canRead();
            case CREATE -> p.canCreate();
            case UPDATE -> p.canUpdate();
            case DELETE -> p.canDelete();
        };
    }

    /** 역할이 접근할 수 있고 사용 중(USE_YN=Y)인 메뉴의 트리. 상위가 숨겨지면 하위도 숨긴다. */
    public List<MenuNode> menuTree(Role role, String area) {
        ensureLoaded();
        Map<String, PermissionRow> perms = byRoleAndCode.getOrDefault(role.name(), Map.of());
        Map<Long, List<MenuRow>> children = new LinkedHashMap<>();
        List<MenuRow> roots = new ArrayList<>();
        for (MenuRow m : menus) {
            if (!area.equals(m.area()) || !"Y".equals(m.useYn())) {
                continue;
            }
            if (m.parentId() == null) {
                roots.add(m);
            } else {
                children.computeIfAbsent(m.parentId(), k -> new ArrayList<>()).add(m);
            }
        }
        return build(roots, children, perms);
    }

    private List<MenuNode> build(List<MenuRow> rows, Map<Long, List<MenuRow>> children, Map<String, PermissionRow> perms) {
        List<MenuNode> result = new ArrayList<>();
        rows.stream().sorted(Comparator.comparing(MenuRow::sortOrder)).forEach(m -> {
            PermissionRow p = perms.get(m.menuCode());
            if (p == null || !p.canAccess()) {
                return;
            }
            List<String> actions = new ArrayList<>();
            if (p.canRead()) actions.add("READ");
            if (p.canCreate()) actions.add("CREATE");
            if (p.canUpdate()) actions.add("UPDATE");
            if (p.canDelete()) actions.add("DELETE");
            result.add(new MenuNode(m.menuCode(), m.name(), m.path(), actions,
                    build(children.getOrDefault(m.menuId(), List.of()), children, perms)));
        });
        return result;
    }
}
