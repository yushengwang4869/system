package com.smartquote.common.exception;

import com.smartquote.common.constant.TraceConstants;
import com.smartquote.common.result.Result;
import com.smartquote.security.JwtUtil;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 验证 T12 统一响应、异常映射与 traceId 行为。
 */
@SpringBootTest
@AutoConfigureMockMvc
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtil jwtUtil;

    @MockitoBean
    private StringRedisTemplate stringRedisTemplate;

    private String authorization;

    @BeforeEach
    void setUp() {
        authorization = "Bearer " + jwtUtil.generate(1L, "admin", "ADMIN");
    }

    @TestConfiguration
    static class StubControllerConfig {

        @Bean
        StubController stubController() {
            return new StubController();
        }
    }

    @RestController
    @RequestMapping("/api/v1/t12-test")
    static class StubController {

        @GetMapping("/ok")
        Result<Map<String, Object>> ok() {
            return Result.ok(Map.of("name", "ok"));
        }

        @GetMapping("/void")
        Result<Void> voidResult() {
            return Result.ok();
        }

        @GetMapping("/param")
        int param(@RequestParam int age) {
            return age;
        }

        @GetMapping("/missing")
        String missing(@RequestParam String name) {
            return name;
        }

        @PostMapping("/body")
        String body(@Valid @RequestBody BodyReq req) {
            return req.name();
        }

        @GetMapping("/not-found")
        void notFound() {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        @GetMapping("/forbidden")
        void forbidden() {
            throw new BizException(ErrorCode.FORBIDDEN);
        }

        @GetMapping("/conflict")
        void conflict() {
            throw new BizException(ErrorCode.STATE_CONFLICT);
        }

        @GetMapping("/error")
        void error() {
            throw new IllegalStateException("boom");
        }
    }

    record BodyReq(@NotBlank(message = "名称不能为空") String name,
                   @Min(value = 1, message = "数量至少为 1") int qty) {
    }

    @Test
    void shouldReturnUnifiedSuccessWithTraceId() throws Exception {
        mockMvc.perform(get("/api/v1/t12-test/ok").header(HttpHeaders.AUTHORIZATION, authorization))
                .andExpect(status().isOk())
                .andExpect(header().exists(TraceConstants.TRACE_HEADER))
                .andExpect(jsonPath("$.code").value(1))
                .andExpect(jsonPath("$.msg").value("success"))
                .andExpect(jsonPath("$.data.name").value("ok"))
                .andExpect(jsonPath("$.traceId").value(matchesPattern("[0-9a-f]{8}")));
    }

    @Test
    void shouldKeepDataAndTraceIdFieldsWhenDataIsNull() throws Exception {
        mockMvc.perform(get("/api/v1/t12-test/void").header(HttpHeaders.AUTHORIZATION, authorization))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1))
                .andExpect(jsonPath("$.data").isEmpty())
                .andExpect(jsonPath("$.traceId").isNotEmpty());
    }

    @Test
    void shouldReturn401WhenTokenMissing() throws Exception {
        mockMvc.perform(get("/api/v1/t12-test/ok"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40101))
                .andExpect(jsonPath("$.traceId").isNotEmpty());
    }

    @Test
    void shouldReturn400WhenParameterTypeMismatch() throws Exception {
        mockMvc.perform(get("/api/v1/t12-test/param")
                        .param("age", "abc")
                        .header(HttpHeaders.AUTHORIZATION, authorization))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001))
                .andExpect(jsonPath("$.traceId").isNotEmpty());
    }

    @Test
    void shouldReturn400WhenParameterMissing() throws Exception {
        mockMvc.perform(get("/api/v1/t12-test/missing").header(HttpHeaders.AUTHORIZATION, authorization))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001))
                .andExpect(jsonPath("$.msg").value(containsString("name")));
    }

    @Test
    void shouldReturn400WhenBodyInvalid() throws Exception {
        mockMvc.perform(post("/api/v1/t12-test/body")
                        .header(HttpHeaders.AUTHORIZATION, authorization)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"qty\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001))
                .andExpect(jsonPath("$.data.name").value("名称不能为空"))
                .andExpect(jsonPath("$.data.qty").value("数量至少为 1"));
    }

    @Test
    void shouldReturn400WhenBodyMalformed() throws Exception {
        mockMvc.perform(post("/api/v1/t12-test/body")
                        .header(HttpHeaders.AUTHORIZATION, authorization)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{bad json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
    }

    @Test
    void shouldReturn403WhenForbidden() throws Exception {
        mockMvc.perform(get("/api/v1/t12-test/forbidden").header(HttpHeaders.AUTHORIZATION, authorization))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
    }

    @Test
    void shouldReturn404WhenResourceMissing() throws Exception {
        mockMvc.perform(get("/api/v1/t12-test/not-found").header(HttpHeaders.AUTHORIZATION, authorization))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40401));
    }

    @Test
    void shouldReturnUnified404ForUnknownPath() throws Exception {
        mockMvc.perform(get("/api/v1/no-such-endpoint").header(HttpHeaders.AUTHORIZATION, authorization))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40401))
                .andExpect(jsonPath("$.traceId").isNotEmpty());
    }

    @Test
    void shouldReturn409WhenStateConflict() throws Exception {
        mockMvc.perform(get("/api/v1/t12-test/conflict").header(HttpHeaders.AUTHORIZATION, authorization))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40902));
    }

    @Test
    void shouldReturn500WithoutStackTrace() throws Exception {
        mockMvc.perform(get("/api/v1/t12-test/error").header(HttpHeaders.AUTHORIZATION, authorization))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value(50001))
                .andExpect(jsonPath("$.msg").value("服务异常"))
                .andExpect(jsonPath("$.traceId").isNotEmpty())
                .andExpect(content().string(not(containsString("java.lang"))))
                .andExpect(content().string(not(containsString("IllegalStateException"))));
    }
}
