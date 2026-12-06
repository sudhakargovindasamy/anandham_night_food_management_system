package com.anandham.foodmonitor.service;

import com.anandham.foodmonitor.dto.ChangePasswordRequest;
import com.anandham.foodmonitor.dto.LoginRequest;
import com.anandham.foodmonitor.dto.LoginResponse;
import com.anandham.foodmonitor.dto.UserProfileDto;
import com.anandham.foodmonitor.entity.User;
import com.anandham.foodmonitor.exception.BadRequestException;
import com.anandham.foodmonitor.repository.UserRepository;
import com.anandham.foodmonitor.security.CurrentUserService;
import com.anandham.foodmonitor.security.JwtTokenService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final UserRepository userRepository;
    private final JwtTokenService jwtTokenService;
    private final CurrentUserService currentUserService;
    private final PasswordEncoder passwordEncoder;
    private final DtoMapper dtoMapper;

    public AuthService(
            AuthenticationManager authenticationManager,
            UserRepository userRepository,
            JwtTokenService jwtTokenService,
            CurrentUserService currentUserService,
            PasswordEncoder passwordEncoder,
            DtoMapper dtoMapper) {
        this.authenticationManager = authenticationManager;
        this.userRepository = userRepository;
        this.jwtTokenService = jwtTokenService;
        this.currentUserService = currentUserService;
        this.passwordEncoder = passwordEncoder;
        this.dtoMapper = dtoMapper;
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.username().trim(), request.password()));

        User user = userRepository.findByUsernameIgnoreCase(request.username().trim())
                .orElseThrow(() -> new BadRequestException("Invalid credentials"));

        String token = jwtTokenService.generateToken(user);
        return new LoginResponse(token, "Bearer", jwtTokenService.getExpirationSeconds(), dtoMapper.toUserProfile(user));
    }

    @Transactional(readOnly = true)
    public UserProfileDto getCurrentUserProfile() {
        return dtoMapper.toUserProfile(currentUserService.requireCurrentUser());
    }

    @Transactional
    public void changePassword(ChangePasswordRequest request) {
        User current = currentUserService.requireCurrentUser();
        if (!passwordEncoder.matches(request.currentPassword(), current.getPasswordHash())) {
            throw new BadRequestException("Current password is incorrect");
        }
        if (passwordEncoder.matches(request.newPassword(), current.getPasswordHash())) {
            throw new BadRequestException("New password must be different from the current password");
        }
        current.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(current);
    }
}
