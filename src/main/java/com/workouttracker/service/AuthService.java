package com.workouttracker.service;

import com.workouttracker.dto.AuthResponse;
import com.workouttracker.dto.LoginRequest;
import com.workouttracker.dto.RegisterRequest;
import com.workouttracker.dto.UserResponse;
import com.workouttracker.exception.DuplicateResourceException;
import com.workouttracker.model.Role;
import com.workouttracker.model.User;
import com.workouttracker.repository.UserRepository;
import com.workouttracker.security.JwtService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager, JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    @Transactional
    public UserResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByUsername(request.username())) {
            throw new DuplicateResourceException("Username '" + request.username() + "' is already taken");
        }
        if (userRepository.existsByEmail(email)) {
            throw new DuplicateResourceException("Email '" + email + "' is already registered");
        }
        User user = userRepository.save(
                new User(request.username(), email, passwordEncoder.encode(request.password()), Role.USER));
        log.info("Registered user '{}' (id={})", user.getUsername(), user.getId());
        return UserResponse.from(user);
    }

    /** Throws BadCredentialsException (mapped to 401) when the login or password is wrong. */
    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.username().trim(), request.password()));
        User user = userRepository.findByUsername(authentication.getName()).orElseThrow();
        return jwtService.issueToken(user);
    }
}
