package com.anandham.foodmonitor.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.anandham.foodmonitor.entity.AssignmentStatus;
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
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RotationAndCompletionIntegrationTest {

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

    private Role memberRole;
    private String adminToken;

    @BeforeEach
    void setUp() throws Exception {
        cleanTestData();
        memberRole = roleRepository.findByName(RoleName.MEMBER)
                .orElseGet(() -> roleRepository.save(new Role(RoleName.MEMBER)));
        adminToken = loginAndExtractToken("testadmin", "TestAdminPassword123!");
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        cleanTestData();
    }

    @Test
    void shouldRunTenMemberRoundRobinPersistStateHandleNewAndInactiveMembersAndKeepCleaningIndependent() throws Exception {
        List<Member> members = new ArrayList<>();
        for (int i = 1; i <= 10; i++) {
            members.add(createMember(
                    String.format("ANF-R%02d", i),
                    "Member " + i,
                    String.format("98765900%02d", i),
                    LocalDate.of(2026, 1, i),
                    MemberStatus.ACTIVE,
                    "member_r" + i));
        }

        // Generate Days 1..3 (M1+M2, M3+M4, M5+M6)
        LocalDate day1 = LocalDate.of(2027, 1, 1);
        JsonNode batch1 = generateCooking(day1, day1.plusDays(2));
        assertThat(batch1.get("createdCount").asInt()).isEqualTo(3);

        // Simulate persisted state surviving restart by generating Days 4..6 in a fresh request
        JsonNode batch2 = generateCooking(day1.plusDays(3), day1.plusDays(5));
        assertThat(batch2.get("createdCount").asInt()).isEqualTo(3);

        List<JsonNode> allSixDays = new ArrayList<>();
        batch1.get("createdAssignments").forEach(allSixDays::add);
        batch2.get("createdAssignments").forEach(allSixDays::add);

        // Days 1..5 must assign 2 distinct members/day and cover all 10 members once before Day 6 starts Cycle 2
        Set<Long> cycle1Seen = new HashSet<>();
        for (int d = 0; d < 5; d++) {
            JsonNode day = allSixDays.get(d);
            assertThat(day.get("cooks").size()).isEqualTo(2);
            long c1 = day.get("cooks").get(0).get("member").get("id").asLong();
            long c2 = day.get("cooks").get(1).get("member").get("id").asLong();
            assertThat(c1).isNotEqualTo(c2);
            assertThat(c1).isEqualTo(members.get(d * 2).getId());
            assertThat(c2).isEqualTo(members.get(d * 2 + 1).getId());
            assertThat(cycle1Seen.add(c1)).isTrue();
            assertThat(cycle1Seen.add(c2)).isTrue();
        }
        assertThat(cycle1Seen).hasSize(10);

        // Day 6 begins Cycle 2 with Member 1 & Member 2
        JsonNode day6 = allSixDays.get(5);
        assertThat(day6.get("cooks").get(0).get("member").get("id").asLong()).isEqualTo(members.get(0).getId());
        assertThat(day6.get("cooks").get(1).get("member").get("id").asLong()).isEqualTo(members.get(1).getId());

        // Deactivate Member 3 and add a new Member 11 mid-Cycle 2
        mockMvc.perform(patch("/api/members/{id}/deactivate", members.get(2).getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        Member member11 = createMember(
                "ANF-R11", "Member 11", "9876590011", LocalDate.of(2026, 2, 1), MemberStatus.ACTIVE, "member_r11");

        // Generate Days 7..11 (5 days -> 10 slots cover remaining active M4..M10 + M11 = 8 members + start of Cycle 3)
        JsonNode batch3 = generateCooking(day1.plusDays(6), day1.plusDays(10));
        Set<Long> cycle2FromDay7 = new HashSet<>();
        for (int d = 0; d < 4; d++) {
            JsonNode day = batch3.get("createdAssignments").get(d);
            long c1 = day.get("cooks").get(0).get("member").get("id").asLong();
            long c2 = day.get("cooks").get(1).get("member").get("id").asLong();
            assertThat(c1).isNotEqualTo(members.get(2).getId());
            assertThat(c2).isNotEqualTo(members.get(2).getId());
            assertThat(cycle2FromDay7.add(c1)).isTrue();
            assertThat(cycle2FromDay7.add(c2)).isTrue();
        }
        // M4..M10 + M11 (8 active unserved in Cycle 2) must all appear once without repeating or including inactive M3
        assertThat(cycle2FromDay7).contains(member11.getId());
        assertThat(cycle2FromDay7).doesNotContain(members.get(2).getId());

        // Cleaning rotation operates independently of cooking rotation
        JsonNode cleanBatch = generateCleaning(day1, day1.plusDays(4));
        assertThat(cleanBatch.get("createdCount").asInt()).isEqualTo(5);
        Set<Long> cleanedMembers = new HashSet<>();
        for (int d = 0; d < 5; d++) {
            JsonNode cleanDay = cleanBatch.get("createdAssignments").get(d);
            long cleanerId = cleanDay.get("member").get("id").asLong();
            assertThat(cleanerId).isNotEqualTo(members.get(2).getId());
            assertThat(cleanedMembers.add(cleanerId)).isTrue();
        }
        assertThat(cleanedMembers).hasSize(5);
    }

    @Test
    void shouldPreserveCycleFairnessWhenAdminReplacesMemberAndRestrictMemberReassignment() throws Exception {
        List<Member> members = new ArrayList<>();
        for (int i = 1; i <= 6; i++) {
            members.add(createMember(
                    "ANF-P0" + i,
                    "Person " + i,
                    "987658000" + i,
                    LocalDate.of(2026, 1, i),
                    MemberStatus.ACTIVE,
                    "person_" + i));
        }

        LocalDate start = LocalDate.of(2027, 2, 1);
        JsonNode firstTwoDays = generateCooking(start, start.plusDays(1));
        long day1Id = firstTwoDays.get("createdAssignments").get(0).get("id").asLong();

        // Ordinary member cannot reassign cooking or cleaning
        String person1Token = loginAndExtractToken("person_1", "Pass12345!");
        mockMvc.perform(put("/api/cooking-assignments/{id}/reassign", day1Id)
                        .header("Authorization", "Bearer " + person1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "slotOrder", 1,
                                "newMemberId", members.get(5).getId(),
                                "reason", "Unauthorized attempt"))))
                .andExpect(status().isForbidden());

        // Admin replaces Person 1 on Day 1 with Person 6, with mandatory reason
        mockMvc.perform(put("/api/cooking-assignments/{id}/reassign", day1Id)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "slotOrder", 1,
                                "newMemberId", members.get(5).getId(),
                                "reason", "Medical leave"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cooks[0].member.id").value(members.get(5).getId()));

        // Day 3 should still pick Person 5 & Person 6 (preserving Cycle 1 rotation state despite Day 1 admin swap)
        JsonNode day3 = generateCooking(start.plusDays(2), start.plusDays(2));
        JsonNode day3Assignment = day3.get("createdAssignments").get(0);
        assertThat(day3Assignment.get("cooks").get(0).get("member").get("id").asLong()).isEqualTo(members.get(4).getId());
        assertThat(day3Assignment.get("cooks").get(1).get("member").get("id").asLong()).isEqualTo(members.get(5).getId());

        // Audit history recorded replacement with admin username and reason
        MvcResult historyRes = mockMvc.perform(get("/api/history")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("type", "COOKING"))
                .andExpect(status().isOk())
                .andReturn();
        String historyBody = historyRes.getResponse().getContentAsString();
        assertThat(historyBody).contains("REASSIGNED_FROM");
        assertThat(historyBody).contains("REASSIGNED_TO");
        assertThat(historyBody).contains("Medical leave");
        assertThat(historyBody).contains("testadmin");
    }

    @Test
    void shouldEnforceCookingAndCleaningCompletionPermissionsAndAdminReversalAudit() throws Exception {
        Member m1 = createMember("ANF-C01", "Cook One", "9876570001", LocalDate.of(2026, 1, 1), MemberStatus.ACTIVE, "cook_one");
        Member m2 = createMember("ANF-C02", "Cook Two", "9876570002", LocalDate.of(2026, 1, 2), MemberStatus.ACTIVE, "cook_two");
        Member m3 = createMember("ANF-C03", "Cleaner One", "9876570003", LocalDate.of(2026, 1, 3), MemberStatus.ACTIVE, "cleaner_one");
        Member m4 = createMember("ANF-C04", "Outsider", "9876570004", LocalDate.of(2026, 1, 4), MemberStatus.ACTIVE, "outsider");

        LocalDate targetDate = LocalDate.of(2027, 3, 1);
        JsonNode cookRes = generateCooking(targetDate, targetDate);
        long cookingId = cookRes.get("createdAssignments").get(0).get("id").asLong();
        assertThat(cookRes.get("createdAssignments").get(0).get("cooks").get(0).get("member").get("id").asLong())
                .isEqualTo(m1.getId());
        assertThat(cookRes.get("createdAssignments").get(0).get("cooks").get(1).get("member").get("id").asLong())
                .isEqualTo(m2.getId());

        JsonNode cleanRes = generateCleaning(targetDate, targetDate);
        long cleaningId = cleanRes.get("createdAssignments").get(0).get("id").asLong();
        assertThat(cleanRes.get("createdAssignments").get(0).get("member").get("id").asLong())
                .isEqualTo(m3.getId());

        String cook1Token = loginAndExtractToken("cook_one", "Pass12345!");
        String cook2Token = loginAndExtractToken("cook_two", "Pass12345!");
        String cleanerToken = loginAndExtractToken("cleaner_one", "Pass12345!");
        String outsiderToken = loginAndExtractToken("outsider", "Pass12345!");

        // Unrelated member cannot complete cooking or cleaning
        mockMvc.perform(patch("/api/cooking-assignments/{id}/status", cookingId)
                        .header("Authorization", "Bearer " + outsiderToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "COMPLETED"))))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/cleaning-assignments/{id}/status", cleaningId)
                        .header("Authorization", "Bearer " + outsiderToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "COMPLETED"))))
                .andExpect(status().isForbidden());

        // Assigned cook 1 cannot mark cooking COMPLETED before saving Daily Food details -> 409 Conflict
        mockMvc.perform(patch("/api/cooking-assignments/{id}/status", cookingId)
                        .header("Authorization", "Bearer " + cook1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "COMPLETED"))))
                .andExpect(status().isConflict());

        // After cook 1 fills mandatory Daily Food details, cook 1 can mark cooking COMPLETED -> 200
        saveFoodForDate(cook1Token, targetDate);

        mockMvc.perform(patch("/api/cooking-assignments/{id}/status", cookingId)
                        .header("Authorization", "Bearer " + cook1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "COMPLETED", "notes", "Ready"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        // Duplicate completion by partner cook 2 -> 409 Conflict
        mockMvc.perform(patch("/api/cooking-assignments/{id}/status", cookingId)
                        .header("Authorization", "Bearer " + cook2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "COMPLETED"))))
                .andExpect(status().isConflict());

        // Ordinary assigned cook cannot reverse completed task -> 403 Forbidden
        mockMvc.perform(patch("/api/cooking-assignments/{id}/status", cookingId)
                        .header("Authorization", "Bearer " + cook1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "PENDING"))))
                .andExpect(status().isForbidden());

        // Assigned cleaner marks cleaning COMPLETED -> 200, cannot duplicate or reverse
        mockMvc.perform(patch("/api/cleaning-assignments/{id}/status", cleaningId)
                        .header("Authorization", "Bearer " + cleanerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "COMPLETED"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        mockMvc.perform(patch("/api/cleaning-assignments/{id}/status", cleaningId)
                        .header("Authorization", "Bearer " + cleanerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "PENDING"))))
                .andExpect(status().isForbidden());

        // Admin can reverse both completed tasks and audit history logs REVERTED with admin identity
        mockMvc.perform(patch("/api/cooking-assignments/{id}/status", cookingId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "PENDING", "notes", "Marked early"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"));

        mockMvc.perform(patch("/api/cleaning-assignments/{id}/status", cleaningId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "PENDING", "notes", "Needs recheck"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"));

        MvcResult historyRes = mockMvc.perform(get("/api/history")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        String historyBody = historyRes.getResponse().getContentAsString();
        assertThat(historyBody).contains("REVERTED");
        assertThat(historyBody).contains("Marked early");
        assertThat(historyBody).contains("Needs recheck");
        assertThat(m4.getId()).isNotNull();
    }

    @Test
    void shouldHandleConcurrentCompletionAndReplacementRequestsSafelyWithoutDuplicates() throws Exception {
        createMember("ANF-X01", "Alpha", "9876560001", LocalDate.of(2026, 1, 1), MemberStatus.ACTIVE, "alpha_x");
        createMember("ANF-X02", "Beta", "9876560002", LocalDate.of(2026, 1, 2), MemberStatus.ACTIVE, "beta_x");
        Member gamma = createMember("ANF-X03", "Gamma", "9876560003", LocalDate.of(2026, 1, 3), MemberStatus.ACTIVE, "gamma_x");

        LocalDate target = LocalDate.of(2027, 4, 1);
        JsonNode cookRes = generateCooking(target, target);
        long cookingId = cookRes.get("createdAssignments").get(0).get("id").asLong();

        String alphaToken = loginAndExtractToken("alpha_x", "Pass12345!");
        String betaToken = loginAndExtractToken("beta_x", "Pass12345!");
        saveFoodForDate(alphaToken, target);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);

        try {
            Callable<Integer> completeAsAlpha = () -> sendCompleteRequest(alphaToken, cookingId, ready, start);
            Callable<Integer> completeAsBeta = () -> sendCompleteRequest(betaToken, cookingId, ready, start);

            Future<Integer> f1 = pool.submit(completeAsAlpha);
            Future<Integer> f2 = pool.submit(completeAsBeta);

            ready.await();
            start.countDown();

            List<Integer> statuses = List.of(f1.get(), f2.get());
            assertThat(statuses).containsExactlyInAnyOrder(200, 409);

            // Concurrent admin replacement + admin status override also serialize cleanly
            CountDownLatch ready2 = new CountDownLatch(2);
            CountDownLatch start2 = new CountDownLatch(1);
            Future<Integer> r1 = pool.submit(() -> {
                ready2.countDown();
                start2.await();
                return mockMvc.perform(put("/api/cooking-assignments/{id}/reassign", cookingId)
                                .header("Authorization", "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                        "slotOrder", 1,
                                        "newMemberId", gamma.getId(),
                                        "reason", "Concurrent swap"))))
                        .andReturn().getResponse().getStatus();
            });
            Future<Integer> r2 = pool.submit(() -> {
                ready2.countDown();
                start2.await();
                return mockMvc.perform(patch("/api/cooking-assignments/{id}/status", cookingId)
                                .header("Authorization", "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                        "status", "PENDING",
                                        "notes", "Concurrent revert"))))
                        .andReturn().getResponse().getStatus();
            });
            ready2.await();
            start2.countDown();
            assertThat(List.of(r1.get(), r2.get())).containsExactly(200, 200);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void shouldAllowAdminToManuallyAssignAndEditOneToThreeCooksAcrossDatesAndEnforceRules() throws Exception {
        Member cookA = createMember("MAN-01", "Manual Cook A", "9799000101", LocalDate.now().minusDays(10), MemberStatus.ACTIVE, "man_cook_a");
        Member cookB = createMember("MAN-02", "Manual Cook B", "9799000102", LocalDate.now().minusDays(9), MemberStatus.ACTIVE, "man_cook_b");
        Member cookC = createMember("MAN-03", "Manual Cook C", "9799000103", LocalDate.now().minusDays(8), MemberStatus.ACTIVE, "man_cook_c");
        Member cleanerD = createMember("MAN-04", "Manual Cleaner D", "9799000104", LocalDate.now().minusDays(7), MemberStatus.ACTIVE, "man_clean_d");
        String memberToken = loginAndExtractToken("man_cook_a", "Pass12345!");

        LocalDate today = LocalDate.now();
        LocalDate tomorrow = today.plusDays(1);

        // Assign cleanerD on today via cleaning auto-generate / single-day range
        generateCleaning(today, today);
        long cleanerTodayId = cleaningAssignmentRepository.findByAssignmentDate(today).orElseThrow().getMember().getId();
        List<Member> nonCleaners = List.of(cookA, cookB, cookC, cleanerD).stream()
                .filter(m -> !m.getId().equals(cleanerTodayId))
                .toList();
        Member m1 = nonCleaners.get(0);
        Member m2 = nonCleaners.get(1);
        Member m3 = nonCleaners.get(2);

        // Member role cannot call manual assign
        mockMvc.perform(post("/api/cooking-assignments/manual")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "assignmentDate", today.toString(),
                                "memberIds", List.of(m1.getId(), m2.getId()),
                                "allowSameDayOverlap", false))))
                .andExpect(status().isForbidden());

        // Duplicate cooks on same date -> 400 Bad Request
        mockMvc.perform(post("/api/cooking-assignments/manual")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "assignmentDate", today.toString(),
                                "memberIds", List.of(m1.getId(), m1.getId()),
                                "allowSameDayOverlap", false))))
                .andExpect(status().isBadRequest());

        // Selecting today's active cleaner without allowSameDayOverlap -> 409 Conflict
        mockMvc.perform(post("/api/cooking-assignments/manual")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "assignmentDate", today.toString(),
                                "memberIds", List.of(cleanerTodayId, m1.getId()),
                                "allowSameDayOverlap", false))))
                .andExpect(status().isConflict());

        // Admin manually assigns 2 cooks for today
        MvcResult createRes = mockMvc.perform(post("/api/cooking-assignments/manual")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "assignmentDate", today.toString(),
                                "memberIds", List.of(m1.getId(), m2.getId()),
                                "allowSameDayOverlap", false,
                                "notes", "Night menu shift"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignmentDate").value(today.toString()))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.cooks.length()").value(2))
                .andExpect(jsonPath("$.cooks[0].member.id").value(m1.getId()))
                .andExpect(jsonPath("$.cooks[1].member.id").value(m2.getId()))
                .andReturn();
        long todayCookingId = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asLong();

        // Admin manually updates today's pending assignment to 3 cooks (m1, m3, m2)
        mockMvc.perform(post("/api/cooking-assignments/manual")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "assignmentDate", today.toString(),
                                "memberIds", List.of(m1.getId(), m3.getId(), m2.getId()),
                                "allowSameDayOverlap", false,
                                "notes", "Festival special with 3 cooks"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cooks.length()").value(3))
                .andExpect(jsonPath("$.cooks[2].slotOrder").value(3))
                .andExpect(jsonPath("$.cooks[2].member.id").value(m2.getId()));

        // Reassign slot 3 specifically to cleanerTodayId -> succeeds cleanly
        mockMvc.perform(put("/api/cooking-assignments/{id}/reassign", todayCookingId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "slotOrder", 3,
                                "newMemberId", cleanerTodayId,
                                "reason", "Helping with extra dishes"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cooks[2].member.id").value(cleanerTodayId));

        // Assigning only 1 cook -> 400 Bad Request (2 cooks mandatory, 3rd optional)
        mockMvc.perform(post("/api/cooking-assignments/manual")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "assignmentDate", tomorrow.toString(),
                                "memberIds", List.of(m1.getId()),
                                "allowSameDayOverlap", true))))
                .andExpect(status().isBadRequest());

        // Bulk save across tomorrow and day+2 (2 cooks and 3 cooks)
        mockMvc.perform(post("/api/cooking-assignments/manual-bulk")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "entries", List.of(
                                        Map.of("assignmentDate", tomorrow.toString(),
                                                "memberIds", List.of(m1.getId(), m2.getId()),
                                                "allowSameDayOverlap", true),
                                        Map.of("assignmentDate", today.plusDays(2).toString(),
                                                "memberIds", List.of(m1.getId(), m2.getId(), m3.getId()),
                                                "allowSameDayOverlap", true))))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].cooks.length()").value(2))
                .andExpect(jsonPath("$[1].cooks.length()").value(3));

        // Mark today COMPLETED -> further manual edits on today are rejected (409 Conflict)
        mockMvc.perform(patch("/api/cooking-assignments/{id}/status", todayCookingId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "COMPLETED"))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/cooking-assignments/manual")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "assignmentDate", today.toString(),
                                "memberIds", List.of(m1.getId(), m2.getId()),
                                "allowSameDayOverlap", true))))
                .andExpect(status().isConflict());
    }

    @Test
    void shouldAutomaticallyAssignNextCookingCycleOnceAllAssignedCookingDutiesComplete() throws Exception {
        Member m1 = createMember("CK-AU01", "Auto Cook 1", "9711000101", LocalDate.now().minusDays(4), MemberStatus.ACTIVE, "ck_auto_1");
        Member m2 = createMember("CK-AU02", "Auto Cook 2", "9711000102", LocalDate.now().minusDays(3), MemberStatus.ACTIVE, "ck_auto_2");
        Member m3 = createMember("CK-AU03", "Auto Cook 3", "9711000103", LocalDate.now().minusDays(2), MemberStatus.ACTIVE, "ck_auto_3");
        Member m4 = createMember("CK-AU04", "Auto Cook 4", "9711000104", LocalDate.now().minusDays(1), MemberStatus.ACTIVE, "ck_auto_4");

        LocalDate today = LocalDate.now();
        MvcResult bulkRes = mockMvc.perform(post("/api/cooking-assignments/manual-bulk")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "entries", List.of(
                                        Map.of("assignmentDate", today.toString(),
                                                "memberIds", List.of(m1.getId(), m2.getId()),
                                                "allowSameDayOverlap", true),
                                        Map.of("assignmentDate", today.plusDays(1).toString(),
                                                "memberIds", List.of(m3.getId(), m4.getId()),
                                                "allowSameDayOverlap", true))))))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode created = objectMapper.readTree(bulkRes.getResponse().getContentAsString());
        long day1Id = created.get(0).get("id").asLong();
        long day2Id = created.get(1).get("id").asLong();

        // Completing Day 1 alone must NOT auto-generate Cycle 2 yet while Day 2 is still PENDING
        String cook1Token = loginAndExtractToken("ck_auto_1", "Pass12345!");
        saveFoodForDate(cook1Token, today);
        mockMvc.perform(patch("/api/cooking-assignments/{id}/status", day1Id)
                        .header("Authorization", "Bearer " + cook1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "COMPLETED"))))
                .andExpect(status().isOk());
        assertThat(cookingAssignmentRepository.count()).isEqualTo(2L);

        // Completing Day 2 (final pending duty) automatically generates next 2-day round-robin cooking cycle
        String cook3Token = loginAndExtractToken("ck_auto_3", "Pass12345!");
        saveFoodForDate(cook3Token, today.plusDays(1));
        mockMvc.perform(patch("/api/cooking-assignments/{id}/status", day2Id)
                        .header("Authorization", "Bearer " + cook3Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "COMPLETED"))))
                .andExpect(status().isOk());

        var allRows = cookingAssignmentRepository.findAllByOrderByAssignmentDateAsc();
        assertThat(allRows).hasSize(4);
        assertThat(allRows.get(2).getAssignmentDate()).isEqualTo(today.plusDays(2));
        assertThat(allRows.get(2).getStatus()).isEqualTo(AssignmentStatus.PENDING);
        assertThat(allRows.get(3).getAssignmentDate()).isEqualTo(today.plusDays(3));
        assertThat(allRows.get(3).getStatus()).isEqualTo(AssignmentStatus.PENDING);

        Set<Long> cycle2Members = new HashSet<>();
        allRows.get(2).getMembers().forEach(s -> cycle2Members.add(s.getMember().getId()));
        allRows.get(3).getMembers().forEach(s -> cycle2Members.add(s.getMember().getId()));
        assertThat(cycle2Members).containsExactlyInAnyOrder(m1.getId(), m2.getId(), m3.getId(), m4.getId());
    }

    private void saveFoodForDate(String token, LocalDate date) throws Exception {
        mockMvc.perform(put("/api/food/{date}", date)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "mealInfo", "Idli & Sambar",
                                "items", List.of(Map.of("itemName", "Idli", "quantityOrPortion", "60 pcs"))))))
                .andExpect(status().isOk());
    }

    private int sendCompleteRequest(String token, long cookingId, CountDownLatch ready, CountDownLatch start)
            throws Exception {
        ready.countDown();
        start.await();
        return mockMvc.perform(patch("/api/cooking-assignments/{id}/status", cookingId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "status", "COMPLETED",
                                "notes", "Concurrent completion"))))
                .andReturn()
                .getResponse()
                .getStatus();
    }

    private JsonNode generateCooking(LocalDate start, LocalDate end) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/cooking-assignments/generate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "startDate", start.toString(),
                                "endDate", end.toString(),
                                "allowSameDayOverlap", false))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private JsonNode generateCleaning(LocalDate start, LocalDate end) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/cleaning-assignments/generate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "startDate", start.toString(),
                                "endDate", end.toString(),
                                "allowSameDayOverlap", false))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private Member createMember(
            String code,
            String name,
            String phone,
            LocalDate regDate,
            MemberStatus status,
            String username) {
        Member member = new Member();
        member.setMemberCode(code);
        member.setFullName(name);
        member.setPhoneNumber(phone);
        member.setRegistrationDate(regDate);
        member.setStatus(status);
        member = memberRepository.save(member);

        User user = new User();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode("Pass12345!"));
        user.setRole(memberRole);
        user.setMember(member);
        user.setEnabled(status == MemberStatus.ACTIVE);
        userRepository.save(user);
        return member;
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
