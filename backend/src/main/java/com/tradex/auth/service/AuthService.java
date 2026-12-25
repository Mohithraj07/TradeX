package com.tradex.auth.service;

import com.tradex.account.service.AccountService;
import com.tradex.auth.dto.AuthResponse;
import com.tradex.auth.dto.LoginRequest;
import com.tradex.auth.dto.RegisterRequest;
import com.tradex.auth.entity.RefreshToken;
import com.tradex.auth.entity.User;
import com.tradex.auth.entity.UserProfile;
import com.tradex.auth.entity.UserSettings;
import com.tradex.auth.repository.RefreshTokenRepository;
import com.tradex.auth.repository.UserProfileRepository;
import com.tradex.auth.repository.UserRepository;
import com.tradex.auth.repository.UserSettingsRepository;
import com.tradex.auth.security.JwtTokenProvider;
import com.tradex.common.exception.TradeXException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final UserProfileRepository profileRepository;
    private final UserSettingsRepository settingsRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final AccountService accountService;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    public AuthService(
            UserRepository userRepository,
            UserProfileRepository profileRepository,
            UserSettingsRepository settingsRepository,
            RefreshTokenRepository refreshTokenRepository,
            AccountService accountService,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider jwtTokenProvider) {
        this.userRepository = userRepository;
        this.profileRepository = profileRepository;
        this.settingsRepository = settingsRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.accountService = accountService;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        String email = req.email().trim().toLowerCase();
        String username = req.username().trim();

        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new TradeXException("An account with this email already exists", HttpStatus.CONFLICT);
        }
        if (userRepository.existsByUsernameIgnoreCase(username)) {
            throw new TradeXException("This username is already taken", HttpStatus.CONFLICT);
        }

        User user = new User();
        user.setEmail(email);
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setRole("USER");
        user.setStatus("ACTIVE");
        user = userRepository.save(user);

        UserProfile profile = new UserProfile();
        profile.setUserId(user.getId());
        profile.setFullName(req.fullName() != null && !req.fullName().isBlank() ? req.fullName().trim() : username);
        profileRepository.save(profile);

        UserSettings settings = new UserSettings();
        settings.setUserId(user.getId());
        settingsRepository.save(settings);

        accountService.createDefaultPaperAccount(user.getId(), req.initialCapital());

        return issueTokens(user, profile.getFullName());
    }

    @Transactional
    public AuthResponse login(LoginRequest req) {
        String id = req.emailOrUsername().trim();
        User user = userRepository.findByEmailIgnoreCase(id)
                .or(() -> userRepository.findByUsernameIgnoreCase(id))
                .orElseThrow(() -> new TradeXException("Invalid credentials", HttpStatus.UNAUTHORIZED));

        if (!"ACTIVE".equalsIgnoreCase(user.getStatus())) {
            throw new TradeXException("This account is deactivated", HttpStatus.FORBIDDEN);
        }
        if (!passwordEncoder.matches(req.password(), user.getPasswordHash())) {
            throw new TradeXException("Invalid credentials", HttpStatus.UNAUTHORIZED);
        }

        String fullName = profileRepository.findByUserId(user.getId())
                .map(UserProfile::getFullName)
                .orElse(user.getUsername());
        return issueTokens(user, fullName);
    }

    @Transactional
    public AuthResponse refresh(String rawRefreshToken) {
        String hash = jwtTokenProvider.hashToken(rawRefreshToken);
        RefreshToken token = refreshTokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> new TradeXException("Invalid refresh token", HttpStatus.UNAUTHORIZED));
        if (token.isRevoked() || token.getExpiresAt().isBefore(Instant.now())) {
            throw new TradeXException("Refresh token expired or revoked", HttpStatus.UNAUTHORIZED);
        }
        token.setRevoked(true);
        refreshTokenRepository.save(token);

        User user = userRepository.findById(token.getUserId())
                .orElseThrow(() -> new TradeXException("User not found", HttpStatus.UNAUTHORIZED));
        String fullName = profileRepository.findByUserId(user.getId())
                .map(UserProfile::getFullName)
                .orElse(user.getUsername());
        return issueTokens(user, fullName);
    }

    @Transactional
    public void logout(UUID userId) {
        refreshTokenRepository.deleteAllByUserId(userId);
    }

    public AuthResponse.UserSummaryDto getCurrentUser(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new TradeXException("User not found", HttpStatus.NOT_FOUND));
        String fullName = profileRepository.findByUserId(userId)
                .map(UserProfile::getFullName)
                .orElse(user.getUsername());
        return new AuthResponse.UserSummaryDto(user.getId(), user.getEmail(), user.getUsername(), fullName, user.getRole());
    }

    private AuthResponse issueTokens(User user, String fullName) {
        String access = jwtTokenProvider.generateAccessToken(user.getId(), user.getEmail(), user.getUsername(), user.getRole());
        String rawRefresh = jwtTokenProvider.generateRefreshToken();

        RefreshToken rt = new RefreshToken();
        rt.setUserId(user.getId());
        rt.setTokenHash(jwtTokenProvider.hashToken(rawRefresh));
        rt.setExpiresAt(jwtTokenProvider.getRefreshExpiry());
        refreshTokenRepository.save(rt);

        return new AuthResponse(
                access,
                rawRefresh,
                jwtTokenProvider.getAccessExpirationMs(),
                new AuthResponse.UserSummaryDto(user.getId(), user.getEmail(), user.getUsername(), fullName, user.getRole())
        );
    }
}
