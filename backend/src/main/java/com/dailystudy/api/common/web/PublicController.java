package com.dailystudy.api.common.web;

import com.dailystudy.api.common.error.BusinessException;
import com.dailystudy.api.common.error.ErrorCode;
import com.dailystudy.api.common.response.ApiResponse;
import com.dailystudy.api.common.settings.ServiceSettings;
import com.dailystudy.api.common.storage.FileStorage;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 로그인 없이 쓰는 API.
 * GET /api/public/status : 점검 모드·가입 허용·게시 중 공지 (모든 화면 상단 배너, 점검 화면)
 * GET /api/public/codes  : 공통코드 표시명 (상태·학년 등 라벨)
 * GET /api/public/files/** : 업로드 이미지
 */
@RestController
@RequestMapping("/api/public")
public class PublicController {

    public record NoticeItem(Long noticeId, String title, String body, LocalDateTime startAt, LocalDateTime endAt) {
    }

    public record ServiceStatus(boolean maintenance, boolean signupEnabled, List<NoticeItem> notices,
            OffsetDateTime serverTime) {
    }

    public record CodeItem(String groupCode, String code, String displayName, Integer sortOrder) {
    }

    @Mapper
    public interface PublicMapper {
        @Select("""
                SELECT NOTICE_ID, TITLE, BODY, START_AT, END_AT FROM NOTICE
                WHERE STATUS = 'PUBLISHED'
                  AND (START_AT IS NULL OR START_AT <= NOW())
                  AND (END_AT IS NULL OR END_AT > NOW())
                ORDER BY NOTICE_ID DESC
                """)
        List<NoticeItem> activeNotices();

        @Select("""
                <script>
                SELECT c.GROUP_CODE, c.CODE, c.DISPLAY_NAME, c.SORT_ORDER
                FROM COMMON_CODE c JOIN COMMON_CODE_GROUP g ON g.GROUP_CODE = c.GROUP_CODE
                WHERE c.USE_YN = 'Y' AND g.USE_YN = 'Y'
                <if test="groups != null and groups.size() > 0">
                  AND c.GROUP_CODE IN <foreach collection="groups" item="g" open="(" separator="," close=")">#{g}</foreach>
                </if>
                ORDER BY c.GROUP_CODE, c.SORT_ORDER, c.CODE
                </script>
                """)
        List<CodeItem> codes(@Param("groups") List<String> groups);
    }

    private final ServiceSettings settings;
    private final PublicMapper mapper;
    private final FileStorage storage;

    public PublicController(ServiceSettings settings, PublicMapper mapper, FileStorage storage) {
        this.settings = settings;
        this.mapper = mapper;
        this.storage = storage;
    }

    @GetMapping("/status")
    public ApiResponse<ServiceStatus> status() {
        return ApiResponse.ok(new ServiceStatus(
                settings.bool(ServiceSettings.MAINTENANCE_MODE),
                settings.bool(ServiceSettings.SIGNUP_ENABLED),
                mapper.activeNotices(),
                OffsetDateTime.now(ZoneId.of(settings.get(ServiceSettings.TIMEZONE, "Asia/Seoul")))));
    }

    /** groups 를 비우면 사용 중인 전체 코드. 응답: { 그룹코드: [ {code, displayName} ] } */
    @GetMapping("/codes")
    public ApiResponse<Map<String, List<CodeItem>>> codes(@RequestParam(required = false) String groups) {
        List<String> groupList = groups == null || groups.isBlank() ? List.of()
                : Arrays.stream(groups.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
        Map<String, List<CodeItem>> result = new LinkedHashMap<>();
        for (CodeItem item : mapper.codes(groupList)) {
            result.computeIfAbsent(item.groupCode(), k -> new java.util.ArrayList<>()).add(item);
        }
        return ApiResponse.ok(result);
    }

    @GetMapping("/files/**")
    public ResponseEntity<Resource> file(HttpServletRequest request) throws IOException {
        String relative = request.getRequestURI().substring(request.getContextPath().length() + "/api/public/files/".length());
        Path path = storage.resolve(relative).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        String type = Files.probeContentType(path);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(365, TimeUnit.DAYS).cachePublic())
                .contentType(type == null ? MediaType.APPLICATION_OCTET_STREAM : MediaType.parseMediaType(type))
                .body(new FileSystemResource(path));
    }
}
