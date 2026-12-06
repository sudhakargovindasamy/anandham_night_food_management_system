package com.anandham.foodmonitor.repository;

import com.anandham.foodmonitor.entity.RoleName;
import com.anandham.foodmonitor.entity.User;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByUsernameIgnoreCase(String username);
    boolean existsByUsernameIgnoreCase(String username);
    Optional<User> findByMemberId(Long memberId);
    List<User> findByMemberIdIn(Collection<Long> memberIds);
    long countByRoleName(RoleName name);
}
