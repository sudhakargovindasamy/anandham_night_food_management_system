package com.anandham.foodmonitor.service;

import com.anandham.foodmonitor.dto.CreateMemberRequest;
import com.anandham.foodmonitor.dto.MemberDto;
import com.anandham.foodmonitor.dto.PageResponse;
import com.anandham.foodmonitor.dto.UpdateMemberCredentialsRequest;
import com.anandham.foodmonitor.dto.UpdateMemberRequest;
import com.anandham.foodmonitor.entity.Member;
import com.anandham.foodmonitor.entity.MemberStatus;
import com.anandham.foodmonitor.entity.Role;
import com.anandham.foodmonitor.entity.RoleName;
import com.anandham.foodmonitor.entity.User;
import com.anandham.foodmonitor.exception.BadRequestException;
import com.anandham.foodmonitor.exception.BusinessConflictException;
import com.anandham.foodmonitor.exception.ResourceNotFoundException;
import com.anandham.foodmonitor.repository.MemberRepository;
import com.anandham.foodmonitor.repository.RoleRepository;
import com.anandham.foodmonitor.repository.UserRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MemberService {

    private final MemberRepository memberRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final CleaningRotationService cleaningRotationService;
    private final DtoMapper dtoMapper;

    public MemberService(
            MemberRepository memberRepository,
            UserRepository userRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder,
            CleaningRotationService cleaningRotationService,
            DtoMapper dtoMapper) {
        this.memberRepository = memberRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.cleaningRotationService = cleaningRotationService;
        this.dtoMapper = dtoMapper;
    }

    @Transactional(readOnly = true)
    public PageResponse<MemberDto> listMembers(MemberStatus statusFilter, String search, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        Pageable pageable = PageRequest.of(
                safePage,
                safeSize,
                Sort.by(
                        Sort.Order.asc("status"),
                        Sort.Order.asc("fullName"),
                        Sort.Order.asc("id")));
        String trimmedSearch = (search == null || search.isBlank()) ? null : search.trim().toLowerCase();

        Specification<Member> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (statusFilter != null) {
                predicates.add(cb.equal(root.get("status"), statusFilter));
            }
            if (trimmedSearch != null) {
                String pattern = "%" + trimmedSearch + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("fullName")), pattern),
                        cb.like(cb.lower(root.get("memberCode")), pattern),
                        cb.like(cb.lower(root.get("phoneNumber")), pattern)));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        Page<Member> memberPage = memberRepository.findAll(spec, pageable);
        List<Long> memberIds = memberPage.getContent().stream().map(Member::getId).toList();
        Map<Long, User> linkedUsersByMemberId = memberIds.isEmpty()
                ? Map.of()
                : userRepository.findByMemberIdIn(memberIds).stream()
                        .filter(user -> user.getMember() != null)
                        .collect(Collectors.toMap(user -> user.getMember().getId(), Function.identity()));

        Page<MemberDto> dtoPage = memberPage.map(m -> dtoMapper.toMemberDto(m, linkedUsersByMemberId.get(m.getId())));
        return PageResponse.from(dtoPage);
    }

    @Transactional(readOnly = true)
    public MemberDto getMember(Long id) {
        Member member = findOrThrow(id);
        User linked = userRepository.findByMemberId(member.getId()).orElse(null);
        return dtoMapper.toMemberDto(member, linked);
    }

    @Transactional
    public MemberDto createMember(CreateMemberRequest request) {
        String code = request.memberCode().trim().toUpperCase();
        String phone = normalizePhone(request.phoneNumber());

        if (memberRepository.existsByMemberCodeIgnoreCase(code)) {
            throw new BusinessConflictException("Member ID '" + code + "' already exists");
        }
        if (memberRepository.existsByPhoneNumberAndStatus(phone, MemberStatus.ACTIVE)) {
            throw new BusinessConflictException("An active member with phone number '" + phone + "' already exists");
        }

        boolean hasUsername = request.username() != null && !request.username().isBlank();
        boolean hasPassword = request.initialPassword() != null && !request.initialPassword().isBlank();
        if (hasUsername != hasPassword) {
            throw new BadRequestException("Provide both username and initial password to create a login account");
        }
        if (hasUsername && userRepository.existsByUsernameIgnoreCase(request.username().trim())) {
            throw new BusinessConflictException("Username '" + request.username().trim() + "' is already taken");
        }

        Member member = new Member();
        member.setMemberCode(code);
        member.setFullName(request.fullName().trim());
        member.setPhoneNumber(phone);
        member.setRegistrationDate(request.registrationDate() != null ? request.registrationDate() : LocalDate.now());
        member.setStatus(MemberStatus.ACTIVE);
        member = memberRepository.save(member);

        User linkedUser = null;
        if (hasUsername) {
            Role memberRole = roleRepository.findByName(RoleName.MEMBER)
                    .orElseThrow(() -> new IllegalStateException("MEMBER role is not seeded"));
            User user = new User();
            user.setUsername(request.username().trim());
            user.setPasswordHash(passwordEncoder.encode(request.initialPassword()));
            user.setRole(memberRole);
            user.setMember(member);
            user.setEnabled(true);
            linkedUser = userRepository.save(user);
        }

        cleaningRotationService.appendMemberToCleaningRotation(member);

        return dtoMapper.toMemberDto(member, linkedUser);
    }

    @Transactional
    public MemberDto updateMember(Long id, UpdateMemberRequest request) {
        Member member = findOrThrow(id);
        String code = request.memberCode().trim().toUpperCase();
        String phone = normalizePhone(request.phoneNumber());

        if (memberRepository.existsByMemberCodeIgnoreCaseAndIdNot(code, id)) {
            throw new BusinessConflictException("Member ID '" + code + "' is already used by another member");
        }
        if (member.getStatus() == MemberStatus.ACTIVE
                && memberRepository.existsByPhoneNumberAndStatusAndIdNot(phone, MemberStatus.ACTIVE, id)) {
            throw new BusinessConflictException("Another active member already uses phone number '" + phone + "'");
        }

        member.setMemberCode(code);
        member.setFullName(request.fullName().trim());
        member.setPhoneNumber(phone);
        member = memberRepository.save(member);

        User linked = userRepository.findByMemberId(member.getId()).orElse(null);
        return dtoMapper.toMemberDto(member, linked);
    }

    @Transactional
    public MemberDto deactivateMember(Long id) {
        Member member = findOrThrow(id);
        if (member.getStatus() != MemberStatus.INACTIVE) {
            member.setStatus(MemberStatus.INACTIVE);
            member.setDeactivatedAt(Instant.now());
            member = memberRepository.save(member);
        }

        User linked = userRepository.findByMemberId(member.getId()).orElse(null);
        if (linked != null && linked.isEnabled()) {
            linked.setEnabled(false);
            userRepository.save(linked);
        }
        return dtoMapper.toMemberDto(member, linked);
    }

    @Transactional
    public MemberDto activateMember(Long id) {
        Member member = findOrThrow(id);
        if (memberRepository.existsByPhoneNumberAndStatusAndIdNot(
                member.getPhoneNumber(), MemberStatus.ACTIVE, member.getId())) {
            throw new BusinessConflictException(
                    "Cannot reactivate: another active member already uses phone number '" + member.getPhoneNumber() + "'");
        }

        boolean wasInactive = member.getStatus() != MemberStatus.ACTIVE;
        if (wasInactive) {
            member.setStatus(MemberStatus.ACTIVE);
            member.setDeactivatedAt(null);
            member = memberRepository.save(member);
        }

        User linked = userRepository.findByMemberId(member.getId()).orElse(null);
        if (linked != null && !linked.isEnabled()) {
            linked.setEnabled(true);
            userRepository.save(linked);
        }

        if (wasInactive) {
            cleaningRotationService.appendMemberToCleaningRotation(member);
        }
        return dtoMapper.toMemberDto(member, linked);
    }

    @Transactional
    public MemberDto updateMemberCredentials(Long id, UpdateMemberCredentialsRequest request) {
        Member member = findOrThrow(id);
        String username = request.username().trim();
        User linked = userRepository.findByMemberId(member.getId()).orElse(null);

        if (linked == null) {
            if (userRepository.existsByUsernameIgnoreCase(username)) {
                throw new BusinessConflictException("Username '" + username + "' is already taken");
            }
            Role memberRole = roleRepository.findByName(RoleName.MEMBER)
                    .orElseThrow(() -> new IllegalStateException("MEMBER role is not seeded"));
            linked = new User();
            linked.setMember(member);
            linked.setRole(memberRole);
        } else if (!linked.getUsername().equalsIgnoreCase(username)
                && userRepository.existsByUsernameIgnoreCase(username)) {
            throw new BusinessConflictException("Username '" + username + "' is already taken");
        }

        linked.setUsername(username);
        linked.setPasswordHash(passwordEncoder.encode(request.password()));
        linked.setEnabled(member.getStatus() == MemberStatus.ACTIVE);
        User savedUser = userRepository.save(linked);

        return dtoMapper.toMemberDto(member, savedUser);
    }

    private Member findOrThrow(Long id) {
        return memberRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Member not found"));
    }

    private String normalizePhone(String phone) {
        return phone.trim().replaceAll("[\\s-]+", "");
    }
}
