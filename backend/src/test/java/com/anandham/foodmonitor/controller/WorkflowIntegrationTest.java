package com.anandham.foodmonitor.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.anandham.foodmonitor.entity.AssignmentType;
import com.anandham.foodmonitor.entity.Member;
import com.anandham.foodmonitor.entity.MemberStatus;
import com.anandham.foodmonitor.entity.Role;
import com.anandham.foodmonitor.entity.RoleName;
import com.anandham.foodmonitor.entity.RotationState;
import com.anandham.foodmonitor.entity.User;
import com.anandham.foodmonitor.repository.AssignmentHistoryRepository;
import com.anandham.foodmonitor.repository.CleaningAssignmentRepository;
import com.anandham.foodmonitor.repository.CookingAssignmentRepository;
import com.anandham.foodmonitor.repository.FoodRecordRepository;
import com.anandham.foodmonitor.repository.MemberRepository;
import com.anandham.foodmonitor.repository.NotificationRepository;
import com.anandham.foodmonitor.repository.RoleRepository;
import com.anandham.foodmonitor.repository.RotationCycleProgressRepository;
import com.anandham.foodmonitor.repository.RotationStateRepository;
import com.anandham.foodmonitor.repository.UserRepository;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WorkflowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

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
    private RotationCycleProgressRepository rotationCycleProgressRepository;

    @Autowired
    private RotationStateRepository rotationStateRepository;

    private String adminToken;
    private Member m1;
    private Member m2;
    private Member m3;
    private Member m4;
    private Member inactiveMember;

    @BeforeEach
    void setUp() throws Exception {
        cleanTestData();
        Role memberRole = roleRepository.findByName(RoleName.MEMBER)
                .orElseGet(() -> roleRepository.save(new Role(RoleName.MEMBER)));

        m1 = createMemberWithLogin("ANF-W01", "Arjun", "9876501001", LocalDate.of(2026, 1, 1), MemberStatus.ACTIVE, "arjun_w", memberRole);
        m2 = createMemberWithLogin("ANF-W02", "Bala", "9876501002", LocalDate.of(2026, 1, 2), MemberStatus.ACTIVE, "bala_w", memberRole);
        m3 = createMemberWithLogin("ANF-W03", "Charan", "9876501003", LocalDate.of(2026, 1, 3), MemberStatus.ACTIVE, "charan_w", memberRole);
        m4 = createMemberWithLogin("ANF-W04", "Deepak", "9876501004", LocalDate.of(2026, 1, 4), MemberStatus.ACTIVE, "deepak_w", memberRole);
        inactiveMember = createMemberWithLogin("ANF-W05", "Inactive Member", "9876501005", LocalDate.of(2026, 1, 5), MemberStatus.INACTIVE, null, memberRole);

        adminToken = loginAndExtractToken("testadmin", "TestAdminPassword123!");
    }

    @AfterEach
    void tearDown() {
        cleanTestData();
    }

    @Test
    void shouldGenerateFairSchedulesPreventOverlapEnforceOwnershipAndPopulateDashboardAndHistory() throws Exception {
        LocalDate today = LocalDate.now();
        LocalDate tomorrow = today.plusDays(1);

        // 1. Generate 4 days of cooking (today .. today+3): 4 active members -> 2 cooks/day = 2 duties each
        MvcResult cookGenResult = mockMvc.perform(post("/api/cooking-assignments/generate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "startDate", today.toString(),
                                "endDate", today.plusDays(3).toString(),
                                "allowSameDayOverlap", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.createdCount").value(4))
                .andExpect(jsonPath("$.skippedCount").value(0))
                .andReturn();

        JsonNode cookGenJson = objectMapper.readTree(cookGenResult.getResponse().getContentAsString());
        JsonNode todayCook = cookGenJson.get("createdAssignments").get(0);
        long todayCookId = todayCook.get("id").asLong();
        long cook1Id = todayCook.get("cooks").get(0).get("member").get("id").asLong();
        long cook2Id = todayCook.get("cooks").get(1).get("member").get("id").asLong();

        // Inactive member is never scheduled; each of 4 active members gets 2 cooking turns over 4 days
        Map<Long, Integer> cookCounts = new HashMap<>();
        for (JsonNode assignment : cookGenJson.get("createdAssignments")) {
            for (JsonNode cook : assignment.get("cooks")) {
                long memberId = cook.get("member").get("id").asLong();
                assertThat(memberId).isNotEqualTo(inactiveMember.getId());
                cookCounts.merge(memberId, 1, Integer::sum);
            }
        }
        assertThat(cookCounts).containsOnlyKeys(m1.getId(), m2.getId(), m3.getId(), m4.getId());
        assertThat(cookCounts.values()).containsOnly(2);

        // Re-generating overlapping range skips existing dates
        mockMvc.perform(post("/api/cooking-assignments/generate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "startDate", today.toString(),
                                "endDate", today.plusDays(3).toString(),
                                "allowSameDayOverlap", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.createdCount").value(0))
                .andExpect(jsonPath("$.skippedCount").value(4));

        // 2. Generate cleaning for today .. today+3: must exclude today's cooks on every date
        MvcResult cleanGenResult = mockMvc.perform(post("/api/cleaning-assignments/generate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "startDate", today.toString(),
                                "endDate", today.plusDays(3).toString(),
                                "allowSameDayOverlap", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.createdCount").value(4))
                .andReturn();

        JsonNode cleanGenJson = objectMapper.readTree(cleanGenResult.getResponse().getContentAsString());
        JsonNode todayClean = cleanGenJson.get("createdAssignments").get(0);
        long todayCleanId = todayClean.get("id").asLong();
        long todayCleanerId = todayClean.get("member").get("id").asLong();
        assertThat(todayCleanerId).isNotIn(cook1Id, cook2Id);

        // Find a non-cook member for today to test ownership restrictions
        long nonCookMemberId = List.of(m1.getId(), m2.getId(), m3.getId(), m4.getId()).stream()
                .filter(id -> id != cook1Id && id != cook2Id)
                .findFirst()
                .orElseThrow();
        String cook1Token = loginAndExtractToken(usernameForMemberId(cook1Id), "Pass12345!");
        String nonCookToken = loginAndExtractToken(usernameForMemberId(nonCookMemberId), "Pass12345!");
        String cleanerToken = loginAndExtractToken(usernameForMemberId(todayCleanerId), "Pass12345!");

        // 3. Ownership checks on food & status updates
        Map<String, Object> foodPayload = Map.of(
                "mealInfo", "Chapathi and Veg Kurma",
                "notes", "Served hot at 8:30 PM",
                "items", List.of(
                        Map.of("itemName", "Chapathi", "quantityOrPortion", "45 pcs", "notes", "Whole wheat"),
                        Map.of("itemName", "Veg Kurma", "quantityOrPortion", "12 liters", "notes", "Mild spice")));

        // Non-cook cannot edit today's food
        mockMvc.perform(put("/api/food/{date}", today)
                        .header("Authorization", "Bearer " + nonCookToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(foodPayload)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(
                        "Only an admin or a member assigned to cook on " + today + " can manage food items for this date"));

        // Member assigned to cook on tomorrow cannot edit today's food, and today's cook cannot edit tomorrow's food
        JsonNode day2CookAssignment = cookGenJson.get("createdAssignments").get(1);
        long day2OnlyCookId = -1;
        for (JsonNode cook : day2CookAssignment.get("cooks")) {
            long id = cook.get("member").get("id").asLong();
            if (id != cook1Id && id != cook2Id) {
                day2OnlyCookId = id;
                break;
            }
        }
        assertThat(day2OnlyCookId).isPositive();
        String day2CookToken = loginAndExtractToken(usernameForMemberId(day2OnlyCookId), "Pass12345!");
        LocalDate day2Date = today.plusDays(1);

        mockMvc.perform(put("/api/food/{date}", today)
                        .header("Authorization", "Bearer " + day2CookToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(foodPayload)))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/food/{date}", day2Date)
                        .header("Authorization", "Bearer " + cook1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(foodPayload)))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/food/{date}", day2Date)
                        .header("Authorization", "Bearer " + day2CookToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(foodPayload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mealInfo").value("Chapathi and Veg Kurma"));

        // Assigned cook cannot mark today's cooking complete before saving Daily Food details -> 409 Conflict
        mockMvc.perform(patch("/api/cooking-assignments/{id}/status", todayCookId)
                        .header("Authorization", "Bearer " + cook1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "COMPLETED"))))
                .andExpect(status().isConflict());

        // Mandatory fields check on Daily Food: blank mealInfo or blank quantity/portion rejected -> 400 Bad Request
        mockMvc.perform(put("/api/food/{date}", today)
                        .header("Authorization", "Bearer " + cook1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "mealInfo", "   ",
                                "items", List.of(Map.of("itemName", "Chapathi", "quantityOrPortion", "45 pcs"))))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/food/{date}", today)
                        .header("Authorization", "Bearer " + cook1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "mealInfo", "Chapathi & Kurma",
                                "items", List.of(Map.of("itemName", "Chapathi", "quantityOrPortion", ""))))))
                .andExpect(status().isBadRequest());

        // Assigned cook can edit today's food
        mockMvc.perform(put("/api/food/{date}", today)
                        .header("Authorization", "Bearer " + cook1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(foodPayload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mealInfo").value("Chapathi and Veg Kurma"))
                .andExpect(jsonPath("$.items.length()").value(2));

        mockMvc.perform(get("/api/food/today")
                        .header("Authorization", "Bearer " + nonCookToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mealInfo").value("Chapathi and Veg Kurma"));

        // Non-cook cannot mark today's cooking complete; assigned cook can
        mockMvc.perform(patch("/api/cooking-assignments/{id}/status", todayCookId)
                        .header("Authorization", "Bearer " + nonCookToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "COMPLETED", "notes", "Done"))))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/cooking-assignments/{id}/status", todayCookId)
                        .header("Authorization", "Bearer " + cook1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "COMPLETED", "notes", "Dinner served"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        // While today still has a pending cleaning duty, dashboard shows today's daily counts (1 pending, 1 completed)
        mockMvc.perform(get("/api/dashboard/summary")
                        .header("Authorization", "Bearer " + cook1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.showingTomorrow").value(false))
                .andExpect(jsonPath("$.activeDutyDate").value(today.toString()))
                .andExpect(jsonPath("$.pendingResponsibilitiesCount").value(1))
                .andExpect(jsonPath("$.completedResponsibilitiesCount").value(1))
                .andExpect(jsonPath("$.todayPendingCount").value(1))
                .andExpect(jsonPath("$.todayCompletedCount").value(1))
                .andExpect(jsonPath("$.upcomingCooking.length()").value(3));

        // Assigned cleaner can mark cleaning completed
        mockMvc.perform(patch("/api/cleaning-assignments/{id}/status", todayCleanId)
                        .header("Authorization", "Bearer " + cleanerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "COMPLETED", "notes", "Kitchen cleaned"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        // /my endpoints work for MEMBER and are forbidden for ADMIN
        mockMvc.perform(get("/api/cooking-assignments/my")
                        .header("Authorization", "Bearer " + cook1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").exists());

        mockMvc.perform(get("/api/cooking-assignments/my")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/cleaning-assignments/my")
                        .header("Authorization", "Bearer " + cleanerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").exists());

        // 4. Reassign slot 2 of tomorrow's cooking assignment to the remaining free active member
        JsonNode tomorrowCook = cookGenJson.get("createdAssignments").get(1);
        long tomorrowCookId = tomorrowCook.get("id").asLong();
        long tomorrowCleanerId = cleanGenJson.get("createdAssignments").get(1).get("member").get("id").asLong();
        Set<Long> tomorrowCookIds = new HashSet<>();
        tomorrowCookIds.add(tomorrowCook.get("cooks").get(0).get("member").get("id").asLong());
        tomorrowCookIds.add(tomorrowCook.get("cooks").get(1).get("member").get("id").asLong());
        long replacementCookId = List.of(m1.getId(), m2.getId(), m3.getId(), m4.getId()).stream()
                .filter(id -> !tomorrowCookIds.contains(id) && id != tomorrowCleanerId)
                .findFirst()
                .orElseThrow();

        mockMvc.perform(put("/api/cooking-assignments/{id}/reassign", tomorrowCookId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "slotOrder", 2,
                                "newMemberId", replacementCookId,
                                "reason", "Exam duty"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cooks[1].member.id").value(replacementCookId));

        // 5. Reminders dispatch (idempotent) + Notifications my & admin log filters
        mockMvc.perform(post("/api/notifications/reminders/dispatch")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("targetDate", tomorrow.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.targetDate").value(tomorrow.toString()))
                .andExpect(jsonPath("$.dispatchedCount").value(3));

        mockMvc.perform(post("/api/notifications/reminders/dispatch")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("targetDate", tomorrow.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dispatchedCount").value(0));

        MvcResult myNotifsResult = mockMvc.perform(get("/api/notifications/my")
                        .header("Authorization", "Bearer " + cook1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").isNumber())
                .andExpect(jsonPath("$.notifications[0].channel").value("IN_APP"))
                .andReturn();

        long firstNotifId = objectMapper.readTree(myNotifsResult.getResponse().getContentAsString())
                .get("notifications").get(0).get("id").asLong();

        // Another member cannot mark cook1's notification as read
        mockMvc.perform(patch("/api/notifications/{id}/read", firstNotifId)
                        .header("Authorization", "Bearer " + nonCookToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/notifications/{id}/read", firstNotifId)
                        .header("Authorization", "Bearer " + cook1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true));

        // Admin filters logs by channel & deliveryStatus, and also lists all logs without filters
        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").isNumber());

        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("channel", "SMS")
                        .param("deliveryStatus", "PROVIDER_NOT_CONFIGURED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].channel").value("SMS"))
                .andExpect(jsonPath("$[0].deliveryStatus").value("PROVIDER_NOT_CONFIGURED"));

        // 6. Dashboard summary: since today's duties are all completed, it advances to tomorrow's daily duties
        mockMvc.perform(get("/api/dashboard/summary")
                        .header("Authorization", "Bearer " + cook1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalActiveMembers").value(4))
                .andExpect(jsonPath("$.showingTomorrow").value(true))
                .andExpect(jsonPath("$.activeDutyDate").value(tomorrow.toString()))
                .andExpect(jsonPath("$.todayPendingCount").value(0))
                .andExpect(jsonPath("$.todayCompletedCount").value(2))
                .andExpect(jsonPath("$.completedResponsibilitiesCount").value(0))
                .andExpect(jsonPath("$.pendingResponsibilitiesCount").value(2))
                .andExpect(jsonPath("$.todayCooking.id").value(todayCookId))
                .andExpect(jsonPath("$.todayCleaning.id").value(todayCleanId))
                .andExpect(jsonPath("$.activeCooking.id").value(tomorrowCookId))
                .andExpect(jsonPath("$.todayFood.mealInfo").value("Chapathi and Veg Kurma"))
                .andExpect(jsonPath("$.upcomingCooking.length()").value(2))
                .andExpect(jsonPath("$.upcomingCleaning.length()").value(2))
                .andExpect(jsonPath("$.memberWorkload.length()").value(5));

        // 7. History endpoint restricts MEMBER to their own memberId
        MvcResult memberHistoryResult = mockMvc.perform(get("/api/history")
                        .header("Authorization", "Bearer " + cook1Token)
                        .param("memberId", String.valueOf(nonCookMemberId)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode memberHistory = objectMapper.readTree(memberHistoryResult.getResponse().getContentAsString());
        assertThat(memberHistory.size()).isGreaterThan(0);
        for (JsonNode entry : memberHistory) {
            assertThat(entry.get("member").get("id").asLong()).isEqualTo(cook1Id);
        }

        // Admin can query history with or without filters
        mockMvc.perform(get("/api/history")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").isNumber());

        mockMvc.perform(get("/api/history")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("type", "COOKING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").isNumber());
    }

    @Test
    void shouldRejectCleaningWithoutOverlapWhenOnlyTwoActiveMembersExistUnlessOverridden() throws Exception {
        // Deactivate m3 and m4 so only 2 active members remain
        m3.setStatus(MemberStatus.INACTIVE);
        m4.setStatus(MemberStatus.INACTIVE);
        memberRepository.saveAll(List.of(m3, m4));

        LocalDate target = LocalDate.now().plusDays(10);

        mockMvc.perform(post("/api/cooking-assignments/generate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "startDate", target.toString(),
                                "endDate", target.toString(),
                                "allowSameDayOverlap", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.createdCount").value(1));

        // Cleaning without overlap should fail with 409 Conflict
        mockMvc.perform(post("/api/cleaning-assignments/generate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "startDate", target.toString(),
                                "endDate", target.toString(),
                                "allowSameDayOverlap", false))))
                .andExpect(status().isConflict());

        // Cleaning with allowSameDayOverlap=true succeeds
        mockMvc.perform(post("/api/cleaning-assignments/generate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "startDate", target.toString(),
                                "endDate", target.toString(),
                                "allowSameDayOverlap", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.createdCount").value(1));
    }

    private Member createMemberWithLogin(
            String code,
            String name,
            String phone,
            LocalDate regDate,
            MemberStatus status,
            String username,
            Role memberRole) {
        Member member = new Member();
        member.setMemberCode(code);
        member.setFullName(name);
        member.setPhoneNumber(phone);
        member.setRegistrationDate(regDate);
        member.setStatus(status);
        member = memberRepository.save(member);

        if (username != null) {
            User user = new User();
            user.setUsername(username);
            user.setPasswordHash(passwordEncoder.encode("Pass12345!"));
            user.setRole(memberRole);
            user.setMember(member);
            user.setEnabled(status == MemberStatus.ACTIVE);
            userRepository.save(user);
        }
        return member;
    }

    private String usernameForMemberId(long memberId) {
        if (memberId == m1.getId()) return "arjun_w";
        if (memberId == m2.getId()) return "bala_w";
        if (memberId == m3.getId()) return "charan_w";
        if (memberId == m4.getId()) return "deepak_w";
        throw new IllegalArgumentException("Unknown member id: " + memberId);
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
