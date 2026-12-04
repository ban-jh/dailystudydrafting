package com.dailystudy.api.user.student;

import com.dailystudy.api.common.cache.LearningCache;
import com.dailystudy.api.common.error.BusinessException;
import com.dailystudy.api.common.error.ErrorCode;
import com.dailystudy.api.common.time.AppClock;
import com.dailystudy.api.user.student.StudentMapper.AssignedItemRow;
import com.dailystudy.api.user.student.StudentMapper.EventRow;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * ST-08 학습 일정 (11_화면컨텐츠 7.3): 월간 달력(배정 학습·학생 일정·공휴일), 방학·학교 휴일·시험 일정,
 * 개인 학습일 조정. 학생 데이터만 바꾸며 관리자 스케줄·콘텐츠 상태는 바꾸지 않는다.
 */
@Service
public class StudentCalendarService {

    public static final int MOVE_BACK_DAYS = 7;
    public static final int MOVE_AHEAD_DAYS = 90;
    private static final Set<String> EVENT_TYPES = Set.of("VACATION", "SCHOOL_HOLIDAY", "MIDTERM", "FINAL");

    public record CalendarItem(Long scheduleItemId, LocalDate date, LocalDate originalDate, boolean moved,
            Long chapterId, String chapterTitle, Long subjectId, String subjectName, String textbookName,
            boolean completed, boolean movable) {
    }

    public record EventView(Long eventId, String eventType, String title, LocalDate startDate, LocalDate endDate,
            List<Long> subjectIds) {
    }

    public record HolidayView(LocalDate date, String name, String holidayType) {
    }

    public record CalendarView(String month, LocalDate today, List<CalendarItem> items, List<EventView> events,
            List<HolidayView> holidays) {
    }

    public record EventInput(String eventType, String title, LocalDate startDate, LocalDate endDate, List<Long> subjectIds) {
    }

    private final StudentMapper mapper;
    private final StudyService study;
    private final AppClock clock;
    private final LearningCache cache;
    private final JsonMapper json;

    public StudentCalendarService(StudentMapper mapper, StudyService study, AppClock clock, LearningCache cache,
            JsonMapper json) {
        this.mapper = mapper;
        this.study = study;
        this.clock = clock;
        this.cache = cache;
        this.json = json;
    }

    /** 옮길 수 있는 항목: 원래 날짜가 오늘 이후이거나, 지난 7일 안이면서 아직 완료하지 않은 것. */
    static boolean movable(LocalDate originalDate, boolean completed, LocalDate today) {
        return !originalDate.isBefore(today)
                || (!completed && !originalDate.isBefore(today.minusDays(MOVE_BACK_DAYS)));
    }

    public CalendarView calendar(long studentId, String month) {
        YearMonth ym;
        try {
            ym = YearMonth.parse(month);
        } catch (DateTimeParseException | NullPointerException e) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "month 는 YYYY-MM 형식입니다.");
        }
        LocalDate from = ym.atDay(1);
        LocalDate to = ym.atEndOfMonth();
        LocalDate today = clock.today();
        List<CalendarItem> items = mapper.findAssigned(studentId, study.grade(studentId), from, to).stream()
                .map(r -> new CalendarItem(r.scheduleItemId(), r.effectiveDate(), r.originalDate(), r.moved(),
                        r.chapterId(), r.chapterTitle(), r.subjectId(), r.subjectName(), r.textbookName(), r.completed(),
                        movable(r.originalDate(), r.completed(), today)))
                .toList();
        List<HolidayView> holidays = mapper.findHolidays(from, to).stream()
                .map(h -> new HolidayView(h.holidayDate(), h.name(), h.holidayType())).toList();
        return new CalendarView(month, today, items, mapper.findEvents(studentId, from, to).stream().map(this::eventView).toList(),
                holidays);
    }

    private EventView eventView(EventRow e) {
        List<Long> subjects = e.subjects() == null || e.subjects().isBlank() ? List.of()
                : json.readValue(e.subjects(), new TypeReference<List<Long>>() { });
        return new EventView(e.eventId(), e.eventType(), e.title(), e.startDate(), e.endDate(), subjects);
    }

    // ---------------------------------------------------------------- 학생 일정

    private String validateEvent(long studentId, EventInput in) {
        if (!EVENT_TYPES.contains(in.eventType())) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "일정 유형은 VACATION, SCHOOL_HOLIDAY, MIDTERM, FINAL 중 하나입니다.");
        }
        if (in.endDate().isBefore(in.startDate())) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "종료일은 시작일보다 빠를 수 없습니다.");
        }
        if (in.startDate().plusDays(366).isBefore(in.endDate())) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "일정은 1년을 넘을 수 없습니다.");
        }
        boolean exam = "MIDTERM".equals(in.eventType()) || "FINAL".equals(in.eventType());
        List<Long> subjects = in.subjectIds() == null ? List.of() : in.subjectIds();
        if (!exam && !subjects.isEmpty()) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "시험 일정에만 과목을 지정합니다.");
        }
        if (subjects.isEmpty()) {
            return null;
        }
        Set<Long> mine = Set.copyOf(mapper.findCourses(studentId).stream().map(StudentMapper.CourseRow::subjectId).toList());
        if (!mine.containsAll(subjects)) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "수강 과목만 시험 과목으로 지정할 수 있습니다.");
        }
        return json.writeValueAsString(subjects.stream().distinct().toList());
    }

    @Transactional
    public EventView createEvent(long studentId, EventInput in) {
        String subjects = validateEvent(studentId, in);
        mapper.insertEvent(studentId, in.eventType(), in.title().trim(), in.startDate(), in.endDate(), subjects);
        cache.bumpStudent(studentId);
        return eventView(mapper.findEvent(studentId, mapper.lastInsertId()));
    }

    @Transactional
    public EventView updateEvent(long studentId, long eventId, EventInput in) {
        String subjects = validateEvent(studentId, in);
        if (mapper.updateEvent(studentId, eventId, in.eventType(), in.title().trim(), in.startDate(), in.endDate(), subjects) == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "일정을 찾을 수 없습니다.");
        }
        cache.bumpStudent(studentId);
        return eventView(mapper.findEvent(studentId, eventId));
    }

    @Transactional
    public void deleteEvent(long studentId, long eventId) {
        if (mapper.deleteEvent(studentId, eventId) == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "일정을 찾을 수 없습니다.");
        }
        cache.bumpStudent(studentId);
    }

    // ---------------------------------------------------------------- 개인 학습일 조정

    private AssignedItemRow assigned(long studentId, long itemId) {
        AssignedItemRow item = mapper.findAssignedItem(studentId, study.grade(studentId), itemId);
        if (item == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "배정된 학습을 찾을 수 없습니다.");
        }
        return item;
    }

    /** 배정 항목을 다른 날(오늘 이후)로 옮긴다. 원래 날짜로 옮기면 조정을 지운다. */
    @Transactional
    public CalendarItem move(long studentId, long itemId, LocalDate movedDate) {
        AssignedItemRow item = assigned(studentId, itemId);
        LocalDate today = clock.today();
        if (!movable(item.originalDate(), item.completed(), today)) {
            throw new BusinessException(ErrorCode.INVALID_STATE,
                    "오늘 이후 학습이나 지난 7일 안의 미완료 학습만 옮길 수 있습니다.");
        }
        if (movedDate.isBefore(today) || movedDate.isAfter(today.plusDays(MOVE_AHEAD_DAYS))) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "오늘부터 " + MOVE_AHEAD_DAYS + "일 안의 날짜로만 옮길 수 있습니다.");
        }
        if (movedDate.equals(item.originalDate())) {
            mapper.deleteOverride(studentId, itemId);
        } else {
            mapper.upsertOverride(studentId, itemId, item.originalDate(), movedDate);
        }
        cache.bumpStudent(studentId);
        AssignedItemRow after = assigned(studentId, itemId);
        return new CalendarItem(after.scheduleItemId(), after.effectiveDate(), after.originalDate(), after.moved(),
                after.chapterId(), after.chapterTitle(), after.subjectId(), after.subjectName(), after.textbookName(),
                after.completed(), movable(after.originalDate(), after.completed(), today));
    }

    @Transactional
    public CalendarItem revert(long studentId, long itemId) {
        AssignedItemRow item = assigned(studentId, itemId);
        if (mapper.deleteOverride(studentId, itemId) == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "옮긴 기록이 없습니다.");
        }
        cache.bumpStudent(studentId);
        LocalDate today = clock.today();
        return new CalendarItem(item.scheduleItemId(), item.originalDate(), item.originalDate(), false, item.chapterId(),
                item.chapterTitle(), item.subjectId(), item.subjectName(), item.textbookName(), item.completed(),
                movable(item.originalDate(), item.completed(), today));
    }
}
