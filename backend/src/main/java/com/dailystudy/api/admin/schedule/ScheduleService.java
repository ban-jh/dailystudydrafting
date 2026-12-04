package com.dailystudy.api.admin.schedule;

import com.dailystudy.api.admin.schedule.ScheduleMapper.DayRow;
import com.dailystudy.api.admin.schedule.ScheduleMapper.HolidayRow;
import com.dailystudy.api.admin.schedule.ScheduleMapper.ItemRow;
import com.dailystudy.api.admin.schedule.ScheduleMapper.SchedulableRow;
import com.dailystudy.api.common.audit.AuditLogService;
import com.dailystudy.api.common.cache.LearningCache;
import com.dailystudy.api.common.error.BusinessException;
import com.dailystudy.api.common.error.ErrorCode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * AD-06 일일 학습 스케줄 (10_기획 7장, 11_화면컨텐츠 7.6).
 * - 날짜 × 학년 단위. 한 날짜에 교과서가 다른 챕터를 함께 배정할 수 있다.
 * - 저장·게시 때마다 모든 항목이 스케줄 가능(현재 제공 버전이 승인·필수 구성 완료)한지 서버에서 다시 검사한다.
 * - 학생에게는 항목 챕터의 "현재 제공 버전"을 보여준다. SCHEDULE_ITEM.PACKAGE_ID 는 배정 시점 버전 기록이다.
 * - 게시 후 수정은 즉시 반영되고 감사 로그(SCHEDULE_UPDATE)를 남긴다.
 */
@Service
public class ScheduleService {

    public record MonthView(String month, String grade, List<DayRow> days, List<HolidayRow> holidays) {
    }

    public record ItemView(Long scheduleItemId, Long chapterId, String chapterTitle, Long subjectId, String subjectName,
            Long textbookId, String textbookName, Long packageId, Integer version, Integer sortOrder,
            boolean schedulable) {
    }

    public record DayView(Long scheduleDayId, LocalDate studyDate, String schoolLevel, String grade, String status,
            LocalTime publishTime, LocalDateTime publishedAt, List<ItemView> items, HolidayRow holiday) {
    }

    public record SaveInput(String schoolLevel, String grade, LocalTime publishTime, List<Long> chapterIds) {
    }

    public record PreviewItem(Long scheduleItemId, Long chapterId, String chapterTitle, String subjectName,
            String textbookName, Integer version) {
    }

    public record PreviewView(Long scheduleDayId, LocalDate studyDate, String grade, List<Long> textbookIds,
            Map<String, List<PreviewItem>> itemsBySubject, int itemCount) {
    }

    /** 스케줄에 넣을 수 없는 항목이 있을 때 409 와 함께 그 항목을 알려준다. */
    public static class NotSchedulableException extends BusinessException {
        private final List<Long> chapterIds;

        public NotSchedulableException(List<Long> chapterIds, String message) {
            super(ErrorCode.INVALID_STATE, message);
            this.chapterIds = chapterIds;
        }

        public List<Long> chapterIds() {
            return chapterIds;
        }
    }

    private final ScheduleMapper mapper;
    private final AuditLogService audit;
    private final LearningCache cache;

    public ScheduleService(ScheduleMapper mapper, AuditLogService audit, LearningCache cache) {
        this.mapper = mapper;
        this.audit = audit;
        this.cache = cache;
    }

    private static void checkGrade(String schoolLevel, String grade) {
        if (grade == null || !grade.matches("(MIDDLE|HIGH)_[1-3]")
                || (schoolLevel != null && !grade.startsWith(schoolLevel + "_"))) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "학교급·학년을 확인하세요.");
        }
    }

    public MonthView month(String month, String schoolLevel, String grade) {
        checkGrade(schoolLevel, grade);
        YearMonth ym;
        try {
            ym = YearMonth.parse(month);
        } catch (DateTimeParseException e) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "month 는 YYYY-MM 형식입니다.");
        }
        return new MonthView(month, grade, mapper.findDays(grade, ym.atDay(1), ym.atEndOfMonth()),
                mapper.findHolidays(ym.atDay(1), ym.atEndOfMonth()));
    }

    public DayView day(LocalDate date, String schoolLevel, String grade) {
        checkGrade(schoolLevel, grade);
        DayRow day = mapper.findDay(date, grade);
        HolidayRow holiday = mapper.findHolidayByDate(date);
        if (day == null) {
            return new DayView(null, date, grade.substring(0, grade.indexOf('_')), grade, null, LocalTime.MIDNIGHT, null,
                    List.of(), holiday);
        }
        return dayView(day, holiday);
    }

    private DayView dayView(DayRow day, HolidayRow holiday) {
        List<ItemView> items = mapper.findItems(day.scheduleDayId()).stream()
                .map(i -> new ItemView(i.scheduleItemId(), i.chapterId(), i.chapterTitle(), i.subjectId(), i.subjectName(),
                        i.textbookId(), i.textbookName(), i.packageId(), i.version(), i.sortOrder(),
                        i.servingPackageId() != null))
                .toList();
        return new DayView(day.scheduleDayId(), day.studyDate(), day.schoolLevel(), day.grade(), day.status(),
                day.publishTime(), day.publishedAt(), items, holiday);
    }

    /** 각 챕터의 현재 제공 버전을 찾는다. 하나라도 없거나 학년이 다르면 409 와 해당 챕터 목록. */
    private Map<Long, SchedulableRow> requireSchedulable(List<Long> chapterIds, String grade) {
        Map<Long, SchedulableRow> result = new LinkedHashMap<>();
        List<Long> bad = new ArrayList<>();
        for (Long chapterId : chapterIds) {
            SchedulableRow row = mapper.findSchedulableChapter(chapterId);
            if (row == null || !grade.equals(row.grade())) {
                bad.add(chapterId);
            } else {
                result.put(chapterId, row);
            }
        }
        if (!bad.isEmpty()) {
            throw new NotSchedulableException(bad,
                    "스케줄에 넣을 수 없는 챕터가 있습니다(승인·필수 구성 완료가 아니거나 학년이 다름): " + bad);
        }
        return result;
    }

    @Transactional
    public DayView save(LocalDate date, SaveInput in, long actorId) {
        checkGrade(in.schoolLevel(), in.grade());
        List<Long> chapterIds = in.chapterIds() == null ? List.of() : in.chapterIds();
        if (new HashSet<>(chapterIds).size() != chapterIds.size()) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "같은 챕터를 한 날짜에 두 번 넣을 수 없습니다.");
        }
        Map<Long, SchedulableRow> schedulable = requireSchedulable(chapterIds, in.grade());
        LocalTime publishTime = in.publishTime() == null ? LocalTime.MIDNIGHT : in.publishTime();

        DayRow day = mapper.findDay(date, in.grade());
        if (day == null) {
            mapper.insertDay(date, in.grade().substring(0, in.grade().indexOf('_')), in.grade(), publishTime, actorId);
            day = mapper.findDayById(mapper.lastInsertId());
        } else {
            mapper.lockDay(day.scheduleDayId());
            mapper.updatePublishTime(day.scheduleDayId(), publishTime, actorId);
            if ("CANCELED".equals(day.status())) {
                mapper.updateStatus(day.scheduleDayId(), "DRAFT", actorId);
            }
        }
        DayView before = dayView(day, null);

        // 기존 항목: 남는 챕터는 순서만 바꾸고, 빠진 챕터는 지운다(학생 풀이 기록이 있으면 거부)
        Map<Long, ItemRow> existing = new HashMap<>();
        for (ItemRow item : mapper.findItems(day.scheduleDayId())) {
            existing.put(item.chapterId(), item);
        }
        Set<Long> keep = new HashSet<>(chapterIds);
        for (ItemRow item : existing.values()) {
            if (!keep.contains(item.chapterId())) {
                if (mapper.countAttemptsForItem(item.scheduleItemId()) > 0) {
                    throw new BusinessException(ErrorCode.INVALID_STATE,
                            "학생 풀이 기록이 있는 항목은 뺄 수 없습니다: " + item.chapterTitle());
                }
                mapper.deleteOverridesForItem(item.scheduleItemId());
                mapper.deleteItem(item.scheduleItemId());
            }
        }
        for (int i = 0; i < chapterIds.size(); i++) {
            Long chapterId = chapterIds.get(i);
            ItemRow item = existing.get(chapterId);
            if (item != null) {
                mapper.updateItemSort(item.scheduleItemId(), i + 1, actorId);
            } else {
                mapper.insertItem(day.scheduleDayId(), schedulable.get(chapterId).packageId(), chapterId, i + 1, actorId);
            }
        }

        DayRow saved = mapper.findDayById(day.scheduleDayId());
        DayView after = dayView(saved, mapper.findHolidayByDate(date));
        if ("PUBLISHED".equals(saved.status())) {
            audit.log(actorId, AuditLogService.Actions.SCHEDULE_UPDATE, "SCHEDULE_DAY", saved.scheduleDayId(),
                    summary(before), summary(after));
            cache.bumpGlobal();
        }
        return after;
    }

    private static Map<String, Object> summary(DayView v) {
        return Map.of("status", String.valueOf(v.status()), "publishTime", String.valueOf(v.publishTime()),
                "chapterIds", v.items().stream().map(ItemView::chapterId).toList());
    }

    private DayRow lockedDay(long scheduleDayId) {
        if (mapper.lockDay(scheduleDayId) == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "스케줄을 찾을 수 없습니다.");
        }
        return mapper.findDayById(scheduleDayId);
    }

    @Transactional
    public DayView publish(long scheduleDayId, long actorId) {
        DayRow day = lockedDay(scheduleDayId);
        if ("PUBLISHED".equals(day.status())) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "이미 게시된 스케줄입니다.");
        }
        List<ItemRow> items = mapper.findItems(scheduleDayId);
        if (items.isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "배정된 콘텐츠가 없는 날은 게시할 수 없습니다.");
        }
        requireSchedulable(items.stream().map(ItemRow::chapterId).toList(), day.grade());
        mapper.publish(scheduleDayId, actorId);
        audit.log(actorId, AuditLogService.Actions.SCHEDULE_PUBLISH, "SCHEDULE_DAY", scheduleDayId,
                Map.of("status", day.status()), Map.of("status", "PUBLISHED", "date", day.studyDate().toString(),
                        "grade", day.grade(), "itemCount", items.size()));
        cache.bumpGlobal();
        return dayView(mapper.findDayById(scheduleDayId), mapper.findHolidayByDate(day.studyDate()));
    }

    @Transactional
    public DayView cancel(long scheduleDayId, long actorId) {
        DayRow day = lockedDay(scheduleDayId);
        if (!"PUBLISHED".equals(day.status())) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "게시된 스케줄만 게시 취소할 수 있습니다.");
        }
        mapper.updateStatus(scheduleDayId, "CANCELED", actorId);
        audit.log(actorId, AuditLogService.Actions.SCHEDULE_CANCEL, "SCHEDULE_DAY", scheduleDayId,
                Map.of("status", "PUBLISHED"), Map.of("status", "CANCELED"));
        cache.bumpGlobal();
        return dayView(mapper.findDayById(scheduleDayId), mapper.findHolidayByDate(day.studyDate()));
    }

    public List<SchedulableRow> schedulable(String grade, Long subjectId, Long textbookId, String keyword) {
        return mapper.findSchedulable(grade, subjectId, textbookId, keyword);
    }

    /** 교과서 조합을 고른 학생이 이 날 받게 될 항목(공통 챕터 포함, 사용 중지 제외). */
    public PreviewView preview(long scheduleDayId, List<Long> textbookIds) {
        DayRow day = mapper.findDayById(scheduleDayId);
        if (day == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "스케줄을 찾을 수 없습니다.");
        }
        Set<Long> chosen = new HashSet<>(textbookIds);
        Map<String, List<PreviewItem>> bySubject = new LinkedHashMap<>();
        int count = 0;
        for (ItemRow i : mapper.findItems(scheduleDayId)) {
            boolean visible = i.servingPackageId() != null && (i.textbookId() == null || chosen.contains(i.textbookId()));
            if (visible) {
                bySubject.computeIfAbsent(i.subjectName(), k -> new ArrayList<>()).add(new PreviewItem(i.scheduleItemId(),
                        i.chapterId(), i.chapterTitle(), i.subjectName(), i.textbookName(), i.version()));
                count++;
            }
        }
        return new PreviewView(scheduleDayId, day.studyDate(), day.grade(), textbookIds, bySubject, count);
    }
}
