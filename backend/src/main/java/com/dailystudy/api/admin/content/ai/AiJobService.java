package com.dailystudy.api.admin.content.ai;

import com.dailystudy.api.admin.content.ContentMapper;
import com.dailystudy.api.admin.content.ContentService;
import com.dailystudy.api.admin.content.ContentService.ChoiceInput;
import com.dailystudy.api.admin.content.ContentService.MaterialInput;
import com.dailystudy.api.admin.content.ContentService.QuestionInput;
import com.dailystudy.api.admin.content.CurriculumService;
import com.dailystudy.api.admin.content.ai.AiContentClient.GeneratedContent;
import com.dailystudy.api.admin.content.ai.AiContentClient.GeneratedQuestion;
import com.dailystudy.api.common.error.BusinessException;
import com.dailystudy.api.common.error.ErrorCode;
import com.dailystudy.api.common.response.PageQuery;
import com.dailystudy.api.common.response.PageResponse;
import com.dailystudy.api.common.time.AppClock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

/**
 * AI 콘텐츠 생성 작업(9단계). 요청 → 큐(QUEUED) → 워커가 생성(GENERATING) → 완료(GENERATED)/실패(FAILED).
 * 결과는 항상 새 DRAFT 콘텐츠 묶음(SOURCE_TYPE=AI)으로 저장되고, 같은 검수·승인 절차를 거쳐야 편성된다.
 * 생성이 실패해도 기존 승인 콘텐츠·스케줄은 건드리지 않는다.
 */
@Service
public class AiJobService {

    private static final Logger log = LoggerFactory.getLogger(AiJobService.class);

    public record JobParams(int materialCount, int checkCount, int basicCount, int advancedCount, String scopeMemo) {
    }

    public record JobRow(Long jobId, Long chapterId, String chapterTitle, Long requestedBy, String requestedByName,
            String requestParams, String status, String modelName, String promptVersion, Long resultPackageId,
            String errorMessage, LocalDateTime startedAt, LocalDateTime finishedAt, LocalDateTime createdAt) {
    }

    @Mapper
    public interface AiJobMapper {
        String SELECT = """
                SELECT j.JOB_ID, j.CHAPTER_ID, c.TITLE AS CHAPTER_TITLE, j.REQUESTED_BY, u.NAME AS REQUESTED_BY_NAME,
                       j.REQUEST_PARAMS, j.STATUS, j.MODEL_NAME, j.PROMPT_VERSION, j.RESULT_PACKAGE_ID, j.ERROR_MESSAGE,
                       j.STARTED_AT, j.FINISHED_AT, j.CREATED_AT
                FROM AI_GENERATION_JOB j JOIN CHAPTER c ON c.CHAPTER_ID = j.CHAPTER_ID JOIN `USER` u ON u.USER_ID = j.REQUESTED_BY
                """;

        @Select("SELECT LAST_INSERT_ID()")
        long lastInsertId();

        @Insert("""
                INSERT INTO AI_GENERATION_JOB (CHAPTER_ID, REQUESTED_BY, REQUEST_PARAMS, STATUS, PROMPT_VERSION, CREATED_BY)
                VALUES (#{chapterId}, #{actorId}, #{params}, 'QUEUED', #{promptVersion}, #{actorId})
                """)
        void insert(@Param("chapterId") long chapterId, @Param("actorId") long actorId, @Param("params") String params,
                @Param("promptVersion") String promptVersion);

        @Select(SELECT + " WHERE j.JOB_ID = #{jobId}")
        JobRow find(long jobId);

        @Select("""
                <script>
                """ + SELECT + """
                <where>
                  <if test="status != null and status != ''">AND j.STATUS = #{status}</if>
                  <if test="chapterId != null">AND j.CHAPTER_ID = #{chapterId}</if>
                </where>
                ORDER BY j.JOB_ID DESC LIMIT #{limit} OFFSET #{offset}
                </script>
                """)
        List<JobRow> search(@Param("status") String status, @Param("chapterId") Long chapterId,
                @Param("limit") int limit, @Param("offset") int offset);

        @Select("""
                <script>
                SELECT COUNT(*) FROM AI_GENERATION_JOB j
                <where>
                  <if test="status != null and status != ''">AND j.STATUS = #{status}</if>
                  <if test="chapterId != null">AND j.CHAPTER_ID = #{chapterId}</if>
                </where>
                </script>
                """)
        long count(@Param("status") String status, @Param("chapterId") Long chapterId);

        @Select("SELECT COUNT(*) FROM AI_GENERATION_JOB WHERE CREATED_AT >= CURDATE()")
        int countToday();

        @Select("SELECT COUNT(*) FROM AI_GENERATION_JOB WHERE CHAPTER_ID = #{chapterId} AND STATUS IN ('QUEUED', 'GENERATING')")
        int countActive(long chapterId);

        @Select("SELECT JOB_ID FROM AI_GENERATION_JOB WHERE STATUS = 'QUEUED' ORDER BY JOB_ID LIMIT 1")
        Long nextQueued();

        /** 다른 워커가 먼저 가져갔으면 0 */
        @Update("""
                UPDATE AI_GENERATION_JOB SET STATUS = 'GENERATING', STARTED_AT = NOW(), MODEL_NAME = #{model}
                WHERE JOB_ID = #{jobId} AND STATUS = 'QUEUED'
                """)
        int claim(@Param("jobId") long jobId, @Param("model") String model);

        @Update("""
                UPDATE AI_GENERATION_JOB SET STATUS = 'GENERATED', RESULT_PACKAGE_ID = #{packageId}, FINISHED_AT = NOW(),
                       ERROR_MESSAGE = NULL
                WHERE JOB_ID = #{jobId}
                """)
        void succeed(@Param("jobId") long jobId, @Param("packageId") long packageId);

        @Update("""
                UPDATE AI_GENERATION_JOB SET STATUS = 'FAILED', ERROR_MESSAGE = #{error}, FINISHED_AT = NOW()
                WHERE JOB_ID = #{jobId}
                """)
        void fail(@Param("jobId") long jobId, @Param("error") String error);

        /** 서버 재시작 등으로 멈춘 작업(10분 넘게 생성 중)을 실패로 돌린다. */
        @Update("""
                UPDATE AI_GENERATION_JOB SET STATUS = 'FAILED', ERROR_MESSAGE = '생성이 중단되었습니다. 다시 시도하세요.',
                       FINISHED_AT = NOW()
                WHERE STATUS = 'GENERATING' AND STARTED_AT < DATE_SUB(NOW(), INTERVAL 10 MINUTE)
                """)
        int failStale();
    }

    private final AiJobMapper jobs;
    private final ContentMapper contentMapper;
    private final ContentService contents;
    private final CurriculumService curriculum;
    private final AiContentClient ai;
    private final TransactionTemplate tx;
    private final JsonMapper json;
    private final AppClock clock;
    private final int dailyLimit;
    private final boolean workerEnabled;

    public AiJobService(AiJobMapper jobs, ContentMapper contentMapper, ContentService contents,
            CurriculumService curriculum, AiContentClient ai, TransactionTemplate tx, JsonMapper json, AppClock clock,
            @Value("${app.ai.daily-limit}") int dailyLimit, @Value("${app.ai.worker-enabled}") boolean workerEnabled) {
        this.jobs = jobs;
        this.contentMapper = contentMapper;
        this.contents = contents;
        this.curriculum = curriculum;
        this.ai = ai;
        this.tx = tx;
        this.json = json;
        this.clock = clock;
        this.dailyLimit = dailyLimit;
        this.workerEnabled = workerEnabled;
    }

    // ---------------------------------------------------------------- 요청·조회

    private JobParams withDefaults(JobParams p) {
        var min = contents.minimums();
        JobParams params = new JobParams(
                p == null || p.materialCount() <= 0 ? Math.max(1, min.materials()) : p.materialCount(),
                p == null || p.checkCount() <= 0 ? Math.max(1, min.check()) : p.checkCount(),
                p == null || p.basicCount() <= 0 ? Math.max(1, min.basic()) : p.basicCount(),
                p == null || p.advancedCount() <= 0 ? Math.max(1, min.advanced()) : p.advancedCount(),
                p == null || p.scopeMemo() == null ? null : p.scopeMemo().trim());
        if (params.materialCount() > 5 || params.checkCount() > 10 || params.basicCount() > 20 || params.advancedCount() > 10) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "한 번에 자료 5건, 기초 10·기본 20·심화 10문항까지 만들 수 있습니다.");
        }
        return params;
    }

    public JobRow request(long chapterId, JobParams requested, long actorId) {
        curriculum.chapter(chapterId);
        JobParams params = withDefaults(requested);
        return tx.execute(status -> {
            if (jobs.countToday() >= dailyLimit) {
                throw new BusinessException(ErrorCode.INVALID_STATE, "오늘 AI 생성 한도(" + dailyLimit + "건)를 모두 썼습니다.");
            }
            if (jobs.countActive(chapterId) > 0) {
                throw new BusinessException(ErrorCode.INVALID_STATE, "이 챕터의 생성 작업이 이미 진행 중입니다.");
            }
            if (contentMapper.countOpenPackages(chapterId) > 0) {
                throw new BusinessException(ErrorCode.INVALID_STATE,
                        "작성 중이거나 검수 중인 버전이 있습니다. 그 버전을 처리한 뒤 생성하세요.");
            }
            jobs.insert(chapterId, actorId, json.writeValueAsString(params), ClaudeContentClient.PROMPT_VERSION);
            return jobs.find(jobs.lastInsertId());
        });
    }

    /** 실패한 작업을 같은 조건으로 다시 요청한다(새 작업으로 기록, 이력 유지). */
    public JobRow retry(long jobId, long actorId) {
        JobRow job = job(jobId);
        if (!"FAILED".equals(job.status())) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "실패한 작업만 다시 시도할 수 있습니다.");
        }
        return request(job.chapterId(), json.readValue(job.requestParams(), JobParams.class), actorId);
    }

    public JobRow job(long jobId) {
        JobRow job = jobs.find(jobId);
        if (job == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "생성 작업을 찾을 수 없습니다.");
        }
        return job;
    }

    public PageResponse<JobRow> search(String status, Long chapterId, PageQuery q) {
        return PageResponse.of(jobs.search(status, chapterId, q.limit(), q.offset()), jobs.count(status, chapterId), q);
    }

    // ---------------------------------------------------------------- 워커

    @Scheduled(initialDelay = 10_000, fixedDelay = 5_000)
    public void poll() {
        if (!workerEnabled) {
            return;
        }
        jobs.failStale();
        while (processNext()) {
            // 큐가 빌 때까지 하나씩 처리한다
        }
    }

    /** 대기 작업 하나를 처리한다. 처리했으면 true. LLM 호출은 트랜잭션 밖에서 한다. */
    public boolean processNext() {
        Long jobId = jobs.nextQueued();
        if (jobId == null) {
            return false;
        }
        if (jobs.claim(jobId, ai.modelName()) == 0) {
            return true;
        }
        JobRow job = jobs.find(jobId);
        try {
            ContentMapper.ChapterRow chapter = curriculum.chapter(job.chapterId());
            JobParams params = json.readValue(job.requestParams(), JobParams.class);
            AiContentClient.Result result = ai.generate(new AiContentClient.Request(chapter.subjectName(),
                    chapter.grade(), chapter.title(), chapter.description(), params.scopeMemo(), params.materialCount(),
                    params.checkCount(), params.basicCount(), params.advancedCount()));
            validate(result.content(), params);
            long packageId = tx.execute(status -> save(job, result));
            jobs.succeed(jobId, packageId);
        } catch (AiContentClient.GenerationException | BusinessException e) {
            log.warn("AI 생성 실패 jobId={}: {}", jobId, e.getMessage());
            jobs.fail(jobId, truncate(e.getMessage()));
        } catch (RuntimeException e) {
            log.error("AI 생성 중 오류 jobId={}", jobId, e);
            jobs.fail(jobId, "생성 중 오류가 발생했습니다. 다시 시도하세요.");
        }
        return true;
    }

    private static String truncate(String s) {
        return s == null ? "알 수 없는 오류" : s.length() > 1000 ? s.substring(0, 1000) : s;
    }

    /** 출력 검증(10_기획 6장 자동 검사): 수량, 필수 필드, 정답 1개, 선택지 수·중복, 해설. 어긋나면 실패로 기록한다. */
    static void validate(GeneratedContent c, JobParams p) {
        if (c == null || c.materials() == null || c.questions() == null) {
            throw new AiContentClient.GenerationException("AI 응답 형식이 올바르지 않습니다.");
        }
        if (c.materials().size() != p.materialCount()) {
            throw new AiContentClient.GenerationException("학습자료 수가 요청과 다릅니다(" + c.materials().size() + "건).");
        }
        Map<String, Integer> expected = Map.of("CHECK", p.checkCount(), "BASIC", p.basicCount(), "ADVANCED", p.advancedCount());
        for (var e : expected.entrySet()) {
            long n = c.questions().stream().filter(q -> e.getKey().equals(q.questionSet())).count();
            if (n != e.getValue()) {
                throw new AiContentClient.GenerationException(e.getKey() + " 문항 수가 요청과 다릅니다(" + n + "문항).");
            }
        }
        for (var m : c.materials()) {
            if (blank(m.title()) || blank(m.bodyMd())) {
                throw new AiContentClient.GenerationException("제목이나 본문이 빈 학습자료가 있습니다.");
            }
        }
        for (GeneratedQuestion q : c.questions()) {
            if (blank(q.bodyMd()) || blank(q.explanationMd())) {
                throw new AiContentClient.GenerationException("문제나 해설이 빈 문항이 있습니다.");
            }
            try {
                ContentService.validateQuestion(toInput(q, "AI"));
            } catch (BusinessException e) {
                throw new AiContentClient.GenerationException("문항 형식 오류: " + e.getMessage());
            }
        }
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    static QuestionInput toInput(GeneratedQuestion q, String source) {
        List<ChoiceInput> choices = new ArrayList<>();
        if ("MULTIPLE_CHOICE".equals(q.questionType()) && q.choices() != null) {
            q.choices().forEach(ch -> choices.add(new ChoiceInput(null, ch.bodyMd(), ch.isCorrect())));
        }
        return new QuestionInput(q.questionSet(), q.questionType(), q.bodyMd(),
                "SHORT_ANSWER".equals(q.questionType()) ? q.answerText() : null, q.explanationMd(), null, source, null,
                choices);
    }

    /** 새 DRAFT 버전(SOURCE_TYPE=AI)에 저장한다. 그 사이 작성 중 버전이 생겼으면 실패로 처리한다. */
    private long save(JobRow job, AiContentClient.Result result) {
        long chapterId = job.chapterId();
        if (contentMapper.countOpenPackages(chapterId) > 0) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "생성 중에 작성 중 버전이 생겨 결과를 저장하지 않았습니다.");
        }
        contentMapper.insertPackage(chapterId, contentMapper.maxVersion(chapterId) + 1, "AI", job.requestedBy());
        long packageId = contentMapper.lastInsertId();
        String source = "AI 생성(" + result.modelName() + ", 프롬프트 " + ClaudeContentClient.PROMPT_VERSION + ", "
                + clock.today() + ") · 관리자 검수 필요";
        for (var m : result.content().materials()) {
            contents.insertMaterialRaw(packageId, new MaterialInput(m.title(), m.bodyMd(), source, null), job.requestedBy());
        }
        for (GeneratedQuestion q : result.content().questions()) {
            contents.insertQuestion(packageId, toInput(q, source), job.requestedBy());
        }
        contents.recompute(packageId);
        return packageId;
    }
}
