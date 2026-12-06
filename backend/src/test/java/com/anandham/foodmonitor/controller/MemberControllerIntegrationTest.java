package com.anandham.foodmonitor.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.anandham.foodmonitor.entity.AssignmentType;
import com.anandham.foodmonitor.entity.MemberStatus;
import com.anandham.foodmonitor.entity.RotationState;
import com.anandham.foodmonitor.repository.AssignmentHistoryRepository;
import com.anandham.foodmonitor.repository.CleaningAssignmentRepository;
import com.anandham.foodmonitor.repository.CookingAssignmentRepository;
import com.anandham.foodmonitor.repository.FoodRecordRepository;
import com.anandham.foodmonitor.repository.MemberRepository;
import com.anandham.foodmonitor.repository.NotificationRepository;
import com.anandham.foodmonitor.repository.RotationCycleProgressRepository;
import com.anandham.foodmonitor.repository.RotationStateRepository;
import com.anandham.foodmonitor.repository.UserRepository;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MemberControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private AssignmentHistoryRepository assignmentHistoryRepository;

    @Autowired
    private FoodRecordRepository foodRecordRepository;

    @Autowired
    private CleaningAssignmentRepository cleaningAssignmentRepository;

    @Autowired
    private CookingAssignmentRepository cookingAssignmentRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private RotationCycleProgressRepository rotationCycleProgressRepository;

    @Autowired
    private RotationStateRepository rotationStateRepository;

    private String adminToken;

    @BeforeEach
    void setUp() throws Exception {
        cleanTestData();
        adminToken = loginAndExtractToken("testadmin", "TestAdminPassword123!");
    }

    @AfterEach
    void tearDown() {
        cleanTestData();
    }

    @Test
    void shouldCreateListUpdateDeactivateAndReactivateMembersWithLoginLink() throws Exception {
        MvcResult createResult = mockMvc.perform(post("/api/members")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "memberCode", "anf-101",
                                "fullName", "Dinesh Kumar",
                                "phoneNumber", "98765 11101",
                                "registrationDate", "2026-02-01",
                                "username", "dinesh",
                                "initialPassword", "DineshPass123!"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.memberCode").value("ANF-101"))
                .andExpect(jsonPath("$.fullName").value("Dinesh Kumar"))
                .andExpect(jsonPath("$.phoneNumber").value("9876511101"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.username").value("dinesh"))
                .andReturn();

        long memberId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        // Member can log in, but cannot access admin-only /api/members
        String memberToken = loginAndExtractToken("dinesh", "DineshPass123!");
        mockMvc.perform(get("/api/members")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isForbidden());

        // Search without optional query parameters (status/search omitted)
        mockMvc.perform(get("/api/members")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        // Search and pagination
        mockMvc.perform(get("/api/members")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("status", "ACTIVE")
                        .param("search", "Dinesh")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(memberId));

        // Get by ID and update
        mockMvc.perform(get("/api/members/{id}", memberId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("dinesh"));

        mockMvc.perform(put("/api/members/{id}", memberId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "memberCode", "ANF-101",
                                "fullName", "Dinesh K",
                                "phoneNumber", "9876511102"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Dinesh K"))
                .andExpect(jsonPath("$.phoneNumber").value("9876511102"));

        // Deactivate member disables linked login
        mockMvc.perform(patch("/api/members/{id}/deactivate", memberId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INACTIVE"))
                .andExpect(jsonPath("$.deactivatedAt").isNotEmpty());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "dinesh",
                                "password", "DineshPass123!"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Account is disabled"));

        // Registering another active member with the same phone succeeds while first is INACTIVE,
        // then reactivating the first detects the active phone conflict (409)
        MvcResult secondResult = mockMvc.perform(post("/api/members")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "memberCode", "ANF-102",
                                "fullName", "Eswar Raj",
                                "phoneNumber", "9876511102"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").isEmpty())
                .andReturn();
        long secondId = objectMapper.readTree(secondResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(patch("/api/members/{id}/activate", memberId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict());

        // Deactivate second member, then reactivate first member -> login works again
        mockMvc.perform(patch("/api/members/{id}/deactivate", secondId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/members/{id}/activate", memberId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        assertThat(loginAndExtractToken("dinesh", "DineshPass123!")).isNotBlank();

        // Admin can provision login credentials for a member created without one (secondId)
        mockMvc.perform(put("/api/members/{id}/credentials", secondId)
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "eswar",
                                "password", "EswarPass123!"))))
                .andExpect(status().isForbidden());

        // Duplicate username conflict -> 409
        mockMvc.perform(put("/api/members/{id}/credentials", secondId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "dinesh",
                                "password", "EswarPass123!"))))
                .andExpect(status().isConflict());

        // Admin provisions login for secondId (currently INACTIVE -> stays disabled until activated)
        mockMvc.perform(put("/api/members/{id}/credentials", secondId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "eswar",
                                "password", "EswarPass123!"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("eswar"))
                .andExpect(jsonPath("$.hasLoginAccount").value(true));

        // Admin resets password for active member (memberId)
        mockMvc.perform(put("/api/members/{id}/credentials", memberId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "dinesh",
                                "password", "ResetPass999!"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("dinesh"));

        assertThat(loginAndExtractToken("dinesh", "ResetPass999!")).isNotBlank();
    }

    @Test
    void shouldRejectInvalidAndConflictingMemberRequests() throws Exception {
        mockMvc.perform(post("/api/members")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "memberCode", "",
                                "fullName", "",
                                "phoneNumber", "abc"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.memberCode").exists())
                .andExpect(jsonPath("$.fieldErrors.fullName").exists())
                .andExpect(jsonPath("$.fieldErrors.phoneNumber").exists());

        mockMvc.perform(post("/api/members")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "memberCode", "ANF-201",
                                "fullName", "Gokul Nath",
                                "phoneNumber", "9876522201"))))
                .andExpect(status().isCreated());

        // Duplicate memberCode -> 409
        mockMvc.perform(post("/api/members")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "memberCode", "anf-201",
                                "fullName", "Another Person",
                                "phoneNumber", "9876522202"))))
                .andExpect(status().isConflict());

        // Duplicate active phone -> 409
        mockMvc.perform(post("/api/members")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "memberCode", "ANF-202",
                                "fullName", "Another Person",
                                "phoneNumber", "9876522201"))))
                .andExpect(status().isConflict());

        assertThat(memberRepository.countByStatus(MemberStatus.ACTIVE)).isEqualTo(1);
    }

    private void cleanTestData() {
        notificationRepository.deleteAll();
        assignmentHistoryRepository.deleteAll();
        foodRecordRepository.deleteAll();
        cleaningAssignmentRepository.deleteAll();
        cookingAssignmentRepository.deleteAll();
        rotationCycleProgressRepository.deleteAll();
        rotationStateRepository.save(new RotationState(AssignmentType.COOKING, 1L));
        rotationStateRepository.save(new RotationState(AssignmentType.CLEANING, 1L));
        userRepository.findAll().stream()
                .filter(u -> !"testadmin".equalsIgnoreCase(u.getUsername()))
                .forEach(userRepository::delete);
        memberRepository.deleteAll();
    }

    private String loginAndExtractToken(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", username,
                                "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("token").asString();
    }
}
