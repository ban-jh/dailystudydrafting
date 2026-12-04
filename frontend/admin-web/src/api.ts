import { api } from '@shared/api/http'
import type { PageData } from '@shared/api/types'
import type { AttachmentItem } from '@shared/components/MarkdownView.vue'

/** 관리자 API (14_API목록 4~6장). 응답 형태는 백엔드 record 와 같다. */

export interface Subject { subjectId: number; name: string; schoolLevel: string; grade: string; sortOrder: number; useYn: string; textbookCount: number; chapterCount: number }
export interface Textbook { textbookId: number; subjectId: number; publisher: string; name: string; sortOrder: number; useYn: string }
export interface Chapter {
  chapterId: number; subjectId: number; subjectName: string; schoolLevel: string; grade: string
  textbookId: number | null; textbookName: string | null; title: string; description: string | null
  sortOrder: number; useYn: string; curriculumVersion: string | null; achievementCode: string | null
}

export interface ContentStatus {
  chapterId: number; chapterTitle: string; chapterSort: number; subjectId: number; subjectName: string
  schoolLevel: string; grade: string; textbookId: number | null; textbookName: string | null
  packageId: number | null; version: number | null; completeness: string | null; reviewStatus: string | null
  materialCount: number; checkCount: number; basicCount: number; advancedCount: number
  aiStatus: string | null; currentPackageId: number | null; schedulable: boolean; updatedAt: string
}

export interface PackageSummary {
  packageId: number; chapterId: number; version: number; sourceType: string; completeness: string; reviewStatus: string
  isCurrentApproved: boolean; approvedAt: string | null; createdAt: string
  materialCount: number; checkCount: number; basicCount: number; advancedCount: number
}

export interface PackageView {
  packageId: number; chapterId: number; version: number; sourceType: string; completeness: string; missingItems: string[]
  reviewStatus: string; isCurrentApproved: boolean; approvedAt: string | null; editable: boolean; schedulable: boolean
  createdAt: string; updatedAt: string
}

export interface Material { materialId: number; title: string; bodyMd: string; source: string; sortOrder: number; attachments: (AttachmentItem & { mimeType: string; size: number })[] }
export interface Choice { choiceId: number; label: string; bodyMd: string; isCorrect: boolean; sortOrder: number }
export interface Question {
  questionId: number; questionSet: string; questionType: string; bodyMd: string; answerText: string | null
  explanationMd: string; difficulty: number | null; source: string; sortOrder: number; choices: Choice[]
  attachments: (AttachmentItem & { mimeType: string; size: number })[]
}

export interface PackageDetail { packageInfo: PackageView; chapter: Chapter; materials: Material[]; questions: Question[] }
export interface Preview { chapter: Chapter; version: number; reviewStatus: string; materials: Material[]; checkQuestions: Question[]; basicQuestions: Question[]; advancedQuestions: Question[] }
export interface Review { reviewId: number; packageId: number; action: string; comment: string | null; reviewerId: number; reviewerName: string; reviewedAt: string }

export interface AiJob {
  jobId: number; chapterId: number; chapterTitle: string; requestedBy: number; requestedByName: string; requestParams: string
  status: string; modelName: string | null; promptVersion: string | null; resultPackageId: number | null
  errorMessage: string | null; startedAt: string | null; finishedAt: string | null; createdAt: string
}

export interface QuestionInput {
  questionSet: string; questionType: string; bodyMd: string; answerText: string | null; explanationMd: string
  difficulty: number | null; source: string; sortOrder?: number | null; choices: { label?: string; bodyMd: string; isCorrect: boolean }[]
}

export interface ScheduleDay { scheduleDayId: number; studyDate: string; schoolLevel: string; grade: string; status: string; publishTime: string; publishedAt: string | null; itemCount: number }
export interface Holiday { holidayId: number; holidayDate: string; name: string; holidayType: string; applyYn: string }
export interface MonthView { month: string; grade: string; days: ScheduleDay[]; holidays: Holiday[] }
export interface DayItem { scheduleItemId: number | null; chapterId: number; chapterTitle: string; subjectId: number; subjectName: string; textbookId: number | null; textbookName: string | null; packageId: number; version: number; sortOrder: number; schedulable: boolean }
export interface DayView { scheduleDayId: number | null; studyDate: string; schoolLevel: string; grade: string; status: string | null; publishTime: string; publishedAt: string | null; items: DayItem[]; holiday: Holiday | null }
export interface Schedulable { chapterId: number; chapterTitle: string; chapterSort: number; subjectId: number; subjectName: string; grade: string; textbookId: number | null; textbookName: string | null; packageId: number; version: number; approvedAt: string; checkCount: number; basicCount: number; advancedCount: number }
export interface SchedulePreview { scheduleDayId: number; studyDate: string; grade: string; textbookIds: number[]; itemsBySubject: Record<string, { scheduleItemId: number; chapterId: number; chapterTitle: string; subjectName: string; textbookName: string | null; version: number }[]>; itemCount: number }

export interface Setting { settingKey: string; settingValue: string; description: string | null }
export interface SettingHistory { historyId: number; settingKey: string; beforeValue: string | null; afterValue: string; changedBy: number; changedByName: string; changedAt: string }
export interface Notice { noticeId: number; title: string; body: string; status: string; startAt: string | null; endAt: string | null; createdAt: string; updatedAt: string }
export interface AuditLog { logId: number; actorId: number; actorName: string; action: string; targetType: string; targetId: number | null; beforeJson: string | null; afterJson: string | null; ip: string | null; createdAt: string }
export interface UserRow { userId: number; email: string; name: string; role: string; status: string; grade: string | null; schoolName: string | null; lastLoginAt: string | null; createdAt: string }
export interface UserDetail {
  userId: number; email: string; name: string; phone: string | null; role: string; status: string; lastLoginAt: string | null; createdAt: string
  studentProfile: { birthDate: string; schoolName: string; schoolLevel: string; grade: string } | null
  courses: { subjectId: number; subjectName: string; textbookId: number | null; textbookName: string | null }[]
  links: { linkId: number; studentId: number; studentName: string; parentId: number; parentName: string; status: string; linkedAt: string | null }[]
}

const A = '/admin'
type Params = Record<string, string | number | boolean | null | undefined>

function clean(params: Params) {
  return Object.fromEntries(Object.entries(params).filter(([, v]) => v !== '' && v !== null && v !== undefined))
}

export const adminApi = {
  // AD-01
  contents: (params: Params) => api.get<PageData<ContentStatus>>(`${A}/contents`, clean(params)),
  // AD-02
  subjects: (params: Params = {}) => api.get<Subject[]>(`${A}/subjects`, clean(params)),
  createSubject: (body: object) => api.post<Subject>(`${A}/subjects`, body),
  updateSubject: (id: number, body: object) => api.put<Subject>(`${A}/subjects/${id}`, body),
  textbooks: (subjectId: number, includeInactive = false) => api.get<Textbook[]>(`${A}/subjects/${subjectId}/textbooks`, { includeInactive }),
  createTextbook: (subjectId: number, body: object) => api.post<Textbook>(`${A}/subjects/${subjectId}/textbooks`, body),
  updateTextbook: (id: number, body: object) => api.put<Textbook>(`${A}/textbooks/${id}`, body),
  chapters: (subjectId: number, params: Params = {}) => api.get<Chapter[]>(`${A}/subjects/${subjectId}/chapters`, clean(params)),
  chapter: (id: number) => api.get<Chapter>(`${A}/chapters/${id}`),
  createChapter: (subjectId: number, body: object) => api.post<Chapter>(`${A}/subjects/${subjectId}/chapters`, body),
  updateChapter: (id: number, body: object) => api.put<Chapter>(`${A}/chapters/${id}`, body),
  reorderChapters: (subjectId: number, textbookId: number | null, chapterIds: number[]) =>
    api.put<Chapter[]>(`${A}/subjects/${subjectId}/chapters/order${textbookId ? `?textbookId=${textbookId}` : ''}`, { chapterIds }),
  // AD-03
  packages: (chapterId: number) => api.get<PackageSummary[]>(`${A}/chapters/${chapterId}/packages`),
  createPackage: (chapterId: number, copyFromPackageId: number | null) =>
    api.post<PackageDetail>(`${A}/chapters/${chapterId}/packages`, copyFromPackageId ? { copyFromPackageId } : {}),
  packageDetail: (packageId: number) => api.get<PackageDetail>(`${A}/packages/${packageId}`),
  preview: (packageId: number) => api.get<Preview>(`${A}/packages/${packageId}/preview`),
  addMaterial: (packageId: number, body: object) => api.post<Material>(`${A}/packages/${packageId}/materials`, body),
  updateMaterial: (packageId: number, id: number, body: object) => api.put<Material>(`${A}/packages/${packageId}/materials/${id}`, body),
  deleteMaterial: (packageId: number, id: number) => api.delete<void>(`${A}/packages/${packageId}/materials/${id}`),
  addQuestion: (packageId: number, body: QuestionInput) => api.post<Question>(`${A}/packages/${packageId}/questions`, body),
  updateQuestion: (packageId: number, id: number, body: QuestionInput) => api.put<Question>(`${A}/packages/${packageId}/questions/${id}`, body),
  deleteQuestion: (packageId: number, id: number) => api.delete<void>(`${A}/packages/${packageId}/questions/${id}`),
  upload: (file: File, ownerType: 'MATERIAL' | 'QUESTION', ownerId: number, altText: string) => {
    const form = new FormData()
    form.append('file', file)
    form.append('ownerType', ownerType)
    form.append('ownerId', String(ownerId))
    form.append('altText', altText)
    return api.post<AttachmentItem>(`${A}/files`, form)
  },
  review: (packageId: number, action: 'submit' | 'approve' | 'reject' | 'suspend' | 'resume', comment?: string) =>
    api.post<PackageView>(`${A}/packages/${packageId}/${action}`, comment ? { comment } : {}),
  reviews: (packageId: number) => api.get<Review[]>(`${A}/packages/${packageId}/reviews`),
  requestAi: (chapterId: number, body: object) => api.post<AiJob>(`${A}/chapters/${chapterId}/ai-jobs`, body),
  aiJobs: (params: Params) => api.get<PageData<AiJob>>(`${A}/ai-jobs`, clean(params)),
  retryAi: (jobId: number) => api.post<AiJob>(`${A}/ai-jobs/${jobId}/retry`),
  // AD-06
  month: (month: string, grade: string) => api.get<MonthView>(`${A}/schedules`, { month, grade }),
  day: (date: string, grade: string) => api.get<DayView>(`${A}/schedules/${date}`, { grade }),
  saveDay: (date: string, body: { grade: string; publishTime: string; chapterIds: number[] }) => api.put<DayView>(`${A}/schedules/${date}`, body),
  publishDay: (id: number) => api.post<DayView>(`${A}/schedules/${id}/publish`),
  cancelDay: (id: number) => api.post<DayView>(`${A}/schedules/${id}/cancel`),
  schedulable: (params: Params) => api.get<Schedulable[]>(`${A}/schedulable-contents`, clean(params)),
  schedulePreview: (id: number, textbookIds: number[]) =>
    api.get<SchedulePreview>(`${A}/schedules/${id}/preview`, textbookIds.length ? { textbookIds: textbookIds.join(',') } : undefined),
  // AD-07
  settings: () => api.get<Setting[]>(`${A}/settings`),
  updateSettings: (settings: Record<string, string>) => api.put<Setting[]>(`${A}/settings`, { settings }),
  settingHistory: (page: number) => api.get<PageData<SettingHistory>>(`${A}/settings/history`, { page }),
  notices: (page: number) => api.get<PageData<Notice>>(`${A}/notices`, { page }),
  createNotice: (body: object) => api.post<Notice>(`${A}/notices`, body),
  updateNotice: (id: number, body: object) => api.put<Notice>(`${A}/notices/${id}`, body),
  auditLogs: (params: Params) => api.get<PageData<AuditLog>>(`${A}/audit-logs`, clean(params)),
  // AD-11
  holidays: (year: number) => api.get<Holiday[]>(`${A}/holidays`, { year }),
  createHoliday: (body: object) => api.post<Holiday>(`${A}/holidays`, body),
  updateHoliday: (id: number, body: object) => api.put<Holiday>(`${A}/holidays/${id}`, body),
  deleteHoliday: (id: number) => api.delete<void>(`${A}/holidays/${id}`),
  // AD-12
  users: (params: Params) => api.get<PageData<UserRow>>(`${A}/users`, clean(params)),
  user: (id: number) => api.get<UserDetail>(`${A}/users/${id}`),
  userStatus: (id: number, status: string) => api.put<UserDetail>(`${A}/users/${id}/status`, { status }),
  userRole: (id: number, role: string) => api.put<UserDetail>(`${A}/users/${id}/role`, { role }),
  resetPassword: (id: number) => api.post<{ mailSent: boolean }>(`${A}/users/${id}/password-reset`),
}

export const GRADES = [
  { value: 'MIDDLE_1', label: '중1' }, { value: 'MIDDLE_2', label: '중2' }, { value: 'MIDDLE_3', label: '중3' },
  { value: 'HIGH_1', label: '고1' }, { value: 'HIGH_2', label: '고2' }, { value: 'HIGH_3', label: '고3' },
]

export const REVIEW_TONE: Record<string, 'neutral' | 'primary' | 'success' | 'warning' | 'danger'> = {
  DRAFT: 'neutral', REVIEW_PENDING: 'primary', APPROVED: 'success', REJECTED: 'warning', SUSPENDED: 'danger',
}
