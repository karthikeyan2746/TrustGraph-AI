package com.trustgraph.integration;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * End-to-end API security checks against a real MySQL (Testcontainers). Skipped automatically when Docker is unavailable.
 * Covers Scenario J (unauthorised access) plus registration, wallet and secret-leak checks.
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest
@AutoConfigureMockMvc
class ApiSecurityIntegrationTest {
    @Container static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0");
    @DynamicPropertySource static void props(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", mysql::getJdbcUrl); r.add("spring.datasource.username", mysql::getUsername); r.add("spring.datasource.password", mysql::getPassword);
        r.add("trustgraph.ai.base-url", () -> "http://localhost:9");   // AI intentionally unreachable
        r.add("trustgraph.ai.internal-key", () -> "test-only-internal-key");
        r.add("trustgraph.jwt.secret", () -> "test-only-jwt-secret-at-least-32-bytes-long");
        r.add("trustgraph.otp.secret", () -> "test-only-otp-secret-at-least-32-bytes-long");
        r.add("trustgraph.cors.allowed-origins", () -> "http://localhost:5173");
    }
    @Autowired MockMvc mvc; @Autowired ObjectMapper om;

    String registerAndGetToken(String email) throws Exception {
        String body = "{\"email\":\"" + email + "\",\"fullName\":\"Test User\",\"password\":\"Str0ngPassw0rd!\",\"homeCity\":\"Coimbatore\"}";
        var res = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isCreated()).andReturn();
        JsonNode n = om.readTree(res.getResponse().getContentAsString());
        assertFalse(res.getResponse().getContentAsString().contains("passwordHash"), "password hash must never be returned");
        assertTrue(res.getResponse().getHeader("Set-Cookie").contains("HttpOnly"));
        assertFalse(res.getResponse().getContentAsString().contains("refresh"), "refresh token must not be in the JSON body");
        return n.path("data").path("accessToken").asText();
    }

    @Test void unauthenticatedRequestsGet401() throws Exception {
        mvc.perform(get("/api/wallet")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/dashboard")).andExpect(status().isUnauthorized());
    }
    @Test void customerCannotReachAnalystOrAdminApis() throws Exception {
        String t = registerAndGetToken("rbac1@example.com");
        mvc.perform(get("/api/admin/dashboard").header("Authorization", "Bearer " + t)).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/audit-logs").header("Authorization", "Bearer " + t)).andExpect(status().isForbidden());
        mvc.perform(get("/api/analyst/cases").header("Authorization", "Bearer " + t)).andExpect(status().isForbidden());
        mvc.perform(post("/api/analyst/cases/1/approve").header("Authorization", "Bearer " + t).contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isForbidden());
    }
    @Test void newCustomerSeesSimulatedWalletAndCanAddNoBeneficiaryWithBadAccount() throws Exception {
        String t = registerAndGetToken("wallet1@example.com");
        mvc.perform(get("/api/wallet").header("Authorization", "Bearer " + t)).andExpect(status().isOk()).andExpect(jsonPath("$.data.currency").value("INR")).andExpect(jsonPath("$.data.notice").exists());
        mvc.perform(post("/api/beneficiaries").header("Authorization", "Bearer " + t).contentType(MediaType.APPLICATION_JSON).content("{\"accountNumber\":\"bad\",\"nickname\":\"x\"}")).andExpect(status().isBadRequest());
    }
    @Test void refreshRequiresCsrfHeader() throws Exception {
        mvc.perform(post("/api/auth/refresh")).andExpect(status().isForbidden());
    }
    @Test void repeatedBadLoginsLockAccountWithGenericErrors() throws Exception {
        registerAndGetToken("lock1@example.com");
        for (int i = 0; i < 5; i++)
            mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"lock1@example.com\",\"password\":\"wrong-password\"}")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"lock1@example.com\",\"password\":\"Str0ngPassw0rd!\"}")).andExpect(status().isLocked());
    }
}
