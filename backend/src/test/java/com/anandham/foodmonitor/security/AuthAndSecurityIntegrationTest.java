package com.anandham.foodmonitor.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.anandham.foodmonitor.entity.Member;
import com.anandham.foodmonitor.entity.MemberStatus;
import com.anandham.foodmonitor.entity.Role;
import com.anandham.foodmonitor.entity.RoleName;
import com.anandham.foodmonitor.entity.User;
import com.anandham.foodmonitor.repository.MemberRepository;
import com.anandham.foodmonitor.repository.RoleRepository;
import com.anandham.foodmonitor.repository.UserRepository;
import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(AuthAndSecurityIntegrationTest.TestRoleProbeController.class)
class AuthAndSecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Member activeMember;
    private User memberUser;

    @BeforeEach
    void setUp() {
        Role memberRole = roleRepository.findByName(RoleName.MEMBER)
                .orElseGet(() -> roleRepository.save(new Role(RoleName.MEMBER)));

        activeMember = new Member();
        activeMember.setMemberCode("ANF-SEC-01");
        activeMember.setFullName("Karthik Raja");
        activeMember.setPhoneNumber("9876500001");
        activeMember.setRegistrationDate(LocalDate.of(2026, 1, 1));
        activeMember.setStatus(MemberStatus.ACTIVE);
        activeMember = memberRepository.save(activeMember);

        memberUser = new User();
        memberUser.setUsername("karthik");
        memberUser.setPasswordHash(passwordEncoder.encode("MemberPass123!"));
        memberUser.setRole(memberRole);
        memberUser.setMember(activeMember);
        memberUser.setEnabled(true);
        memberUser = userRepository.save(memberUser);
    }

    @AfterEach
    void tearDown() {
        userRepository.findByUsernameIgnoreCase("karthik").ifPresent(userRepository::delete);
        memberRepository.findByMemberCodeIgnoreCase("ANF-SEC-01").ifPresent(memberRepository::delete);
    }

    @Test
    void shouldAuthenticateAdminAndMemberWithJwtAndReturnProfile() throws Exception {
        String adminToken = loginAndExtractToken("testadmin", "TestAdminPassword123!");
        assertThat(adminToken).isNotBlank();

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("testadmin"))
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        String memberToken = loginAndExtractToken("karthik", "MemberPass123!");
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("karthik"))
                .andExpect(jsonPath("$.role").value("MEMBER"))
                .andExpect(jsonPath("$.memberId").value(activeMember.getId()))
                .andExpect(jsonPath("$.fullName").value("Karthik Raja"));
    }

    @Test
    void shouldReturn401JsonForInvalidCredentialsInvalidJwtAndValidationErrors() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "testadmin",
                                "password", "WrongPassword"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("Invalid username or password"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "",
                                "password", ""))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.username").exists())
                .andExpect(jsonPath("$.fieldErrors.password").exists());

        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.path").value("/api/auth/me"));

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer invalid.jwt.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void shouldRejectDisabledOrDeactivatedMemberOnLoginAndTokenUse() throws Exception {
        String memberToken = loginAndExtractToken("karthik", "MemberPass123!");

        activeMember.setStatus(MemberStatus.INACTIVE);
        memberRepository.save(activeMember);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "karthik",
                                "password", "MemberPass123!"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("Account is disabled"));

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("Account is disabled"));
    }

    @Test
    void shouldChangePasswordSecurelyAndValidateRules() throws Exception {
        String memberToken = loginAndExtractToken("karthik", "MemberPass123!");

        mockMvc.perform(post("/api/auth/change-password")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "currentPassword", "WrongCurrent123!",
                                "newPassword", "NewStrongPass123!"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Current password is incorrect"));

        mockMvc.perform(post("/api/auth/change-password")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "currentPassword", "MemberPass123!",
                                "newPassword", "MemberPass123!"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("New password must be different from the current password"));

        mockMvc.perform(post("/api/auth/change-password")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "currentPassword", "MemberPass123!",
                                "newPassword", "NewStrongPass123!"))))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "karthik",
                                "password", "MemberPass123!"))))
                .andExpect(status().isUnauthorized());

        String newToken = loginAndExtractToken("karthik", "NewStrongPass123!");
        assertThat(newToken).isNotBlank();
    }

    @Test
    void shouldEnforceRoleRestrictionsOnUrlAndMethodSecurity() throws Exception {
        String adminToken = loginAndExtractToken("testadmin", "TestAdminPassword123!");
        String memberToken = loginAndExtractToken("karthik", "MemberPass123!");

        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/members")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"));

        mockMvc.perform(post("/api/cooking-assignments/generate")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/cleaning-assignments/generate")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/notifications/reminders/dispatch")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/test-security/admin-only")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(get("/api/test-security/admin-only")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/test-security/member-or-admin")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk());
    }

    private String loginAndExtractToken(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", username,
                                "password", password))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("token").asString();
    }

    @RestController
    @RequestMapping("/api/test-security")
    static class TestRoleProbeController {

        @GetMapping("/admin-only")
        @PreAuthorize("hasRole('ADMIN')")
        public Map<String, String> adminOnly() {
            return Map.of("access", "admin");
        }

        @GetMapping("/member-or-admin")
        @PreAuthorize("hasAnyRole('ADMIN', 'MEMBER')")
        public Map<String, String> memberOrAdmin() {
            return Map.of("access", "authenticated");
        }
    }
}
