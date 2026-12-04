package com.dailystudy.api.common.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/** 메일 발송(인증번호, 비밀번호 초기화 안내). 로컬은 Mailpit(http://localhost:8025)에서 확인한다. */
@Service
public class MailService {

    private static final Logger log = LoggerFactory.getLogger(MailService.class);

    private final JavaMailSender sender;
    private final String from;

    public MailService(JavaMailSender sender, @Value("${app.mail.from}") String from) {
        this.sender = sender;
        this.from = from;
    }

    /** 발송 실패는 기록만 하고 호출한 쪽 흐름을 막지 않는다. 성공 여부를 돌려준다. */
    public boolean send(String to, String subject, String text) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to);
        message.setSubject(subject);
        message.setText(text);
        try {
            sender.send(message);
            return true;
        } catch (MailException e) {
            log.error("메일 발송 실패: to={}, subject={}", to, subject, e);
            return false;
        }
    }

    public boolean sendVerificationCode(String to, String code) {
        return send(to, "[Daily Study] 인증번호 안내",
                "인증번호는 " + code + " 입니다.\n5분 안에 입력해 주세요. 요청하지 않았다면 이 메일을 무시하세요.");
    }

    public boolean sendPasswordResetGuide(String to, String name) {
        return send(to, "[Daily Study] 비밀번호 재설정 안내",
                name + "님, 관리자가 비밀번호 재설정을 요청했습니다.\n"
                        + "로그인 화면의 '비밀번호 찾기'에서 이 이메일로 인증번호를 받아 새 비밀번호를 설정해 주세요.\n"
                        + "기존 비밀번호는 더 이상 사용할 수 없습니다.");
    }
}
