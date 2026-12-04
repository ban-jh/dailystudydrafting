package com.dailystudy.api.admin.content;

import com.dailystudy.api.admin.content.ContentMapper.AttachmentRow;
import com.dailystudy.api.admin.content.ContentMapper.ChapterRow;
import com.dailystudy.api.admin.content.ContentMapper.ChoiceRow;
import com.dailystudy.api.admin.content.ContentMapper.MaterialRow;
import com.dailystudy.api.admin.content.ContentMapper.PackageRow;
import com.dailystudy.api.admin.content.ContentMapper.PackageSummaryRow;
import com.dailystudy.api.admin.content.ContentMapper.QuestionRow;
import com.dailystudy.api.common.error.BusinessException;
import com.dailystudy.api.common.error.ErrorCode;
import com.dailystudy.api.common.settings.ServiceSettings;
import com.dailystudy.api.common.storage.FileStorage;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** AD-03 콘텐츠 편집: 버전(콘텐츠 묶음), 학습자료, 문항·선택지, 필수 구성 자동 검사, 미리보기. */
@Service
public class ContentService {

    public static final Set<String> EDITABLE = Set.of("DRAFT", "REJECTED");
    private static final String[] LABELS = {"①", "②", "③", "④", "⑤"};

    public record ChoiceInput(String label, String bodyMd, boolean isCorrect) {
    }

    public record MaterialInput(String title, String bodyMd, String source, Integer sortOrder) {
    }

    public record QuestionInput(String questionSet, String questionType, String bodyMd, String answerText,
            String explanationMd, Integer difficulty, String source, Integer sortOrder, List<ChoiceInput> choices) {
    }

    public record AttachmentView(Long attachmentId, String url, String mimeType, Integer size, String altText) {
    }

    public record MaterialView(Long materialId, String title, String bodyMd, String source, Integer sortOrder,
            List<AttachmentView> attachments) {
    }

    public record ChoiceView(Long choiceId, String label, String bodyMd, boolean isCorrect, Integer sortOrder) {
    }

    public record QuestionView(Long questionId, String questionSet, String questionType, String bodyMd,
            String answerText, String explanationMd, Integer difficulty, String source, Integer sortOrder,
            List<ChoiceView> choices, List<AttachmentView> attachments) {
    }

    public record PackageView(Long packageId, Long chapterId, Integer version, String sourceType, String completeness,
            List<String> missingItems, String reviewStatus, boolean isCurrentApproved, LocalDateTime approvedAt,
            boolean editable, boolean schedulable, LocalDateTime createdAt, LocalDateTime updatedAt) {
    }

    public record PackageDetail(PackageView packageInfo, ChapterRow chapter, List<MaterialView> materials,
            List<QuestionView> questions) {
    }

    /** AD-03 미리보기: 학생 화면 구성(챕터 학습 → 기초 확인 → 기본/심화) 그대로, 정답·해설 포함 */
    public record PreviewView(ChapterRow chapter, Integer version, String reviewStatus, List<MaterialView> materials,
            List<QuestionView> checkQuestions, List<QuestionView> basicQuestions, List<QuestionView> advancedQuestions) {
    }

    private final ContentMapper mapper;
    private final CurriculumService curriculum;
    private final ServiceSettings settings;
    private final FileStorage storage;
    private final JsonMapper json;

    public ContentService(ContentMapper mapper, CurriculumService curriculum, ServiceSettings settings,
            FileStorage storage, JsonMapper json) {
        this.mapper = mapper;
        this.curriculum = curriculum;
        this.settings = settings;
        this.storage = storage;
        this.json = json;
    }

    // ------------------------------------------------------------ 버전

    public List<PackageSummaryRow> packages(long chapterId) {
        curriculum.chapter(chapterId);
        return mapper.findPackageSummaries(chapterId);
    }

    public PackageRow packageRow(long packageId) {
        PackageRow p = mapper.findPackage(packageId);
        if (p == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "콘텐츠를 찾을 수 없습니다.");
        }
        return p;
    }

    private PackageRow editablePackage(long packageId) {
        PackageRow p = mapper.lockPackage(packageId);
        if (p == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "콘텐츠를 찾을 수 없습니다.");
        }
        if (!EDITABLE.contains(p.reviewStatus())) {
            throw new BusinessException(ErrorCode.INVALID_STATE,
                    "작성 중이거나 반려된 콘텐츠만 수정할 수 있습니다. 승인된 콘텐츠는 새 버전을 만들어 수정하세요.");
        }
        return p;
    }

    /**
     * 새 버전을 만든다. copyFromPackageId 가 있으면 그 버전(같은 챕터)의 자료·문항을 복사한다.
     * 한 챕터에 작성 중·검수 중 버전은 하나만 둔다.
     */
    @Transactional
    public PackageDetail createPackage(long chapterId, Long copyFromPackageId, String sourceType, long actorId) {
        curriculum.chapter(chapterId);
        if (mapper.countOpenPackages(chapterId) > 0) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "작성 중이거나 검수 중인 버전이 이미 있습니다.");
        }
        PackageRow source = null;
        if (copyFromPackageId != null) {
            source = packageRow(copyFromPackageId);
            if (source.chapterId() != chapterId) {
                throw new BusinessException(ErrorCode.VALIDATION_FAILED, "같은 챕터의 버전만 복사할 수 있습니다.");
            }
        }
        mapper.insertPackage(chapterId, mapper.maxVersion(chapterId) + 1, sourceType, actorId);
        long packageId = mapper.lastInsertId();
        if (source != null) {
            copyContents(source.packageId(), packageId, actorId);
        }
        recompute(packageId);
        return detail(packageId);
    }

    private void copyContents(long fromId, long toId, long actorId) {
        for (MaterialRow m : mapper.findMaterials(fromId)) {
            mapper.insertMaterial(toId, m.title(), m.bodyMd(), m.source(), m.sortOrder(), actorId);
            copyAttachments("MATERIAL", m.materialId(), mapper.lastInsertId(), actorId);
        }
        Map<Long, List<ChoiceRow>> choices = choicesByQuestion(fromId);
        for (QuestionRow q : mapper.findQuestions(fromId)) {
            mapper.insertQuestion(toId, q.questionSet(), q.questionType(), q.bodyMd(), q.answerText(), q.explanationMd(),
                    q.difficulty(), q.source(), q.sortOrder(), actorId);
            long newId = mapper.lastInsertId();
            for (ChoiceRow c : choices.getOrDefault(q.questionId(), List.of())) {
                mapper.insertChoice(newId, c.label(), c.bodyMd(), c.isCorrect(), c.sortOrder(), actorId);
            }
            copyAttachments("QUESTION", q.questionId(), newId, actorId);
        }
    }

    private void copyAttachments(String ownerType, long fromOwner, long toOwner, long actorId) {
        for (AttachmentRow a : mapper.findAttachments(ownerType, List.of(fromOwner))) {
            mapper.insertAttachment(ownerType, toOwner, a.filePath(), a.mimeType(), a.size(), a.altText(), actorId);
        }
    }

    public PackageDetail detail(long packageId) {
        PackageRow p = packageRow(packageId);
        ChapterRow chapter = curriculum.chapter(p.chapterId());
        return new PackageDetail(view(p), chapter, materialViews(packageId), questionViews(packageId, null));
    }

    public PackageView view(PackageRow p) {
        return new PackageView(p.packageId(), p.chapterId(), p.version(), p.sourceType(), p.completeness(),
                parseMissing(p.missingItems()), p.reviewStatus(), p.isCurrentApproved(), p.approvedAt(),
                EDITABLE.contains(p.reviewStatus()),
                p.isCurrentApproved() && "APPROVED".equals(p.reviewStatus()) && "COMPLETE".equals(p.completeness()),
                p.createdAt(), p.updatedAt());
    }

    private List<String> parseMissing(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return json.readValue(raw, new TypeReference<List<String>>() { });
    }

    public List<MaterialView> materialViews(long packageId) {
        List<MaterialRow> materials = mapper.findMaterials(packageId);
        Map<Long, List<AttachmentView>> attachments = attachments("MATERIAL",
                materials.stream().map(MaterialRow::materialId).toList());
        return materials.stream().map(m -> new MaterialView(m.materialId(), m.title(), m.bodyMd(), m.source(),
                m.sortOrder(), attachments.getOrDefault(m.materialId(), List.of()))).toList();
    }

    /** set 이 null 이면 전체 문항. */
    public List<QuestionView> questionViews(long packageId, String set) {
        List<QuestionRow> questions = set == null ? mapper.findQuestions(packageId) : mapper.findQuestionsBySet(packageId, set);
        Map<Long, List<ChoiceRow>> choices = choicesByQuestion(packageId);
        Map<Long, List<AttachmentView>> attachments = attachments("QUESTION",
                questions.stream().map(QuestionRow::questionId).toList());
        return questions.stream().map(q -> new QuestionView(q.questionId(), q.questionSet(), q.questionType(), q.bodyMd(),
                q.answerText(), q.explanationMd(), q.difficulty(), q.source(), q.sortOrder(),
                choices.getOrDefault(q.questionId(), List.of()).stream()
                        .map(c -> new ChoiceView(c.choiceId(), c.label(), c.bodyMd(), c.isCorrect(), c.sortOrder())).toList(),
                attachments.getOrDefault(q.questionId(), List.of()))).toList();
    }

    public Map<Long, List<ChoiceRow>> choicesByQuestion(long packageId) {
        return mapper.findChoicesByPackage(packageId).stream()
                .collect(Collectors.groupingBy(ChoiceRow::questionId, HashMap::new, Collectors.toList()));
    }

    public Map<Long, List<AttachmentView>> attachments(String ownerType, List<Long> ownerIds) {
        if (ownerIds.isEmpty()) {
            return Map.of();
        }
        return mapper.findAttachments(ownerType, ownerIds).stream().collect(Collectors.groupingBy(AttachmentRow::ownerId,
                HashMap::new, Collectors.mapping(a -> new AttachmentView(a.attachmentId(), storage.url(a.filePath()),
                        a.mimeType(), a.size(), a.altText()), Collectors.toList())));
    }

    // ------------------------------------------------------------ 필수 구성 검사

    public CompletenessChecker.Minimums minimums() {
        return new CompletenessChecker.Minimums(
                settings.integer(ServiceSettings.MIN_MATERIALS, 1),
                settings.integer(ServiceSettings.MIN_CHECK_QUESTIONS, 1),
                settings.integer(ServiceSettings.MIN_BASIC_QUESTIONS, 5),
                settings.integer(ServiceSettings.MIN_ADVANCED_QUESTIONS, 3));
    }

    /** 저장할 때마다 다시 계산해 COMPLETENESS·MISSING_ITEMS 에 기록한다. */
    @Transactional
    public CompletenessChecker.Result recompute(long packageId) {
        CompletenessChecker.Result result = CompletenessChecker.check(mapper.findMaterials(packageId),
                mapper.findQuestions(packageId), choicesByQuestion(packageId), minimums());
        mapper.updateCompleteness(packageId, result.complete() ? "COMPLETE" : "INCOMPLETE",
                json.writeValueAsString(result.missingItems()));
        return result;
    }

    // ------------------------------------------------------------ 학습자료

    @Transactional
    public MaterialView addMaterial(long packageId, MaterialInput in, long actorId) {
        editablePackage(packageId);
        int sort = in.sortOrder() != null ? in.sortOrder() : mapper.maxMaterialSort(packageId) + 1;
        mapper.insertMaterial(packageId, in.title().trim(), in.bodyMd(), in.source().trim(), sort, actorId);
        long id = mapper.lastInsertId();
        afterChange(packageId, actorId);
        return materialView(id);
    }

    private MaterialRow materialOf(long packageId, long materialId) {
        MaterialRow m = mapper.findMaterial(materialId);
        if (m == null || m.packageId() != packageId) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "학습자료를 찾을 수 없습니다.");
        }
        return m;
    }

    @Transactional
    public MaterialView updateMaterial(long packageId, long materialId, MaterialInput in, long actorId) {
        editablePackage(packageId);
        MaterialRow m = materialOf(packageId, materialId);
        mapper.updateMaterial(materialId, in.title().trim(), in.bodyMd(), in.source().trim(),
                in.sortOrder() == null ? m.sortOrder() : in.sortOrder(), actorId);
        afterChange(packageId, actorId);
        return materialView(materialId);
    }

    @Transactional
    public void deleteMaterial(long packageId, long materialId, long actorId) {
        editablePackage(packageId);
        materialOf(packageId, materialId);
        mapper.deleteAttachments("MATERIAL", materialId);
        mapper.deleteMaterial(materialId);
        afterChange(packageId, actorId);
    }

    private MaterialView materialView(long materialId) {
        MaterialRow m = mapper.findMaterial(materialId);
        return materialViews(m.packageId()).stream().filter(v -> v.materialId().equals(materialId)).findFirst().orElseThrow();
    }

    // ------------------------------------------------------------ 문항

    public static void validateQuestion(QuestionInput in) {
        if (!Set.of("CHECK", "BASIC", "ADVANCED").contains(in.questionSet())) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "문항 구분은 CHECK, BASIC, ADVANCED 중 하나입니다.");
        }
        if ("MULTIPLE_CHOICE".equals(in.questionType())) {
            List<ChoiceInput> choices = in.choices() == null ? List.of() : in.choices();
            if (choices.size() < 2 || choices.size() > 5) {
                throw new BusinessException(ErrorCode.VALIDATION_FAILED, "객관식 선택지는 2~5개여야 합니다.");
            }
            if (choices.stream().filter(ChoiceInput::isCorrect).count() != 1) {
                throw new BusinessException(ErrorCode.VALIDATION_FAILED, "정답 선택지를 1개 지정하세요.");
            }
            if (choices.stream().anyMatch(c -> c.bodyMd() == null || c.bodyMd().isBlank())) {
                throw new BusinessException(ErrorCode.VALIDATION_FAILED, "선택지 내용을 입력하세요.");
            }
            if (choices.stream().map(c -> c.bodyMd().trim()).distinct().count() != choices.size()) {
                throw new BusinessException(ErrorCode.VALIDATION_FAILED, "같은 내용의 선택지가 있습니다.");
            }
        } else if ("SHORT_ANSWER".equals(in.questionType())) {
            if (in.answerText() == null || in.answerText().isBlank()) {
                throw new BusinessException(ErrorCode.VALIDATION_FAILED, "단답형 정답을 입력하세요.");
            }
        } else {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "문항 유형은 MULTIPLE_CHOICE, SHORT_ANSWER 중 하나입니다.");
        }
        if (in.difficulty() != null && (in.difficulty() < 1 || in.difficulty() > 5)) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "난이도는 1~5입니다.");
        }
    }

    private void writeChoices(long questionId, QuestionInput in, long actorId) {
        mapper.deleteChoices(questionId);
        if (!"MULTIPLE_CHOICE".equals(in.questionType())) {
            return;
        }
        List<ChoiceInput> choices = in.choices();
        for (int i = 0; i < choices.size(); i++) {
            ChoiceInput c = choices.get(i);
            String label = c.label() == null || c.label().isBlank() ? LABELS[i] : c.label().trim();
            mapper.insertChoice(questionId, label, c.bodyMd().trim(), c.isCorrect(), i + 1, actorId);
        }
    }

    /** 생성(AI 포함)과 직접 작성이 함께 쓰는 문항 저장. 편집 가능 여부는 호출한 쪽이 확인한다. */
    public long insertQuestion(long packageId, QuestionInput in, long actorId) {
        validateQuestion(in);
        int sort = in.sortOrder() != null ? in.sortOrder() : mapper.maxQuestionSort(packageId, in.questionSet()) + 1;
        String answer = "SHORT_ANSWER".equals(in.questionType()) ? in.answerText().trim() : null;
        mapper.insertQuestion(packageId, in.questionSet(), in.questionType(), in.bodyMd(), answer, in.explanationMd(),
                in.difficulty(), in.source().trim(), sort, actorId);
        long id = mapper.lastInsertId();
        writeChoices(id, in, actorId);
        return id;
    }

    public long insertMaterialRaw(long packageId, MaterialInput in, long actorId) {
        int sort = in.sortOrder() != null ? in.sortOrder() : mapper.maxMaterialSort(packageId) + 1;
        mapper.insertMaterial(packageId, in.title().trim(), in.bodyMd(), in.source().trim(), sort, actorId);
        return mapper.lastInsertId();
    }

    @Transactional
    public QuestionView addQuestion(long packageId, QuestionInput in, long actorId) {
        editablePackage(packageId);
        long id = insertQuestion(packageId, in, actorId);
        afterChange(packageId, actorId);
        return questionView(packageId, id);
    }

    private QuestionRow questionOf(long packageId, long questionId) {
        QuestionRow q = mapper.findQuestion(questionId);
        if (q == null || q.packageId() != packageId) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "문항을 찾을 수 없습니다.");
        }
        return q;
    }

    @Transactional
    public QuestionView updateQuestion(long packageId, long questionId, QuestionInput in, long actorId) {
        editablePackage(packageId);
        QuestionRow q = questionOf(packageId, questionId);
        validateQuestion(in);
        String answer = "SHORT_ANSWER".equals(in.questionType()) ? in.answerText().trim() : null;
        mapper.updateQuestion(questionId, in.questionSet(), in.questionType(), in.bodyMd(), answer, in.explanationMd(),
                in.difficulty(), in.source().trim(), in.sortOrder() == null ? q.sortOrder() : in.sortOrder(), actorId);
        writeChoices(questionId, in, actorId);
        afterChange(packageId, actorId);
        return questionView(packageId, questionId);
    }

    @Transactional
    public void deleteQuestion(long packageId, long questionId, long actorId) {
        editablePackage(packageId);
        questionOf(packageId, questionId);
        if (mapper.countAnswersForQuestion(questionId) > 0) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "풀이 기록이 있는 문항은 지울 수 없습니다.");
        }
        mapper.deleteAttachments("QUESTION", questionId);
        mapper.deleteChoices(questionId);
        mapper.deleteQuestion(questionId);
        afterChange(packageId, actorId);
    }

    private QuestionView questionView(long packageId, long questionId) {
        return questionViews(packageId, null).stream().filter(v -> v.questionId().equals(questionId)).findFirst().orElseThrow();
    }

    private void afterChange(long packageId, long actorId) {
        mapper.touchPackage(packageId, actorId);
        recompute(packageId);
    }

    // ------------------------------------------------------------ 첨부(이미지)

    /** 첨부 대상(자료·문항)이 편집 가능한 콘텐츠에 속하는지 확인하고 콘텐츠 ID 를 돌려준다. */
    @Transactional
    public long checkAttachmentOwner(String ownerType, long ownerId) {
        long packageId = switch (ownerType) {
            case "MATERIAL" -> {
                MaterialRow m = mapper.findMaterial(ownerId);
                if (m == null) throw new BusinessException(ErrorCode.NOT_FOUND, "학습자료를 찾을 수 없습니다.");
                yield m.packageId();
            }
            case "QUESTION" -> {
                QuestionRow q = mapper.findQuestion(ownerId);
                if (q == null) throw new BusinessException(ErrorCode.NOT_FOUND, "문항을 찾을 수 없습니다.");
                yield q.packageId();
            }
            default -> throw new BusinessException(ErrorCode.VALIDATION_FAILED, "ownerType 은 MATERIAL, QUESTION 중 하나입니다.");
        };
        editablePackage(packageId);
        return packageId;
    }

    @Transactional
    public AttachmentView saveAttachment(String ownerType, long ownerId, FileStorage.StoredFile file, String mimeType,
            int size, String altText, long actorId) {
        long packageId = checkAttachmentOwner(ownerType, ownerId);
        mapper.insertAttachment(ownerType, ownerId, file.path(), mimeType, size, altText, actorId);
        long id = mapper.lastInsertId();
        mapper.touchPackage(packageId, actorId);
        return new AttachmentView(id, file.url(), mimeType, size, altText);
    }

    // ------------------------------------------------------------ 미리보기

    public PreviewView preview(long packageId) {
        PackageRow p = packageRow(packageId);
        List<QuestionView> all = questionViews(packageId, null);
        List<QuestionView> check = new ArrayList<>();
        List<QuestionView> basic = new ArrayList<>();
        List<QuestionView> advanced = new ArrayList<>();
        for (QuestionView q : all) {
            switch (q.questionSet()) {
                case "CHECK" -> check.add(q);
                case "BASIC" -> basic.add(q);
                default -> advanced.add(q);
            }
        }
        return new PreviewView(curriculum.chapter(p.chapterId()), p.version(), p.reviewStatus(),
                materialViews(packageId), check, basic, advanced);
    }
}
