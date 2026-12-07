package com.anandham.foodmonitor.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.anandham.foodmonitor.entity.AssignmentHistory;
import com.anandham.foodmonitor.entity.AssignmentStatus;
import com.anandham.foodmonitor.entity.AssignmentType;
import com.anandham.foodmonitor.entity.CleaningAssignment;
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
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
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
class CleaningScheduleManagementIntegrationTest {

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

    @PersistenceContext
    private EntityManager entityManager;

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
    void shouldAutoGenerateTodayAndTomorrowMatchingActiveMemberCountAndRejectMember() throws Exception {
        List<Member> activeMembers = new ArrayList<>();
        for (int i = 1; i <= 5; i++) {
            activeMembers.add(createMember(
                    String.format("CLN-A%02d", i),
                    "Active Cleaner " + i,
                    "981100010" + i,
                    LocalDate.now().minusDays(20 - i),
                    MemberStatus.ACTIVE,
                    "cleaner_a" + i));
        }
        Member inactiveMember = createMember(
                "CLN-IN01",
                "Inactive Member",
                "9811000199",
                LocalDate.now().minusDays(30),
                MemberStatus.INACTIVE,
                "cleaner_inactive");

        String memberToken = loginAndExtractToken("cleaner_a1", "Pass12345!");

        // Member cannot access preview or generate endpoints
        mockMvc.perform(get("/api/cleaning-assignments/preview")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/cleaning-assignments/auto-generate")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "startOption", "TODAY",
                                "allowSameDayOverlap", false))))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/cleaning-assignments/generate")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "startDate", LocalDate.now().toString(),
                                "endDate", LocalDate.now().plusDays(4).toString(),
                                "allowSameDayOverlap", false))))
                .andExpect(status().isForbidden());

        // Preview shows active count = 5 (excluding inactive) and duration = 5 days
        LocalDate today = LocalDate.now();
        LocalDate tomorrow = today.plusDays(1);
        mockMvc.perform(get("/api/cleaning-assignments/preview")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeMemberCount").value(5))
                .andExpect(jsonPath("$.durationDays").value(5))
                .andExpect(jsonPath("$.todayDate").value(today.toString()))
                .andExpect(jsonPath("$.tomorrowDate").value(tomorrow.toString()));

        // Option A: Start TODAY -> 5 assignments starting today, 1 per active member, inactive excluded
        MvcResult todayResult = mockMvc.perform(post("/api/cleaning-assignments/auto-generate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "startOption", "TODAY",
                                "allowSameDayOverlap", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.createdCount").value(5))
                .andExpect(jsonPath("$.skippedCount").value(0))
                .andReturn();

        JsonNode todayJson = objectMapper.readTree(todayResult.getResponse().getContentAsString());
        JsonNode createdToday = todayJson.get("createdAssignments");
        assertThat(createdToday).hasSize(5);
        assertThat(createdToday.get(0).get("assignmentDate").asString()).isEqualTo(today.toString());
        assertThat(createdToday.get(4).get("assignmentDate").asString()).isEqualTo(today.plusDays(4).toString());

        Set<Long> assignedIds = new HashSet<>();
        for (JsonNode row : createdToday) {
            long memberId = row.get("member").get("id").asLong();
            assertThat(memberId).isNotEqualTo(inactiveMember.getId());
            assignedIds.add(memberId);
        }
        assertThat(assignedIds).containsExactlyInAnyOrderElementsOf(
                activeMembers.stream().map(Member::getId).toList());

        // Option B: Regenerate starting TOMORROW -> resets tomorrow+ pending and creates 5 starting tomorrow
        MvcResult tomorrowResult = mockMvc.perform(post("/api/cleaning-assignments/auto-generate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "startOption", "TOMORROW",
                                "allowSameDayOverlap", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.createdCount").value(5))
                .andReturn();

        JsonNode tomorrowJson = objectMapper.readTree(tomorrowResult.getResponse().getContentAsString());
        JsonNode createdTomorrow = tomorrowJson.get("createdAssignments");
        assertThat(createdTomorrow).hasSize(5);
        assertThat(createdTomorrow.get(0).get("assignmentDate").asString()).isEqualTo(tomorrow.toString());
        assertThat(createdTomorrow.get(4).get("assignmentDate").asString()).isEqualTo(tomorrow.plusDays(4).toString());
    }

    @Test
    void shouldPreserveCompletedAssignmentsKeepRotationFairAcrossRestartRegenerationAndLeaveCookingUntouched() throws Exception {
        List<Member> members = new ArrayList<>();
        for (int i = 1; i <= 6; i++) {
            members.add(createMember(
                    String.format("CLN-F%02d", i),
                    "Fair Cleaner " + i,
                    "982200010" + i,
                    LocalDate.now().minusDays(20 - i),
                    MemberStatus.ACTIVE,
                    "fair_clean_" + i));
        }

        LocalDate today = LocalDate.now();

        // Generate cooking schedule independently (Days today .. today+5)
        mockMvc.perform(post("/api/cooking-assignments/generate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "startDate", today.toString(),
                                "endDate", today.plusDays(5).toString(),
                                "allowSameDayOverlap", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.createdCount").value(6));

        long cookingCountBefore = cookingAssignmentRepository.count();
        long cookingCycleBefore = rotationStateRepository.findById(AssignmentType.COOKING)
                .orElseThrow().getCurrentCycle();

        // Generate cleaning schedule starting TODAY (6 days for 6 active members)
        MvcResult gen1 = mockMvc.perform(post("/api/cleaning-assignments/auto-generate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "startOption", "TODAY",
                                "allowSameDayOverlap", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.createdCount").value(6))
                .andReturn();

        JsonNode firstList = objectMapper.readTree(gen1.getResponse().getContentAsString()).get("createdAssignments");
        long day1Id = firstList.get(0).get("id").asLong();
        long day1MemberId = firstList.get(0).get("member").get("id").asLong();
        long day2Id = firstList.get(1).get("id").asLong();
        long day2MemberId = firstList.get(1).get("member").get("id").asLong();

        // Mark Day 1 and Day 2 completed (simulating completed work before regeneration + new member joining)
        mockMvc.perform(patch("/api/cleaning-assignments/{id}/status", day1Id)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "COMPLETED", "notes", "Cleaned"))))
                .andExpect(status().isOk());
        mockMvc.perform(patch("/api/cleaning-assignments/{id}/status", day2Id)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "COMPLETED", "notes", "Cleaned"))))
                .andExpect(status().isOk());

        // New 7th active member joins mid-cycle
        Member newestMember = createMember(
                "CLN-F07",
                "Newest Cleaner 7",
                "9822000107",
                LocalDate.now(),
                MemberStatus.ACTIVE,
                "fair_clean_7");

        // Clear JPA first-level cache to confirm DB persistence across session boundary
        entityManager.clear();

        // Regenerate starting TODAY with now 7 active members -> duration = 7 days (today .. today+6)
        MvcResult regen = mockMvc.perform(post("/api/cleaning-assignments/auto-generate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "startOption", "TODAY",
                                "allowSameDayOverlap", false))))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode regenJson = objectMapper.readTree(regen.getResponse().getContentAsString());
        // Day 1 and Day 2 were COMPLETED so skippedCount=2; Days 3..7 created=5
        assertThat(regenJson.get("skippedCount").asInt()).isEqualTo(2);
        assertThat(regenJson.get("createdCount").asInt()).isEqualTo(5);

        // Preserved completed assignments remain COMPLETED on Day 1 and Day 2 with exact same member IDs
        CleaningAssignment preservedDay1 = cleaningAssignmentRepository.findById(day1Id).orElseThrow();
        CleaningAssignment preservedDay2 = cleaningAssignmentRepository.findById(day2Id).orElseThrow();
        assertThat(preservedDay1.getStatus()).isEqualTo(AssignmentStatus.COMPLETED);
        assertThat(preservedDay1.getMember().getId()).isEqualTo(day1MemberId);
        assertThat(preservedDay2.getStatus()).isEqualTo(AssignmentStatus.COMPLETED);
        assertThat(preservedDay2.getMember().getId()).isEqualTo(day2MemberId);

        // Verify all 7 active members serve once in the cycle without Day 1 or Day 2 members repeating prematurely
        List<Long> activeInWindowMembers = new ArrayList<>();
        activeInWindowMembers.add(day1MemberId);
        activeInWindowMembers.add(day2MemberId);
        for (JsonNode row : regenJson.get("createdAssignments")) {
            activeInWindowMembers.add(row.get("member").get("id").asLong());
        }
        assertThat(activeInWindowMembers).hasSize(7);
        assertThat(new HashSet<>(activeInWindowMembers)).containsExactlyInAnyOrderElementsOf(
                List.of(
                        members.get(0).getId(),
                        members.get(1).getId(),
                        members.get(2).getId(),
                        members.get(3).getId(),
                        members.get(4).getId(),
                        members.get(5).getId(),
                        newestMember.getId()));

        // Verify no duplicate active assignments exist on any date
        List<CleaningAssignment> allActive = cleaningAssignmentRepository
                .findByStatusNotOrderByAssignmentDateAsc(AssignmentStatus.REMOVED);
        Set<LocalDate> activeDates = new HashSet<>();
        for (CleaningAssignment ca : allActive) {
            assertThat(activeDates.add(ca.getAssignmentDate())).isTrue();
        }

        // Verify cooking schedule and cooking rotation state remained untouched
        assertThat(cookingAssignmentRepository.count()).isEqualTo(cookingCountBefore);
        assertThat(rotationStateRepository.findById(AssignmentType.COOKING).orElseThrow().getCurrentCycle())
                .isEqualTo(cookingCycleBefore);
    }

    @Test
    void shouldAllowAdminToSoftRemovePendingAssignmentPreserveHistoryAndBlockMemberOrCompletedRemoval() throws Exception {
        Member m1 = createMember("CLN-R01", "Remove Target 1", "9833000101", LocalDate.now().minusDays(10), MemberStatus.ACTIVE, "rem_clean_1");
        Member m2 = createMember("CLN-R02", "Remove Target 2", "9833000102", LocalDate.now().minusDays(9), MemberStatus.ACTIVE, "rem_clean_2");
        Member m3 = createMember("CLN-R03", "Remove Target 3", "9833000103", LocalDate.now().minusDays(8), MemberStatus.ACTIVE, "rem_clean_3");
        String memberToken = loginAndExtractToken("rem_clean_1", "Pass12345!");

        MvcResult genRes = mockMvc.perform(post("/api/cleaning-assignments/auto-generate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "startOption", "TODAY",
                                "allowSameDayOverlap", false))))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode rows = objectMapper.readTree(genRes.getResponse().getContentAsString()).get("createdAssignments");
        long firstId = rows.get(0).get("id").asLong();
        long firstMemberId = rows.get(0).get("member").get("id").asLong();
        long secondId = rows.get(1).get("id").asLong();
        long secondMemberId = rows.get(1).get("member").get("id").asLong();
        long thirdMemberId = rows.get(2).get("member").get("id").asLong();

        // Ordinary member cannot remove an assignment
        mockMvc.perform(post("/api/cleaning-assignments/{id}/remove", firstId)
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "reason", "Not allowed",
                                "replacementMemberId", secondMemberId))))
                .andExpect(status().isForbidden());

        // Removing without replacementMemberId is rejected (400 Bad Request) so every day stays covered
        mockMvc.perform(post("/api/cleaning-assignments/{id}/remove", firstId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reason", "Missing replacement"))))
                .andExpect(status().isBadRequest());

        // Tomorrow (secondId) cannot be marked COMPLETED while Today (firstId) is still PENDING -> 409 Conflict
        mockMvc.perform(patch("/api/cleaning-assignments/{id}/status", secondId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "COMPLETED"))))
                .andExpect(status().isConflict());

        // Admin removes first PENDING assignment and reassigns Day 1 to thirdMemberId
        MvcResult replaceRes = mockMvc.perform(post("/api/cleaning-assignments/{id}/remove", firstId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "reason", "Unavailable today",
                                "replacementMemberId", thirdMemberId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.member.id").value(thirdMemberId))
                .andReturn();
        long replacementFirstId = objectMapper.readTree(replaceRes.getResponse().getContentAsString()).get("id").asLong();

        // Mark Day 1 replacement COMPLETED -> now COMPLETED assignment cannot be removed without reverting first
        mockMvc.perform(patch("/api/cleaning-assignments/{id}/status", replacementFirstId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "COMPLETED"))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/cleaning-assignments/{id}/remove", replacementFirstId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "reason", "Try remove completed",
                                "replacementMemberId", firstMemberId))))
                .andExpect(status().isConflict());

        // Now Day 2 (secondId) can be marked COMPLETED because Day 1 (Today) is completed
        mockMvc.perform(patch("/api/cleaning-assignments/{id}/status", secondId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "COMPLETED"))))
                .andExpect(status().isOk());

        // DB record firstId still exists as soft-removed, member remains ACTIVE, history records actor and reason
        CleaningAssignment removedEntity = cleaningAssignmentRepository.findById(firstId).orElseThrow();
        assertThat(removedEntity.getStatus()).isEqualTo(AssignmentStatus.REMOVED);
        assertThat(removedEntity.getRemovedAt()).isNotNull();
        assertThat(removedEntity.getRemovalReason()).isEqualTo("Unavailable today");
        assertThat(memberRepository.findById(m1.getId()).orElseThrow().getStatus()).isEqualTo(MemberStatus.ACTIVE);
        assertThat(memberRepository.countByStatus(MemberStatus.ACTIVE)).isEqualTo(3L);

        List<AssignmentHistory> history = assignmentHistoryRepository.findAll();
        assertThat(history).anyMatch(h ->
                h.getAssignmentType() == AssignmentType.CLEANING
                        && "REMOVED".equals(h.getAction())
                        && h.getDetails().contains("Unavailable today")
                        && h.getDetails().contains("testadmin"));

        // Active schedule API excludes REMOVED row (only shows active pending & completed shifts)
        MvcResult activeListResult = mockMvc.perform(get("/api/cleaning-assignments")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode listedRows = objectMapper.readTree(activeListResult.getResponse().getContentAsString());
        assertThat(listedRows).hasSize(3);
        for (JsonNode row : listedRows) {
            assertThat(row.get("id").asLong()).isNotEqualTo(firstId);
            assertThat(row.get("status").asString()).isNotEqualTo("REMOVED");
        }

        assertThat(m2.getStatus()).isEqualTo(MemberStatus.ACTIVE);
        assertThat(m3.getStatus()).isEqualTo(MemberStatus.ACTIVE);
    }

    @Test
    void shouldSerializeConcurrentCleaningScheduleGenerationRequestsSafely() throws Exception {
        for (int i = 1; i <= 5; i++) {
            createMember(
                    String.format("CLN-C%02d", i),
                    "Concurrent Cleaner " + i,
                    "984400010" + i,
                    LocalDate.now().minusDays(10 - i),
                    MemberStatus.ACTIVE,
                    "conc_clean_" + i);
        }

        int threads = 2;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();

        for (int t = 0; t < threads; t++) {
            Callable<Integer> task = () -> {
                ready.countDown();
                go.await();
                MvcResult res = mockMvc.perform(post("/api/cleaning-assignments/auto-generate")
                                .header("Authorization", "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                        "startOption", "TODAY",
                                        "allowSameDayOverlap", false))))
                        .andReturn();
                return res.getResponse().getStatus();
            };
            results.add(executor.submit(task));
        }

        ready.await();
        go.countDown();

        for (Future<Integer> future : results) {
            assertThat(future.get()).isEqualTo(200);
        }
        executor.shutdown();

        List<CleaningAssignment> active = cleaningAssignmentRepository
                .findByStatusNotOrderByAssignmentDateAsc(AssignmentStatus.REMOVED);
        assertThat(active).hasSize(5);
        Set<LocalDate> uniqueDates = new HashSet<>();
        for (CleaningAssignment ca : active) {
            assertThat(uniqueDates.add(ca.getAssignmentDate())).isTrue();
        }
    }

    @Test
    void shouldAutomaticallyAssignNextCycleWithoutAdminActionOnceAllCleaningTasksComplete() throws Exception {
        List<Member> members = new ArrayList<>();
        for (int i = 1; i <= 4; i++) {
            members.add(createMember(
                    String.format("CLN-AU%02d", i),
                    "Auto Cleaner " + i,
                    "985500010" + i,
                    LocalDate.now().minusDays(10 - i),
                    MemberStatus.ACTIVE,
                    "auto_clean_" + i));
        }

        // Admin clicks generate ONE time
        MvcResult firstCycleRes = mockMvc.perform(post("/api/cleaning-assignments/auto-generate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "startOption", "TODAY",
                                "allowSameDayOverlap", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.createdCount").value(4))
                .andReturn();

        JsonNode cycle1Rows = objectMapper.readTree(firstCycleRes.getResponse().getContentAsString())
                .get("createdAssignments");

        // Completing the first 3 tasks does NOT prematurely trigger next cycle while 1 pending remains
        for (int i = 0; i < 3; i++) {
            long assignmentId = cycle1Rows.get(i).get("id").asLong();
            long assignedMemberId = cycle1Rows.get(i).get("member").get("id").asLong();
            String cleanerUsername = "auto_clean_" + (members.stream()
                    .filter(m -> m.getId().equals(assignedMemberId))
                    .findFirst().orElseThrow()
                    .getMemberCode().substring(7));
            String cleanerToken = loginAndExtractToken(cleanerUsername, "Pass12345!");

            mockMvc.perform(patch("/api/cleaning-assignments/{id}/status", assignmentId)
                            .header("Authorization", "Bearer " + cleanerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("status", "COMPLETED"))))
                    .andExpect(status().isOk());

            assertThat(cleaningAssignmentRepository.countByStatus(AssignmentStatus.PENDING)).isEqualTo(3 - i);
        }

        // Completing the 4th and final task triggers automatic generation of the next 4-day cycle
        long lastAssignmentId = cycle1Rows.get(3).get("id").asLong();
        long lastMemberId = cycle1Rows.get(3).get("member").get("id").asLong();
        String lastUsername = "auto_clean_" + (members.stream()
                .filter(m -> m.getId().equals(lastMemberId))
                .findFirst().orElseThrow()
                .getMemberCode().substring(7));
        String lastToken = loginAndExtractToken(lastUsername, "Pass12345!");

        mockMvc.perform(patch("/api/cleaning-assignments/{id}/status", lastAssignmentId)
                        .header("Authorization", "Bearer " + lastToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "COMPLETED"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        // Next cycle of 4 pending duties starting day+4 .. day+7 is now automatically assigned
        List<CleaningAssignment> allActive = cleaningAssignmentRepository
                .findByStatusNotOrderByAssignmentDateAsc(AssignmentStatus.REMOVED);
        assertThat(allActive).hasSize(8);

        LocalDate today = LocalDate.now();
        List<CleaningAssignment> autoAssignedCycle2 = allActive.subList(4, 8);
        assertThat(autoAssignedCycle2.get(0).getAssignmentDate()).isEqualTo(today.plusDays(4));
        assertThat(autoAssignedCycle2.get(3).getAssignmentDate()).isEqualTo(today.plusDays(7));
        assertThat(autoAssignedCycle2).allMatch(a -> a.getStatus() == AssignmentStatus.PENDING);

        Set<Long> cycle2Members = new HashSet<>();
        for (CleaningAssignment a : autoAssignedCycle2) {
            cycle2Members.add(a.getMember().getId());
        }
        assertThat(cycle2Members).containsExactlyInAnyOrderElementsOf(
                members.stream().map(Member::getId).toList());
    }

    @Test
    void shouldRemoveMemberAndImmediatelyReassignThatDayToAnotherActiveMember() throws Exception {
        Member m1 = createMember("CLN-SW01", "Swap Out 1", "9866000101", LocalDate.now().minusDays(10), MemberStatus.ACTIVE, "swap_out_1");
        Member m2 = createMember("CLN-SW02", "Swap Target 2", "9866000102", LocalDate.now().minusDays(9), MemberStatus.ACTIVE, "swap_in_2");
        createMember("CLN-SW03", "Swap Keep 3", "9866000103", LocalDate.now().minusDays(8), MemberStatus.ACTIVE, "swap_keep_3");

        MvcResult genRes = mockMvc.perform(post("/api/cleaning-assignments/auto-generate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "startOption", "TODAY",
                                "allowSameDayOverlap", false))))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode rows = objectMapper.readTree(genRes.getResponse().getContentAsString()).get("createdAssignments");
        long day1Id = rows.get(0).get("id").asLong();
        String day1Date = rows.get(0).get("assignmentDate").asString();
        long originalMemberId = rows.get(0).get("member").get("id").asLong();
        long replacementId = originalMemberId == m1.getId() ? m2.getId() : m1.getId();
        String replacementOriginalDate = null;
        for (int i = 1; i < rows.size(); i++) {
            if (rows.get(i).get("member").get("id").asLong() == replacementId) {
                replacementOriginalDate = rows.get(i).get("assignmentDate").asString();
                break;
            }
        }
        assertThat(replacementOriginalDate).isNotNull();

        // Removing original member with replacementMemberId reassigns day1Date atomically and swaps counterpart day
        mockMvc.perform(post("/api/cleaning-assignments/{id}/remove", day1Id)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "reason", "Going home for family event",
                                "replacementMemberId", replacementId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignmentDate").value(day1Date))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.member.id").value(replacementId))
                .andExpect(jsonPath("$.replacementSummary").value(org.hamcrest.Matchers.containsString("Going home for family event")));

        // Original row stays soft-REMOVED in DB while active list has only the new replacement row for day1Date
        CleaningAssignment oldRow = cleaningAssignmentRepository.findById(day1Id).orElseThrow();
        assertThat(oldRow.getStatus()).isEqualTo(AssignmentStatus.REMOVED);
        assertThat(oldRow.getRemovalReason()).isEqualTo("Going home for family event");

        MvcResult listRes = mockMvc.perform(get("/api/cleaning-assignments")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode listed = objectMapper.readTree(listRes.getResponse().getContentAsString());
        assertThat(listed).hasSize(3);
        assertThat(listed.get(0).get("member").get("id").asLong()).isEqualTo(replacementId);
        assertThat(listed.get(0).get("replacementSummary").asString())
                .contains("Replaced")
                .contains("Swapped with")
                .contains("Going home for family event");

        JsonNode swappedDayRow = null;
        for (JsonNode row : listed) {
            if (replacementOriginalDate.equals(row.get("assignmentDate").asString())) {
                swappedDayRow = row;
                break;
            }
        }
        assertThat(swappedDayRow).isNotNull();
        assertThat(swappedDayRow.get("member").get("id").asLong()).isEqualTo(originalMemberId);
        assertThat(swappedDayRow.get("replacementSummary").asString())
                .contains("Swapped with")
                .contains("Going home for family event");

        List<AssignmentHistory> history = assignmentHistoryRepository.findAll();
        assertThat(history).anyMatch(h ->
                h.getAssignmentType() == AssignmentType.CLEANING
                        && "REMOVED".equals(h.getAction())
                        && h.getDetails().contains("Going home for family event"));
        assertThat(history).anyMatch(h ->
                h.getAssignmentType() == AssignmentType.CLEANING
                        && "REASSIGNED_TO".equals(h.getAction())
                        && h.getMember().getId().equals(replacementId));
        assertThat(history).anyMatch(h ->
                h.getAssignmentType() == AssignmentType.CLEANING
                        && "REASSIGNED_TO".equals(h.getAction())
                        && h.getMember().getId().equals(originalMemberId));
    }

    @Test
    void shouldBlockScheduleGenerationAndLaterCompletionWhenOverduePastDayIsIncompleteAndUpdateCycleOnPutReassign()
            throws Exception {
        Member m1 = createMember("CLN-OV01", "Overdue Cleaner 1", "9877000101", LocalDate.now().minusDays(10), MemberStatus.ACTIVE, "ov_clean_1");
        Member m2 = createMember("CLN-OV02", "Overdue Cleaner 2", "9877000102", LocalDate.now().minusDays(9), MemberStatus.ACTIVE, "ov_clean_2");
        Member m3 = createMember("CLN-OV03", "Overdue Cleaner 3", "9877000103", LocalDate.now().minusDays(8), MemberStatus.ACTIVE, "ov_clean_3");

        // Create an overdue pending cleaning duty on yesterday
        LocalDate yesterday = LocalDate.now().minusDays(1);
        MvcResult pastGen = mockMvc.perform(post("/api/cleaning-assignments/generate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "startDate", yesterday.toString(),
                                "endDate", yesterday.toString(),
                                "allowSameDayOverlap", false))))
                .andExpect(status().isOk())
                .andReturn();
        long yesterdayId = objectMapper.readTree(pastGen.getResponse().getContentAsString())
                .get("createdAssignments").get(0).get("id").asLong();

        // Generating a new schedule while yesterday is incomplete must be blocked (409 Conflict)
        mockMvc.perform(post("/api/cleaning-assignments/auto-generate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "startOption", "TODAY",
                                "allowSameDayOverlap", false))))
                .andExpect(status().isConflict());

        // Preview exposes overdue count and details
        mockMvc.perform(get("/api/cleaning-assignments/preview")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overduePendingCount").value(1))
                .andExpect(jsonPath("$.earliestOverdueDate").value(yesterday.toString()));

        // Reassign yesterday via PUT /{id}/reassign to m2 -> m2 takes yesterday's place with replacementSummary populated
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .put("/api/cleaning-assignments/{id}/reassign", yesterdayId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "newMemberId", m2.getId(),
                                "reason", "Late shift swap"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.member.id").value(m2.getId()))
                .andExpect(jsonPath("$.replacementSummary").value(org.hamcrest.Matchers.containsString("Late shift swap")));

        // Mark yesterday COMPLETED -> now completed duty cannot be reassigned (409 Conflict) and auto-generate succeeds
        mockMvc.perform(patch("/api/cleaning-assignments/{id}/status", yesterdayId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "COMPLETED"))))
                .andExpect(status().isOk());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .put("/api/cleaning-assignments/{id}/reassign", yesterdayId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "newMemberId", m3.getId(),
                                "reason", "Should reject"))))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/cleaning-assignments/auto-generate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "startOption", "TODAY",
                                "allowSameDayOverlap", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.createdCount").value(3));
        assertThat(m1.getId()).isNotNull();
    }

    @Test
    void shouldAutomaticallyAppendNewlyRegisteredActiveMemberAtEndOfCleaningScheduleAndUpdateRotation() throws Exception {
        for (int i = 1; i <= 3; i++) {
            createMember(
                    String.format("CLN-NW%02d", i),
                    "Existing Cleaner " + i,
                    "988800010" + i,
                    LocalDate.now().minusDays(10 - i),
                    MemberStatus.ACTIVE,
                    "nw_clean_" + i);
        }

        // Admin clicks generate once -> 3 assignments: today .. today+2
        mockMvc.perform(post("/api/cleaning-assignments/auto-generate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "startOption", "TODAY",
                                "allowSameDayOverlap", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.createdCount").value(3));

        // Admin registers a new 4th active member via /api/members WITHOUT clicking Generate again
        MvcResult createRes = mockMvc.perform(post("/api/members")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "memberCode", "CLN-NW04",
                                "fullName", "New Auto Cleaner 4",
                                "phoneNumber", "9888000104",
                                "username", "nw_clean_4",
                                "initialPassword", "Pass12345!"))))
                .andExpect(status().isCreated())
                .andReturn();
        long newMemberId = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asLong();

        // New member is automatically scheduled at the very end (today + 3) without admin clicking Generate
        LocalDate today = LocalDate.now();
        List<CleaningAssignment> active = cleaningAssignmentRepository
                .findByStatusNotOrderByAssignmentDateAsc(AssignmentStatus.REMOVED);
        assertThat(active).hasSize(4);
        assertThat(active.get(3).getAssignmentDate()).isEqualTo(today.plusDays(3));
        assertThat(active.get(3).getMember().getId()).isEqualTo(newMemberId);
        assertThat(active.get(3).getStatus()).isEqualTo(AssignmentStatus.PENDING);

        // When all 4 members finish their cleaning tasks, next cycle includes all 4 in fair rotation automatically
        for (CleaningAssignment ca : active) {
            mockMvc.perform(patch("/api/cleaning-assignments/{id}/status", ca.getId())
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("status", "COMPLETED"))))
                    .andExpect(status().isOk());
        }

        List<CleaningAssignment> afterCycle1 = cleaningAssignmentRepository
                .findByStatusNotOrderByAssignmentDateAsc(AssignmentStatus.REMOVED);
        assertThat(afterCycle1).hasSize(8);
        List<CleaningAssignment> cycle2 = afterCycle1.subList(4, 8);
        assertThat(cycle2.get(0).getAssignmentDate()).isEqualTo(today.plusDays(4));
        assertThat(cycle2.get(3).getAssignmentDate()).isEqualTo(today.plusDays(7));
        assertThat(cycle2.stream().map(a -> a.getMember().getId()).toList())
                .contains(newMemberId);
    }

    @Test
    void shouldExchangeDaysBetweenOriginalAndReplacementMemberWhenAdminReassignsCleaner() throws Exception {
        Member sudhakar = createMember("CLN-EX01", "Sudhakar", "9899000101", LocalDate.now().minusDays(10), MemberStatus.ACTIVE, "ex_sudhakar");
        Member thanis = createMember("CLN-EX02", "Thanis", "9899000102", LocalDate.now().minusDays(9), MemberStatus.ACTIVE, "ex_thanis");
        Member veera = createMember("CLN-EX03", "Veera", "9899000103", LocalDate.now().minusDays(8), MemberStatus.ACTIVE, "ex_veera");
        Member ajay = createMember("CLN-EX04", "Ajay", "9899000104", LocalDate.now().minusDays(7), MemberStatus.ACTIVE, "ex_ajay");

        // Admin generates 4-day cleaning schedule: Day 0=Sudhakar, Day 1=Thanis, Day 2=Veera, Day 3=Ajay
        MvcResult genRes = mockMvc.perform(post("/api/cleaning-assignments/auto-generate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "startOption", "TODAY",
                                "allowSameDayOverlap", false))))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode created = objectMapper.readTree(genRes.getResponse().getContentAsString()).get("createdAssignments");
        long day0Id = created.get(0).get("id").asLong();
        String day0Date = created.get(0).get("assignmentDate").asString();
        String day2Date = created.get(2).get("assignmentDate").asString();
        assertThat(created.get(0).get("member").get("id").asLong()).isEqualTo(sudhakar.getId());
        assertThat(created.get(2).get("member").get("id").asLong()).isEqualTo(veera.getId());

        // Sudhakar is sick on Day 0 -> Admin reassigns Day 0 with Veera -> Veera takes Day 0 AND Sudhakar moves to Day 2
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .put("/api/cleaning-assignments/{id}/reassign", day0Id)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "newMemberId", veera.getId(),
                                "reason", "Sudhakar is sick"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignmentDate").value(day0Date))
                .andExpect(jsonPath("$.member.id").value(veera.getId()))
                .andExpect(jsonPath("$.replacementSummary").value(org.hamcrest.Matchers.containsString("Swapped with Sudhakar")));

        // Verify schedule now shows Veera on Day 0, Thanis on Day 1, Sudhakar on Day 2, Ajay on Day 3
        MvcResult listRes = mockMvc.perform(get("/api/cleaning-assignments")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode listed = objectMapper.readTree(listRes.getResponse().getContentAsString());
        assertThat(listed).hasSize(4);
        assertThat(listed.get(0).get("member").get("id").asLong()).isEqualTo(veera.getId());
        assertThat(listed.get(1).get("member").get("id").asLong()).isEqualTo(thanis.getId());
        assertThat(listed.get(2).get("assignmentDate").asString()).isEqualTo(day2Date);
        assertThat(listed.get(2).get("member").get("id").asLong()).isEqualTo(sudhakar.getId());
        assertThat(listed.get(2).get("replacementSummary").asString())
                .contains("Swapped with Veera")
                .contains("Sudhakar is sick");
        assertThat(listed.get(3).get("member").get("id").asLong()).isEqualTo(ajay.getId());
    }

    @Test
    void shouldClearPriorReplacementSummaryAfterFreshScheduleRegeneration() throws Exception {
        Member m1 = createMember("CLN-RG01", "Regen Cleaner 1", "9899000101", LocalDate.now().minusDays(4), MemberStatus.ACTIVE, "rg_clean_1");
        Member m2 = createMember("CLN-RG02", "Regen Cleaner 2", "9899000102", LocalDate.now().minusDays(3), MemberStatus.ACTIVE, "rg_clean_2");
        createMember("CLN-RG03", "Regen Cleaner 3", "9899000103", LocalDate.now().minusDays(2), MemberStatus.ACTIVE, "rg_clean_3");

        MvcResult genRes = mockMvc.perform(post("/api/cleaning-assignments/auto-generate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "startOption", "TODAY",
                                "allowSameDayOverlap", false))))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode created = objectMapper.readTree(genRes.getResponse().getContentAsString()).get("createdAssignments");
        long day0Id = created.get(0).get("id").asLong();
        long originalId = created.get(0).get("member").get("id").asLong();
        long replacementId = originalId == m1.getId() ? m2.getId() : m1.getId();

        // Remove/replace Day 0 once -> replacementSummary shows Replaced ...: fever
        mockMvc.perform(post("/api/cleaning-assignments/{id}/remove", day0Id)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "reason", "fever",
                                "replacementMemberId", replacementId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.replacementSummary").value(org.hamcrest.Matchers.containsString("fever")));

        // Admin clicks Regenerate Schedule starting TODAY -> fresh rows must NOT inherit the old "Replaced ... fever" label
        mockMvc.perform(post("/api/cleaning-assignments/auto-generate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "startOption", "TODAY",
                                "allowSameDayOverlap", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.createdCount").value(3));

        MvcResult freshListRes = mockMvc.perform(get("/api/cleaning-assignments")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode freshRows = objectMapper.readTree(freshListRes.getResponse().getContentAsString());
        assertThat(freshRows).hasSize(3);
        for (JsonNode row : freshRows) {
            assertThat(row.get("replacementSummary").isNull()).isTrue();
            assertThat(row.get("notes").isNull()).isTrue();
        }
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
