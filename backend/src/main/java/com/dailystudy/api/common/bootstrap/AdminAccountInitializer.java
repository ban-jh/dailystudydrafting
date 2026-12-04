package com.dailystudy.api.common.bootstrap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 첫 관리자 계정을 만든다. 관리자(ROLE=ADMIN)가 한 명도 없을 때만 동작한다.
 * 비밀번호를 저장소(마이그레이션 SQL)에 남기지 않기 위해 시드 대신 환경값(ADMIN_INITIAL_*)을 쓴다.
 * 값이 비어 있으면 건너뛴다. 로그인 후 비밀번호를 바꾸고, 운영에서는 기동 후 환경값을 지운다.
 */
@Component
public class AdminAccountInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminAccountInitializer.class);

    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String password;
    private final String name;

    public AdminAccountInitializer(
            JdbcTemplate jdbc,
            PasswordEncoder passwordEncoder,
            @Value("${app.admin-init.email:}") String email,
            @Value("${app.admin-init.password:}") String password,
            @Value("${app.admin-init.name:관리자}") String name) {
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
        this.email = email.trim();
        this.password = password;
        this.name = name;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        Integer admins = jdbc.queryForObject("SELECT COUNT(*) FROM `USER` WHERE `ROLE` = 'ADMIN'", Integer.class);
        if (admins != null && admins > 0) {
            return;
        }
        if (!StringUtils.hasText(email) || !StringUtils.hasText(password)) {
            log.warn("관리자 계정이 없습니다. ADMIN_INITIAL_EMAIL, ADMIN_INITIAL_PASSWORD 를 설정하고 다시 기동하면 만들어집니다.");
            return;
        }
        if (password.length() < 8) {
            log.warn("ADMIN_INITIAL_PASSWORD 는 8자 이상이어야 합니다. 관리자 계정을 만들지 않았습니다.");
            return;
        }
        jdbc.update("""
                INSERT INTO `USER` (`LOGIN_ID`, `EMAIL`, `PASSWORD_HASH`, `NAME`, `ROLE`, `STATUS`, `TERMS_AGREED_AT`)
                VALUES (?, ?, ?, ?, 'ADMIN', 'ACTIVE', NOW())
                """, email, email, passwordEncoder.encode(password), name);
        log.info("첫 관리자 계정을 만들었습니다: {}", email);
    }
}
