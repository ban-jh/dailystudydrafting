import { api } from '@shared/api/http'
import type { PageData } from '@shared/api/types'
import type { AttachmentItem } from '@shared/components/MarkdownView.vue'

/** 학생·학부모·회원 API (14_API목록 1~3장). 응답 형태는 백엔드 record 와 같다. */

// ---------------------------------------------------------------- 회원

export interface SignupResult { userId: number; status: string }

export const authApi = {
  checkEmail: (email: string) => api.get<{ email: string; available: boolean }>('/auth/check-email', { email }),
  signupStudent: (body: object, key: string) =>
    api.post<SignupResult>('/auth/signup/student', body, { headers: { 'Idempotency-Key': key } }),
  signupParent: (body: object, key: string) =>
    api.post<SignupResult>('/auth/signup/parent', body, { headers: { 'Idempotency-Key': key } }),
  sendCode: (email: string) => api.post<void>('/auth/verification', { email, purpose: 'RESET_PASSWORD' }),
  confirmCode: (email: string, code: string) =>
    api.post<{ verificationToken: string }>('/auth/verification/confirm', { email, purpose: 'RESET_PASSWORD', code }),
  resetPassword: (verificationToken: string, newPassword: string) =>
    api.post<void>('/auth/reset-password', { verificationToken, newPassword }),
}

// ---------------------------------------------------------------- 학생

export type TodayState = 'OK' | 'CONSENT_PENDING' | 'NO_COURSE' | 'EMPTY'

export interface TodayItem {
  scheduleItemId: number
  chapterId: number
  chapterTitle: string
  subjectId: number
  subjectName: string
  textbookId: number | null
  textbookName: string | null
  completed: boolean
  moved: boolean
  originalDate: string | null
  materialCount: number
  questionCount: number
}

export interface EventNotice { eventType: string; title: string; startDate: string; endDate: string }

export interface TodayView {
  date: string
  state: TodayState
  items: TodayItem[]
  completedCount: number
  events: EventNotice[]
  holidayName: string | null
}

export interface SubjectView { subjectId: number; subjectName: string; textbookId: number | null; textbookName: string | null; publisher: string | null }

export interface OpenChapter {
  chapterId: number
  title: string
  description: string | null
  sortOrder: number
  textbookId: number | null
  textbookName: string | null
  packageId: number
  version: number
  materialCount: number
  checkCount: number
  basicCount: number
  advancedCount: number
  attemptCount: number
}

export interface MaterialView { materialId: number; title: string; bodyMd: string; source: string; sortOrder: number; attachments: AttachmentItem[] }

export interface StudentQuestion {
  questionId: number
  questionSet: string
  questionType: string
  bodyMd: string
  choices: { choiceId: number; label: string; bodyMd: string }[]
  attachments: AttachmentItem[]
}

export interface ChapterView {
  chapterId: number
  chapterTitle: string
  subjectId: number
  subjectName: string
  textbookName: string | null
  packageId: number
  version: number
  scheduleItemId: number | null
  materials: MaterialView[]
  checkQuestions: StudentQuestion[]
}

export interface AnswerInput { questionId: number; choiceId?: number | null; answerText?: string | null }

export interface CheckResult { questionId: number; correct: boolean; correctChoiceId: number | null; correctAnswerText: string | null; explanationMd: string }

export interface QuestionSetView {
  chapterId: number
  packageId: number
  version: number
  questionSet: 'BASIC' | 'ADVANCED'
  countByType: Record<string, number>
  questions: StudentQuestion[]
}

export interface SubmitResult { attemptId: number; totalCount: number; correctCount: number; score: number; duplicated: boolean }

export interface AttemptListItem {
  attemptId: number
  submittedAt: string
  subjectId: number
  subjectName: string
  chapterId: number
  chapterTitle: string
  questionSet: string
  correctCount: number
  totalCount: number
  score: number
  scheduleItemId: number | null
}

export interface ResultQuestion {
  questionId: number
  questionType: string
  bodyMd: string
  choices: { choiceId: number; label: string; bodyMd: string; isCorrect: boolean }[]
  selectedChoiceId: number | null
  answerText: string | null
  correct: boolean
  correctChoiceId: number | null
  correctAnswerText: string | null
  explanationMd: string
  attachments: AttachmentItem[]
}

export interface AttemptDetail {
  attemptId: number
  submittedAt: string
  chapterId: number
  chapterTitle: string
  subjectName: string
  questionSet: string
  version: number
  correctCount: number
  totalCount: number
  score: number
  scheduleItemId: number | null
  questions: ResultQuestion[]
}

export interface ProfileView { userId: number; email: string; name: string; birthDate: string; schoolName: string; schoolLevel: string; grade: string; status: string }

export interface CourseOption { subjectId: number; subjectName: string; textbookRequired: boolean; textbooks: { textbookId: number; publisher: string; name: string }[] }

export interface GuardianView { linkId: number; parentId: number; parentName: string; parentEmail: string; status: string; consentGivenAt: string | null; linkedAt: string | null; requestedAt: string }

export interface CalendarItem {
  scheduleItemId: number
  date: string
  originalDate: string
  moved: boolean
  chapterId: number
  chapterTitle: string
  subjectId: number
  subjectName: string
  textbookName: string | null
  completed: boolean
  movable: boolean
}

export interface StudentEvent { eventId: number; eventType: string; title: string; startDate: string; endDate: string; subjectIds: number[] }

export interface CalendarView {
  month: string
  today: string
  items: CalendarItem[]
  events: StudentEvent[]
  holidays: { date: string; name: string; holidayType: string }[]
}

const S = '/user/student'

export const studentApi = {
  today: () => api.get<TodayView>(`${S}/today`),
  subjects: () => api.get<SubjectView[]>(`${S}/subjects`),
  chapters: (subjectId: number) => api.get<OpenChapter[]>(`${S}/subjects/${subjectId}/chapters`),
  chapter: (chapterId: number, item?: number | null) => api.get<ChapterView>(`${S}/chapters/${chapterId}`, item ? { item } : undefined),
  checkAnswers: (chapterId: number, answers: AnswerInput[]) => api.post<CheckResult[]>(`${S}/chapters/${chapterId}/check-answers`, { answers }),
  questions: (chapterId: number, set: string) => api.get<QuestionSetView>(`${S}/chapters/${chapterId}/questions`, { set }),
  submit: (chapterId: number, body: { set: string; packageId: number; answers: AnswerInput[]; scheduleItemId?: number | null }, key: string) =>
    api.post<SubmitResult>(`${S}/chapters/${chapterId}/attempts`, body, { headers: { 'Idempotency-Key': key } }),
  attempts: (page: number) => api.get<PageData<AttemptListItem>>(`${S}/attempts`, { page }),
  attempt: (attemptId: number) => api.get<AttemptDetail>(`${S}/attempts/${attemptId}`),
  profile: () => api.get<ProfileView>(`${S}/profile`),
  updateProfile: (body: { name: string; schoolName: string; schoolLevel: string; grade: string }) =>
    api.put<{ profile: ProfileView; gradeChanged: boolean; courseResetRequired: boolean }>(`${S}/profile`, body),
  courseOptions: () => api.get<CourseOption[]>(`${S}/course-options`),
  courses: () => api.get<SubjectView[]>(`${S}/courses`),
  saveCourses: (courses: { subjectId: number; textbookId: number | null }[]) => api.put<SubjectView[]>(`${S}/courses`, courses),
  linkCode: () => api.post<{ code: string; expiresAt: string }>(`${S}/link-code`),
  guardians: () => api.get<GuardianView[]>(`${S}/guardians`),
  approveGuardian: (linkId: number) => api.post<GuardianView[]>(`${S}/guardians/${linkId}/approve`),
  rejectGuardian: (linkId: number) => api.post<GuardianView[]>(`${S}/guardians/${linkId}/reject`),
  unlinkGuardian: (linkId: number) => api.delete<GuardianView[]>(`${S}/guardians/${linkId}`),
  calendar: (month: string) => api.get<CalendarView>(`${S}/calendar`, { month }),
  createEvent: (body: object) => api.post<StudentEvent>(`${S}/events`, body),
  updateEvent: (eventId: number, body: object) => api.put<StudentEvent>(`${S}/events/${eventId}`, body),
  deleteEvent: (eventId: number) => api.delete<void>(`${S}/events/${eventId}`),
  moveItem: (itemId: number, movedDate: string) => api.put<CalendarItem>(`${S}/schedule-items/${itemId}/move`, { movedDate }),
  revertItem: (itemId: number) => api.delete<CalendarItem>(`${S}/schedule-items/${itemId}/move`),
}

// ---------------------------------------------------------------- 학부모

export interface ChildView { linkId: number; studentId: number; name: string; schoolName: string | null; grade: string | null; status: string; linkedAt: string }

export interface ChildAttempt { attemptId: number; submittedDate: string; subjectName: string; chapterTitle: string; questionSet: string; correctCount: number; totalCount: number; score: number }

export interface ParentLink { linkId: number; studentId: number; studentName: string; status: string; consentGivenAt: string | null; linkedAt: string | null; requestedAt: string; consentRequired: boolean }

const P = '/user/parent'

export const parentApi = {
  children: () => api.get<ChildView[]>(`${P}/children`),
  childAttempts: (studentId: number, params: { from?: string; to?: string; page: number }) =>
    api.get<PageData<ChildAttempt>>(`${P}/children/${studentId}/attempts`, params),
  links: () => api.get<ParentLink[]>(`${P}/links`),
  requestLink: (code: string) => api.post<ParentLink>(`${P}/links`, { code }),
  unlink: (linkId: number) => api.delete<ParentLink[]>(`${P}/links/${linkId}`),
  consent: (linkId: number) => api.post<ParentLink>(`${P}/links/${linkId}/consent`),
  profile: () => api.get<{ userId: number; email: string; name: string; phone: string }>(`${P}/profile`),
  updateProfile: (body: { name: string; phone: string }) => api.put<{ userId: number; email: string; name: string; phone: string }>(`${P}/profile`, body),
}

/** 중복 제출 방지 키 */
export function newKey(): string {
  return crypto.randomUUID()
}
