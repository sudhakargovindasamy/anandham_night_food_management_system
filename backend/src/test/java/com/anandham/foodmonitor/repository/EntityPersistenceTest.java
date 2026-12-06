package com.anandham.foodmonitor.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.anandham.foodmonitor.entity.AssignmentHistory;
import com.anandham.foodmonitor.entity.AssignmentStatus;
import com.anandham.foodmonitor.entity.AssignmentType;
import com.anandham.foodmonitor.entity.CleaningAssignment;
import com.anandham.foodmonitor.entity.CookingAssignment;
import com.anandham.foodmonitor.entity.FoodItem;
import com.anandham.foodmonitor.entity.FoodRecord;
import com.anandham.foodmonitor.entity.Member;
import com.anandham.foodmonitor.entity.MemberStatus;
import com.anandham.foodmonitor.entity.Notification;
import com.anandham.foodmonitor.entity.NotificationChannel;
import com.anandham.foodmonitor.entity.NotificationDeliveryStatus;
import com.anandham.foodmonitor.entity.NotificationType;
import com.anandham.foodmonitor.entity.Role;
import com.anandham.foodmonitor.entity.RoleName;
import com.anandham.foodmonitor.entity.User;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

@DataJpaTest
@ActiveProfiles("test")
class EntityPersistenceTest {

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private CookingAssignmentRepository cookingAssignmentRepository;

    @Autowired
    private CookingAssignmentMemberRepository cookingAssignmentMemberRepository;

    @Autowired
    private CleaningAssignmentRepository cleaningAssignmentRepository;

    @Autowired
    private FoodRecordRepository foodRecordRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private AssignmentHistoryRepository assignmentHistoryRepository;

    private Role memberRole;
    private Member member1;
    private Member member2;
    private Member member3;

    @BeforeEach
    void setUp() {
        memberRole = roleRepository.saveAndFlush(new Role(RoleName.MEMBER));
        member1 = createMember("ANF-001", "Arjun Kumar", "9876543210", LocalDate.of(2026, 1, 10));
        member2 = createMember("ANF-002", "Bala Murugan", "9876543211", LocalDate.of(2026, 1, 11));
        member3 = createMember("ANF-003", "Charan Raj", "9876543212", LocalDate.of(2026, 1, 12));
    }

    @Test
    void shouldPersistUserLinkedToMemberAndEnforceUniqueUsername() {
        User user = new User();
        user.setUsername("arjun");
        user.setPasswordHash("$2a$10$dummyhashvalueforpersistencecheck123456789012345678");
        user.setRole(memberRole);
        user.setMember(member1);
        user.setEnabled(true);

        User saved = userRepository.saveAndFlush(user);
        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();
        assertThat(userRepository.findByMemberId(member1.getId())).isPresent();
        assertThat(userRepository.countByRoleName(RoleName.MEMBER)).isEqualTo(1L);

        User duplicate = new User();
        duplicate.setUsername("arjun");
        duplicate.setPasswordHash("$2a$10$dummyhashvalueforpersistencecheck123456789012345678");
        duplicate.setRole(memberRole);
        duplicate.setEnabled(true);

        assertThatThrownBy(() -> userRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void shouldEnforceUniqueMemberCode() {
        Member duplicateCode = new Member();
        duplicateCode.setMemberCode("ANF-001");
        duplicateCode.setFullName("Duplicate Code");
        duplicateCode.setPhoneNumber("9999988888");
        duplicateCode.setRegistrationDate(LocalDate.of(2026, 2, 1));

        assertThatThrownBy(() -> memberRepository.saveAndFlush(duplicateCode))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void shouldPersistCookingAndCleaningAssignmentsAndAggregateStats() {
        LocalDate date = LocalDate.of(2026, 12, 7);

        CookingAssignment cooking = new CookingAssignment();
        cooking.setAssignmentDate(date);
        cooking.setStatus(AssignmentStatus.PENDING);
        cooking.addMemberSlot(member1, (short) 1);
        cooking.addMemberSlot(member2, (short) 2);
        CookingAssignment savedCooking = cookingAssignmentRepository.saveAndFlush(cooking);

        assertThat(savedCooking.getId()).isNotNull();
        assertThat(savedCooking.getMembers()).hasSize(2);
        assertThat(savedCooking.getMembers().get(0).getSlotOrder()).isEqualTo((short) 1);
        assertThat(savedCooking.getMembers().get(1).getSlotOrder()).isEqualTo((short) 2);

        CleaningAssignment cleaning = new CleaningAssignment();
        cleaning.setAssignmentDate(date);
        cleaning.setMember(member3);
        cleaning.setStatus(AssignmentStatus.PENDING);
        CleaningAssignment savedCleaning = cleaningAssignmentRepository.saveAndFlush(cleaning);

        assertThat(savedCleaning.getId()).isNotNull();

        entityManager.clear();

        List<CookingAssignmentMemberRepository.MemberAssignmentStats> cookingStats =
                cookingAssignmentMemberRepository.aggregateStatsByMember();
        assertThat(cookingStats).hasSize(2);
        assertThat(cookingAssignmentRepository.findByMemberIdOrderByDateDesc(member1.getId())).hasSize(1);

        List<CleaningAssignmentRepository.MemberCleaningStats> cleaningStats =
                cleaningAssignmentRepository.aggregateStatsByMember();
        assertThat(cleaningStats).hasSize(1);
        assertThat(cleaningStats.get(0).getMemberId()).isEqualTo(member3.getId());
        assertThat(cleaningStats.get(0).getTotalCount()).isEqualTo(1L);

        CookingAssignment duplicateDateCooking = new CookingAssignment();
        duplicateDateCooking.setAssignmentDate(date);
        duplicateDateCooking.addMemberSlot(member2, (short) 1);
        duplicateDateCooking.addMemberSlot(member3, (short) 2);

        assertThatThrownBy(() -> cookingAssignmentRepository.saveAndFlush(duplicateDateCooking))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void shouldPersistFoodRecordWithDynamicItemsAndOrphanRemoval() {
        LocalDate date = LocalDate.of(2026, 12, 7);

        CookingAssignment cooking = new CookingAssignment();
        cooking.setAssignmentDate(date);
        cooking.addMemberSlot(member1, (short) 1);
        cooking.addMemberSlot(member2, (short) 2);
        cooking = cookingAssignmentRepository.saveAndFlush(cooking);

        FoodRecord foodRecord = new FoodRecord();
        foodRecord.setAssignmentDate(date);
        foodRecord.setCookingAssignment(cooking);
        foodRecord.setMealInfo("Night Dinner");
        foodRecord.setNotes("Served at 8:30 PM");
        foodRecord.setLastUpdatedByMember(member1);

        FoodItem chapati = new FoodItem();
        chapati.setFoodRecord(foodRecord);
        chapati.setItemName("Chapati");
        chapati.setQuantityOrPortion("80 pieces");
        chapati.setAddedByMember(member1);

        FoodItem kurma = new FoodItem();
        kurma.setFoodRecord(foodRecord);
        kurma.setItemName("Veg Kurma");
        kurma.setQuantityOrPortion("12 liters");
        kurma.setAddedByMember(member2);

        foodRecord.getItems().add(chapati);
        foodRecord.getItems().add(kurma);

        FoodRecord saved = foodRecordRepository.saveAndFlush(foodRecord);
        assertThat(saved.getItems()).hasSize(2);

        saved.getItems().remove(0);
        foodRecordRepository.saveAndFlush(saved);
        entityManager.clear();

        FoodRecord reloaded = foodRecordRepository.findByAssignmentDate(date).orElseThrow();
        assertThat(reloaded.getItems()).hasSize(1);
        assertThat(reloaded.getItems().get(0).getItemName()).isEqualTo("Veg Kurma");
    }

    @Test
    void shouldPersistNotificationsAndPreserveHistoryWhenMemberDeactivated() {
        LocalDate date = LocalDate.of(2026, 12, 8);

        Notification notification = new Notification();
        notification.setRecipientMember(member1);
        notification.setRecipientPhone(member1.getPhoneNumber());
        notification.setType(NotificationType.COOKING_ASSIGNED);
        notification.setChannel(NotificationChannel.IN_APP);
        notification.setTitle("Cooking Duty Assigned");
        notification.setMessage("You are assigned for cooking on " + date);
        notification.setReferenceDate(date);
        notification.setDeliveryStatus(NotificationDeliveryStatus.SENT);
        notification.setSentAt(Instant.now());
        notificationRepository.saveAndFlush(notification);

        assertThat(notificationRepository.countByRecipientMemberIdAndChannelAndReadFalse(
                member1.getId(), NotificationChannel.IN_APP)).isEqualTo(1L);
        assertThat(notificationRepository.existsByRecipientMemberIdAndTypeAndReferenceDateAndChannel(
                member1.getId(), NotificationType.COOKING_ASSIGNED, date, NotificationChannel.IN_APP)).isTrue();

        AssignmentHistory history = new AssignmentHistory();
        history.setAssignmentType(AssignmentType.COOKING);
        history.setAssignmentDate(date);
        history.setMember(member1);
        history.setAction("ASSIGNED");
        history.setDetails("Assigned to slot 1");
        assignmentHistoryRepository.saveAndFlush(history);

        member1.setStatus(MemberStatus.INACTIVE);
        member1.setDeactivatedAt(Instant.now());
        memberRepository.saveAndFlush(member1);
        entityManager.clear();

        List<AssignmentHistory> results = assignmentHistoryRepository.search(
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 31),
                member1.getId(),
                AssignmentType.COOKING);
        assertThat(results).hasSize(1);
        assertThat(results.get(0).getMember().getStatus()).isEqualTo(MemberStatus.INACTIVE);
    }

    private Member createMember(String code, String name, String phone, LocalDate registrationDate) {
        Member member = new Member();
        member.setMemberCode(code);
        member.setFullName(name);
        member.setPhoneNumber(phone);
        member.setRegistrationDate(registrationDate);
        member.setStatus(MemberStatus.ACTIVE);
        return memberRepository.saveAndFlush(member);
    }
}
