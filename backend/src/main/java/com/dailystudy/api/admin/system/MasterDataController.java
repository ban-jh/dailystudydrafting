package com.dailystudy.api.admin.system;

import com.dailystudy.api.common.permission.MenuAccess;
import com.dailystudy.api.common.permission.MenuAccess.Action;
import com.dailystudy.api.common.response.ApiResponse;
import com.dailystudy.api.common.security.AuthUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 2차 관리 API (14_API목록 7장): AD-08 공통코드, AD-09 메뉴, AD-10 메뉴 권한.
 * 관리자 메뉴 트리 조회(GET /api/admin/menus)와 겹치지 않도록 /api/admin/system 아래에 둔다.
 */
@RestController
@RequestMapping("/api/admin/system")
public class MasterDataController {

    public record GroupRequest(@NotBlank @Pattern(regexp = "[A-Z][A-Z0-9_]{1,49}", message = "그룹 코드는 영문 대문자·숫자·밑줄입니다.") String groupCode,
            @NotBlank @Size(max = 100) String groupName) {
    }

    public record CodeRequest(@NotBlank @Pattern(regexp = "[A-Z0-9_]{1,50}", message = "코드는 영문 대문자·숫자·밑줄입니다.") String code,
            @NotBlank @Size(max = 100) String displayName, Integer sortOrder) {
    }

    public record CodeUpdateRequest(@Size(max = 100) String displayName, Integer sortOrder,
            @Pattern(regexp = "Y|N") String useYn) {
    }

    public record MenuRequest(@NotBlank @Size(max = 20) String menuCode, Long parentId,
            @NotBlank @Pattern(regexp = "USER|ADMIN") String area, @NotBlank @Size(max = 50) String name,
            @NotBlank @Size(max = 200) String path, Integer sortOrder, @Pattern(regexp = "Y|N") String useYn) {
    }

    public record MenuUpdateRequest(Long parentId, @Size(max = 50) String name, @Size(max = 200) String path,
            Integer sortOrder, @Pattern(regexp = "Y|N") String useYn) {
    }

    private final MasterDataService master;

    public MasterDataController(MasterDataService master) {
        this.master = master;
    }

    // ---------------------------------------------------------------- AD-08 공통코드

    @MenuAccess("AD-08")
    @GetMapping("/code-groups")
    public ApiResponse<List<MasterDataService.CodeGroupRow>> groups() {
        return ApiResponse.ok(master.groups());
    }

    @MenuAccess(value = "AD-08", action = Action.CREATE)
    @PostMapping("/code-groups")
    public ApiResponse<MasterDataService.CodeGroupRow> createGroup(@AuthenticationPrincipal AuthUser user,
            @Valid @RequestBody GroupRequest req) {
        return ApiResponse.ok(master.createGroup(req.groupCode(), req.groupName(), user.userId()));
    }

    @MenuAccess("AD-08")
    @GetMapping("/code-groups/{group}/codes")
    public ApiResponse<List<MasterDataService.CodeRow>> codes(@PathVariable String group) {
        return ApiResponse.ok(master.codes(group));
    }

    @MenuAccess(value = "AD-08", action = Action.CREATE)
    @PostMapping("/code-groups/{group}/codes")
    public ApiResponse<MasterDataService.CodeRow> createCode(@AuthenticationPrincipal AuthUser user,
            @PathVariable String group, @Valid @RequestBody CodeRequest req) {
        return ApiResponse.ok(master.createCode(group, req.code(), req.displayName(), req.sortOrder(), user.userId()));
    }

    @MenuAccess(value = "AD-08", action = Action.UPDATE)
    @PutMapping("/code-groups/{group}/codes/{code}")
    public ApiResponse<MasterDataService.CodeRow> updateCode(@AuthenticationPrincipal AuthUser user,
            @PathVariable String group, @PathVariable String code, @Valid @RequestBody CodeUpdateRequest req) {
        return ApiResponse.ok(master.updateCode(group, code, req.displayName(), req.sortOrder(), req.useYn(), user.userId()));
    }

    // ---------------------------------------------------------------- AD-09 메뉴

    @MenuAccess("AD-09")
    @GetMapping("/menus")
    public ApiResponse<List<MasterDataService.MenuRow>> menus() {
        return ApiResponse.ok(master.menus());
    }

    @MenuAccess(value = "AD-09", action = Action.CREATE)
    @PostMapping("/menus")
    public ApiResponse<MasterDataService.MenuRow> createMenu(@AuthenticationPrincipal AuthUser user,
            @Valid @RequestBody MenuRequest req) {
        return ApiResponse.ok(master.createMenu(new MasterDataService.MenuInput(req.menuCode(), req.parentId(), req.area(),
                req.name(), req.path(), req.sortOrder(), req.useYn()), user.userId()));
    }

    @MenuAccess(value = "AD-09", action = Action.UPDATE)
    @PutMapping("/menus/{id}")
    public ApiResponse<MasterDataService.MenuRow> updateMenu(@AuthenticationPrincipal AuthUser user, @PathVariable long id,
            @Valid @RequestBody MenuUpdateRequest req) {
        return ApiResponse.ok(master.updateMenu(id, new MasterDataService.MenuInput(null, req.parentId(), null,
                req.name(), req.path(), req.sortOrder(), req.useYn()), user.userId()));
    }

    @MenuAccess(value = "AD-09", action = Action.DELETE)
    @DeleteMapping("/menus/{id}")
    public ApiResponse<Void> deleteMenu(@AuthenticationPrincipal AuthUser user, @PathVariable long id) {
        master.deleteMenu(id, user.userId());
        return ApiResponse.ok(null, "삭제했습니다.");
    }

    // ---------------------------------------------------------------- AD-10 메뉴 권한

    @MenuAccess("AD-10")
    @GetMapping("/permissions")
    public ApiResponse<List<MasterDataService.PermissionRow>> permissions(@RequestParam String role) {
        return ApiResponse.ok(master.permissionsOf(role));
    }

    /** body: 역할의 전체 권한 목록. 보내지 않은 메뉴는 권한이 없어진다. */
    @MenuAccess(value = "AD-10", action = Action.UPDATE)
    @PutMapping("/permissions")
    public ApiResponse<List<MasterDataService.PermissionRow>> replacePermissions(@AuthenticationPrincipal AuthUser user,
            @RequestParam String role, @RequestBody @NotNull List<MasterDataService.PermissionInput> permissions) {
        return ApiResponse.ok(master.replacePermissions(role, permissions, user.userId()));
    }
}
