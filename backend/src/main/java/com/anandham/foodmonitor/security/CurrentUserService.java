package com.anandham.foodmonitor.security;

import com.anandham.foodmonitor.entity.MemberStatus;
import com.anandham.foodmonitor.entity.RoleName;
import com.anandham.foodmonitor.entity.User;
import com.anandham.foodmonitor.repository.UserRepository;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
public class CurrentUserService {

    private final UserRepository userRepository;

    public CurrentUserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public User requireCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth.getName() == null) {
            throw new InsufficientAuthenticationException("Authentication is required");
        }
        User user = userRepository.findByUsernameIgnoreCase(auth.getName())
                .orElseThrow(() -> new InsufficientAuthenticationException(
                        "Session expired or user no longer exists. Please sign in again."));
        boolean memberActive = user.getMember() == null || user.getMember().getStatus() == MemberStatus.ACTIVE;
        if (!user.isEnabled() || !memberActive) {
            throw new DisabledException("Account is disabled");
        }
        return user;
    }

    public boolean isAdmin(User user) {
        return user.getRole().getName() == RoleName.ADMIN;
    }
}
