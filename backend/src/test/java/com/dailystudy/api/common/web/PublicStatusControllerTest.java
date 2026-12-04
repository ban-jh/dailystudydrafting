package com.dailystudy.api.common.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dailystudy.api.common.error.BusinessException;
import com.dailystudy.api.common.error.ErrorCode;
import com.dailystudy.api.common.error.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** DB 없이 공통 응답·예외 형식을 확인한다. */
class PublicStatusControllerTest {

    @RestController
    static class FailingController {
        @GetMapping("/test/conflict")
        void conflict() {
            throw new BusinessException(ErrorCode.INVALID_STATE);
        }
    }

    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new PublicStatusController(), new FailingController())
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    @Test
    void 상태_조회는_공통_응답으로_감싼다() throws Exception {
        mvc.perform(get("/api/public/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.maintenance").value(false));
    }

    @Test
    void 업무_예외는_오류_코드와_상태로_바뀐다() throws Exception {
        mvc.perform(get("/test/conflict"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error").value("INVALID_STATE"));
    }
}
