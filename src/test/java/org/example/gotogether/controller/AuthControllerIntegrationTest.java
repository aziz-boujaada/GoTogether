package org.example.gotogether.controller;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.example.gotogether.entity.User;
import org.example.gotogether.enums.UserRole;
import org.example.gotogether.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.MOCK
)
@org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
@Transactional
class AuthControllerIntegrationTest {
    private static final String TEST_PASSWORD = "StrongPassword123";
    private static final String TEST_JWT_SECRET = "local-test-signing-key-must-be-at-least-32-bytes";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void registersPassengerAndStoresOnlyBcryptHash() throws Exception {
        String email = uniqueEmail();
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody(email, "PASSENGER", null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Test User"))
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.phone").value("0612345678"))
                .andExpect(jsonPath("$.role").value("PASSENGER"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.password").doesNotExist());

        User user = userRepository.findByEmailIgnoreCase(email).orElseThrow();
        org.junit.jupiter.api.Assertions.assertNotEquals(TEST_PASSWORD, user.getPassword());
        org.junit.jupiter.api.Assertions.assertTrue(passwordEncoder.matches(TEST_PASSWORD, user.getPassword()));
    }

    @Test
    void registrationRequiresDriverPermitAndRejectsPublicAdmin() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody(uniqueEmail(), "DRIVER", null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.permisNumber").exists());

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody(uniqueEmail(), "ADMIN", null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.role").exists());

        String driverEmail = uniqueEmail();
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody(driverEmail, "DRIVER", "PERMIT-" + UUID.randomUUID())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.permisNumber").exists());
    }

    @Test
    void invalidRegistrationInputReturnsFieldErrors() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"","email":"not-an-email","phone":"","password":"short","role":"PASSENGER"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists());
    }

    @Test
    void registrationRejectsDuplicateEmailRegardlessOfCase() throws Exception {
        String email = uniqueEmail();
        String body = registerBody(email, "PASSENGER", null);

        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());

        String duplicateWithDifferentCase = body.replace(email, email.toUpperCase());
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(duplicateWithDifferentCase))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("Email")))
                .andExpect(jsonPath("$.errors.email").exists());
    }

    @Test
    void loginIssuesBearerTokenAndMeReturnsProfile() throws Exception {
        String email = registerAndLoginSetup("PASSENGER");
        String token = login(email);

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.role").value("PASSENGER"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.permisNumber").doesNotExist());
    }

    @Test
    void invalidCredentialsAndInactiveAccountsReturnUnauthorized() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(uniqueEmail(), TEST_PASSWORD)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"))
                .andExpect(jsonPath("$.errors").isMap());

        User activeUser = user(UserRole.PASSENGER, true);
        activeUser.setEmail(uniqueEmail());
        userRepository.save(activeUser);
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(activeUser.getEmail(), "WrongPassword")))
                .andExpect(status().isUnauthorized());

        User inactiveUser = user(UserRole.PASSENGER, false);
        inactiveUser.setEmail(uniqueEmail());
        userRepository.save(inactiveUser);
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(inactiveUser.getEmail(), TEST_PASSWORD)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void protectedEndpointsRejectMissingInvalidAndExpiredTokens() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").exists());

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized());

        User user = userRepository.save(user(UserRole.PASSENGER, true));
        String expired = expiredToken(user.getId());
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + expired))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + tokenWithoutExpiration(user.getId())))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutRequiresAuthenticationAndReturnsNoContent() throws Exception {
        mockMvc.perform(post("/api/auth/logout"))
                .andExpect(status().isUnauthorized());

        String email = registerAndLoginSetup("PASSENGER");
        String token = login(email);
        mockMvc.perform(post("/api/auth/logout").header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
    }

    @Test
    void rolePoliciesRestrictUserManagementAndReservationRoutes() throws Exception {
        String passengerEmail = registerAndLoginSetup("PASSENGER");
        String passengerToken = login(passengerEmail);

        mockMvc.perform(get("/api/users").header("Authorization", "Bearer " + passengerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/trips").header("Authorization", "Bearer " + passengerToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());

        String driverEmail = registerDriver();
        String driverToken = login(driverEmail);
        mockMvc.perform(post("/api/reservations").header("Authorization", "Bearer " + driverToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/trips").header("Authorization", "Bearer " + driverToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/reservations").header("Authorization", "Bearer " + passengerToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());

        User admin = user(UserRole.ADMIN, true);
        admin.setEmail(uniqueEmail());
        userRepository.save(admin);
        String adminToken = login(admin.getEmail());
        mockMvc.perform(get("/api/users").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    @Test
    void corsAllowsFrontendAuthorizationAndContentTypeHeaders() throws Exception {
        mockMvc.perform(options("/api/auth/me")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "Authorization, Content-Type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
                .andExpect(header().string("Access-Control-Allow-Headers", containsString("Authorization")));
    }

    private String registerAndLoginSetup(String role) throws Exception {
        String email = uniqueEmail();
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody(email, role, null)))
                .andExpect(status().isCreated());
        return email;
    }

    private String registerDriver() throws Exception {
        String email = uniqueEmail();
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody(email, "DRIVER", "PERMIT-" + UUID.randomUUID())))
                .andExpect(status().isCreated());
        return email;
    }

    private String login(String email) throws Exception {
        String response = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(email, TEST_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.user.id").isNumber())
                .andExpect(jsonPath("$.user.name").value("Test User"))
                .andExpect(jsonPath("$.user.role").isString())
                .andExpect(jsonPath("$.user.email").doesNotExist())
                .andReturn()
                .getResponse()
                .getContentAsString();
        Matcher tokenMatcher = Pattern.compile("\"accessToken\"\\s*:\\s*\"([^\"]+)\"").matcher(response);
        org.junit.jupiter.api.Assertions.assertTrue(tokenMatcher.find());
        return tokenMatcher.group(1);
    }

    private User user(UserRole role, boolean active) {
        User user = new User();
        user.setName("Test User");
        user.setPhone("phone-" + UUID.randomUUID());
        user.setPassword(passwordEncoder.encode(TEST_PASSWORD));
        user.setRole(role);
        user.setActive(active);
        return user;
    }

    private String registerBody(String email, String role, String permisNumber) throws Exception {
        StringBuilder body = new StringBuilder("{")
                .append("\"name\":\"Test User\",")
                .append("\"email\":\"").append(email).append("\",")
                .append("\"phone\":\"0612345678\",")
                .append("\"password\":\"").append(TEST_PASSWORD).append("\",")
                .append("\"role\":\"").append(role).append("\"");
        if (permisNumber != null) {
            body.append(",\"permisNumber\":\"").append(permisNumber).append("\"");
        }
        return body.append('}').toString();
    }

    private String loginBody(String email, String password) throws Exception {
        return "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
    }

    private String expiredToken(Long userId) {
        byte[] keyBytes = TEST_JWT_SECRET.getBytes(StandardCharsets.UTF_8);
        SecretKey key = Keys.hmacShaKeyFor(keyBytes);
        Instant past = Instant.now().minusSeconds(120);
        return Jwts.builder()
                .subject(userId.toString())
                .issuedAt(Date.from(past.minusSeconds(60)))
                .expiration(Date.from(past))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    private String tokenWithoutExpiration(Long userId) {
        SecretKey key = Keys.hmacShaKeyFor(TEST_JWT_SECRET.getBytes(StandardCharsets.UTF_8));
        return Jwts.builder()
                .subject(userId.toString())
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    private String uniqueEmail() {
        return "user-" + UUID.randomUUID() + "@example.test";
    }
}
