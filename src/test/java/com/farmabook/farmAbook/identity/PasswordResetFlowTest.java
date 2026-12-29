package com.farmabook.farmAbook.identity;

import com.farmabook.farmAbook.common.security.JwtUtil;
import com.farmabook.farmAbook.identity.service.ResetMailer;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * From the forgotten password to the new login.
 * Needs Postgres with the files in db/ applied. The codes are saved in their own
 * transactions, so the user of the test is deleted afterwards.
 */
@SpringBootTest(properties = "news.feed.enabled=false")
@AutoConfigureMockMvc
class PasswordResetFlowTest {

    private static final String PHONE = "0000000417"; // no real number starts with 0
    private static final String MINE = " where user_id = (select user_id from users where phone = '" + PHONE + "')";
    private static final String EMAIL = "reset-test@example.invalid";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper json;
    @Autowired private JdbcTemplate db;
    @Autowired private JwtUtil jwtUtil;
    @MockitoBean private ResetMailer mailer;

    @BeforeEach
    void register() throws Exception {
        cleanUp();
        when(mailer.isReady()).thenReturn(true);
        assertThat(call("/api/users/register", Map.of("username", "Ramesh", "phone", PHONE, "email", EMAIL,
                "password", "old-password", "roleType", "BUYER"), null).getStatus()).isEqualTo(201);
    }

    @AfterEach
    void cleanUp() {
        db.update("delete from login_attempts where phone = ?", PHONE);
        db.update("delete from user_roles where user_id in (select user_id from users where phone = ?)", PHONE);
        db.update("delete from users where phone = ?", PHONE);
    }

    @Test
    void anEmailedCodeGivesANewPasswordOnceAndEndsOldLogins() throws Exception {
        String oldLogin = login("old-password");
        assertThat(myAccount(oldLogin).getStatus()).isEqualTo(200);

        String code = requestCode();
        assertThat(db.queryForObject("select code_hash from password_resets" + MINE, String.class)).doesNotContain(code);
        Thread.sleep(1100); // logins are timed in whole seconds
        assertThat(reset(code, "new-password").getStatus()).isEqualTo(200);
        verify(mailer, timeout(5000)).sendChanged(EMAIL, "Ramesh", "te");

        MockHttpServletResponse ended = myAccount(oldLogin);
        assertThat(ended.getStatus()).isEqualTo(401);
        assertThat(ended.getContentAsString()).contains("SESSION_ENDED");
        assertThat(tryLogin("old-password").getStatus()).isEqualTo(401);
        assertThat(myAccount(login("new-password")).getStatus()).isEqualTo(200);

        assertThat(reset(code, "third-password").getStatus()).isEqualTo(409);
    }

    @Test
    void aRenewedLoginLastsLongerAndSigningOutEndsAllItsVersions() throws Exception {
        String first = login("old-password");
        String otherPhone = login("old-password");
        Thread.sleep(1100); // the time in a login has no parts of a second
        String renewed = newToken(call("/api/users/me/login/renew", Map.of(), first));
        assertThat(jwtUtil.validateToken(renewed).getExpiration())
                .isAfter(jwtUtil.validateToken(first).getExpiration())
                .isAfter(Date.from(Instant.now().plus(Duration.ofDays(29))));
        assertThat(myAccount(renewed).getStatus()).isEqualTo(200);

        assertThat(call("/api/users/me/logout", Map.of(), renewed).getStatus()).isEqualTo(200);
        assertThat(myAccount(renewed).getContentAsString()).contains("SESSION_ENDED");
        assertThat(myAccount(first).getStatus()).isEqualTo(401);
        assertThat(call("/api/users/me/login/renew", Map.of(), first).getStatus()).isEqualTo(401);
        assertThat(myAccount(otherPhone).getStatus()).isEqualTo(200);
        assertThat(call("/api/users/me/login/renew", Map.of(), null).getStatus()).isEqualTo(403);
        db.update("delete from ended_logins where login_id = ?",
                UUID.fromString(jwtUtil.validateToken(first).getId()));
    }

    @Test
    void changingThePasswordEndsTheOtherPhones() throws Exception {
        String mine = login("old-password");
        String otherPhone = login("old-password");
        Thread.sleep(1100);
        String next = newToken(call("/api/users/me/password",
                Map.of("currentPassword", "old-password", "newPassword", "new-password"), mine));
        assertThat(myAccount(otherPhone).getStatus()).isEqualTo(401);
        assertThat(myAccount(mine).getStatus()).isEqualTo(401);
        assertThat(myAccount(next).getStatus()).isEqualTo(200);
    }

    @Test
    void rolesCountAsTheyAreNow() throws Exception {
        UUID user = db.queryForObject("select user_id from users where phone = ?", UUID.class, PHONE);
        // An admin role that was taken away after the login
        assertThat(call("/api/password-reset/admin-code", Map.of("phone", PHONE), token(user, "ADMIN")).getStatus())
                .isEqualTo(403);
    }

    private String newToken(MockHttpServletResponse response) throws Exception {
        assertThat(response.getStatus()).isEqualTo(200);
        return json.readTree(response.getContentAsString()).at("/response/token").asText();
    }

    @Test
    void aCodeStopsWorkingAfterFiveWrongTries() throws Exception {
        String code = requestCode();
        String wrong = code.equals("111111") ? "222222" : "111111";
        for (int i = 0; i < 5; i++) {
            assertThat(reset(wrong, "new-password").getStatus()).isEqualTo(409);
        }
        assertThat(reset(code, "new-password").getStatus()).isEqualTo(409);
        login("old-password");
    }

    @Test
    void aCodeExpires() throws Exception {
        String code = requestCode();
        db.update("update password_resets set expires_at = now() - interval '1 second'" + MINE);
        assertThat(reset(code, "new-password").getStatus()).isEqualTo(409);
    }

    @Test
    void unknownNumbersGetTheSameAnswers() throws Exception {
        MockHttpServletResponse known = call("/api/password-reset/request", Map.of("phone", PHONE), null);
        MockHttpServletResponse unknown = call("/api/password-reset/request", Map.of("phone", "0000000418"), null);
        assertThat(unknown.getStatus()).isEqualTo(known.getStatus()).isEqualTo(200);
        assertThat(unknown.getContentAsString()).isEqualTo(known.getContentAsString());

        String body = reset("111111", "new-password").getContentAsString();
        assertThat(call("/api/password-reset", Map.of("phone", "0000000418", "code", "111111",
                "newPassword", "new-password"), null).getContentAsString()).isEqualTo(body);
        verify(mailer, after(500).atMostOnce()).sendCode(any(), any(), any(), anyLong(), any());
    }

    @Test
    void emailsAreLimited() throws Exception {
        requestCode();
        call("/api/password-reset/request", Map.of("phone", PHONE), null); // too soon
        verify(mailer, after(700).times(1)).sendCode(any(), any(), any(), anyLong(), any());

        db.update("update password_resets set sent_at = now() - interval '2 minutes', day_count = 5" + MINE);
        call("/api/password-reset/request", Map.of("phone", PHONE), null); // too many today
        verify(mailer, after(700).times(1)).sendCode(any(), any(), any(), anyLong(), any());

        db.update("update password_resets set day_start = now() - interval '25 hours'" + MINE);
        call("/api/password-reset/request", Map.of("phone", PHONE), null);
        verify(mailer, timeout(5000).times(2)).sendCode(any(), any(), any(), anyLong(), any());
    }

    @Test
    void anAdminCanGiveACodeThatAnEmailDoesNotReplace() throws Exception {
        UUID user = db.queryForObject("select user_id from users where phone = ?", UUID.class, PHONE);
        assertThat(call("/api/password-reset/admin-code", Map.of("phone", PHONE), null).getStatus()).isEqualTo(403);
        assertThat(call("/api/password-reset/admin-code", Map.of("phone", PHONE), token(user, "FARMER")).getStatus())
                .isEqualTo(403);

        db.update("""
                insert into user_roles (user_role_id, user_id, role_id, granted_at)
                select gen_random_uuid(), ?, role_id, now() from roles where name = 'ADMIN'""", user);
        String admin = token(user, "ADMIN");
        assertThat(call("/api/password-reset/admin-code", Map.of("phone", "0000000418"), admin).getStatus())
                .isEqualTo(404);
        JsonNode given = json.readTree(call("/api/password-reset/admin-code", Map.of("phone", PHONE), admin)
                .getContentAsString()).get("response");
        assertThat(given.get("username").asText()).isEqualTo("Ramesh");
        assertThat(given.get("validMinutes").asInt()).isEqualTo(30);

        call("/api/password-reset/request", Map.of("phone", PHONE), null);
        verify(mailer, after(700).never()).sendCode(any(), any(), any(), anyLong(), any());
        assertThat(reset(given.get("code").asText(), "new-password").getStatus()).isEqualTo(200);
        login("new-password");
    }

    @Test
    void aClosedAccountGetsNoCodeAndItsLoginsEnd() throws Exception {
        String login = login("old-password");
        db.update("update users set is_active = false where phone = ?", PHONE);
        assertThat(myAccount(login).getStatus()).isEqualTo(401);
        call("/api/password-reset/request", Map.of("phone", PHONE), null);
        verify(mailer, after(700).never()).sendCode(any(), any(), any(), anyLong(), any());
    }

    @Test
    void saysWhenEmailIsNotSetUpAndChecksTheInput() throws Exception {
        assertThat(reset("12345", "new-password").getStatus()).isEqualTo(400);
        assertThat(reset("123456", "short").getStatus()).isEqualTo(400);
        when(mailer.isReady()).thenReturn(false);
        assertThat(call("/api/password-reset/request", Map.of("phone", PHONE), null).getContentAsString())
                .contains("Codes cannot be sent by email now");
        verify(mailer, never()).sendCode(any(), any(), any(), anyLong(), any());
    }

    private String requestCode() throws Exception {
        assertThat(call("/api/password-reset/request", Map.of("phone", PHONE), null).getStatus()).isEqualTo(200);
        ArgumentCaptor<String> code = ArgumentCaptor.forClass(String.class);
        verify(mailer, timeout(5000)).sendCode(eq(EMAIL), eq("Ramesh"), code.capture(), eq(10L), eq("te"));
        assertThat(code.getValue()).matches("\\d{6}");
        return code.getValue();
    }

    private MockHttpServletResponse reset(String code, String password) throws Exception {
        return call("/api/password-reset", Map.of("phone", PHONE, "code", code, "newPassword", password), null);
    }

    private MockHttpServletResponse tryLogin(String password) throws Exception {
        return call("/api/users/login", Map.of("phone", PHONE, "password", password), null);
    }

    private String login(String password) throws Exception {
        MockHttpServletResponse response = tryLogin(password);
        assertThat(response.getStatus()).isEqualTo(200);
        return json.readTree(response.getContentAsString()).at("/response/token").asText();
    }

    private String token(UUID user, String role) {
        return jwtUtil.generateToken(user.toString(), Set.of(role), 5);
    }

    private MockHttpServletResponse myAccount(String token) throws Exception {
        return mockMvc.perform(get("/api/users/me").header("Authorization", "Bearer " + token))
                .andReturn().getResponse();
    }

    private MockHttpServletResponse call(String path, Map<String, ?> body, String token) throws Exception {
        var request = post(path).contentType(MediaType.APPLICATION_JSON).header("Accept-Language", "te")
                .content(json.writeValueAsString(body));
        if (token != null) request.header("Authorization", "Bearer " + token);
        return mockMvc.perform(request).andReturn().getResponse();
    }
}
