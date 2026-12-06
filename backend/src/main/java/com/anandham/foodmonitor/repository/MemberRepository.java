package com.anandham.foodmonitor.repository;

import com.anandham.foodmonitor.entity.Member;
import com.anandham.foodmonitor.entity.MemberStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface MemberRepository extends JpaRepository<Member, Long>, JpaSpecificationExecutor<Member> {
    Optional<Member> findByMemberCodeIgnoreCase(String memberCode);
    boolean existsByMemberCodeIgnoreCase(String memberCode);
    boolean existsByMemberCodeIgnoreCaseAndIdNot(String memberCode, Long id);
    boolean existsByPhoneNumberAndStatus(String phoneNumber, MemberStatus status);
    boolean existsByPhoneNumberAndStatusAndIdNot(String phoneNumber, MemberStatus status, Long id);
    List<Member> findByStatusOrderByRegistrationDateAscIdAsc(MemberStatus status);
    List<Member> findAllByOrderByStatusAscFullNameAsc();
    long countByStatus(MemberStatus status);
}
