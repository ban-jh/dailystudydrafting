package com.dailystudy.api.admin.content.ai;

import java.util.List;

/**
 * LLM 으로 챕터 콘텐츠 초안을 만든다(12_개발기준 5장). 구현은 설정으로 바꿀 수 있게 인터페이스로 둔다.
 * 입력에는 과목·학년·챕터 정보와 관리자 메모만 넣는다(학생 데이터는 보내지 않는다).
 */
public interface AiContentClient {

    record Request(String subjectName, String grade, String chapterTitle, String chapterDescription, String scopeMemo,
            int materialCount, int checkCount, int basicCount, int advancedCount) {
    }

    /** 구조화 출력 스키마. 모든 필드를 채우며, 객관식이 아니면 choices 는 빈 배열, 단답형이 아니면 answerText 는 빈 문자열. */
    record GeneratedChoice(String bodyMd, boolean isCorrect) {
    }

    record GeneratedQuestion(String questionSet, String questionType, String bodyMd, List<GeneratedChoice> choices,
            String answerText, String explanationMd) {
    }

    record GeneratedMaterial(String title, String bodyMd) {
    }

    record GeneratedContent(List<GeneratedMaterial> materials, List<GeneratedQuestion> questions) {
    }

    record Result(GeneratedContent content, String modelName) {
    }

    /** 생성 실패(설정 없음, 호출 오류, 거절, 형식 오류)는 사용자에게 보여줄 메시지와 함께 이 예외로 알린다. */
    class GenerationException extends RuntimeException {
        public GenerationException(String message) {
            super(message);
        }

        public GenerationException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    Result generate(Request request);

    String modelName();
}
