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
import com.tradex.profile.entity.FinancialProfile;
import com.tradex.profile.entity.LearningPreferences;
import com.tradex.profile.entity.OnboardingStatus;
import com.tradex.profile.entity.TradingProfile;
import com.tradex.profile.repository.FinancialProfileRepository;
import com.tradex.profile.repository.LearningPreferencesRepository;
import com.tradex.profile.repository.OnboardingStatusRepository;
import com.tradex.profile.repository.TradingProfileRepository;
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
    private final TradingProfileRepository tradingProfileRepository;
    private final FinancialProfileRepository financialProfileRepository;
    private final LearningPreferencesRepository learningPreferencesRepository;
    private final OnboardingStatusRepository onboardingStatusRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final AccountService accountService;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    public AuthService(
            UserRepository userRepository,
            UserProfileRepository profileRepository,
            UserSettingsRepository settingsRepository,
            TradingProfileRepository tradingProfileRepository,
            FinancialProfileRepository financialProfileRepository,
            LearningPreferencesRepository learningPreferencesRepository,
            OnboardingStatusRepository onboardingStatusRepository,
            RefreshTokenRepository refreshTokenRepository,
            AccountService accountService,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider jwtTokenProvider) {
        this.userRepository = userRepository;
        this.profileRepository = profileRepository;
        this.settingsRepository = settingsRepository;
        this.tradingProfileRepository = tradingProfileRepository;
        this.financialProfileRepository = financialProfileRepository;
        this.learningPreferencesRepository = learningPreferencesRepository;
        this.onboardingStatusRepository = onboardingStatusRepository;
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
        if (req.phone() != null && !req.phone().isBlank()) profile.setPhone(req.phone().trim());
        if (req.country() != null && !req.country().isBlank()) profile.setCountry(req.country().trim());
        if (req.stateRegion() != null && !req.stateRegion().isBlank()) profile.setStateRegion(req.stateRegion().trim());
        if (req.preferredLanguage() != null && !req.preferredLanguage().isBlank()) profile.setPreferredLanguage(req.preferredLanguage().trim());
        if (req.avatarUrl() != null && !req.avatarUrl().isBlank()) profile.setAvatarUrl(req.avatarUrl().trim());
        if (req.experienceLevel() != null && !req.experienceLevel().isBlank()) profile.setExperienceLevel(req.experienceLevel().trim());
        profileRepository.save(profile);

        UserSettings settings = new UserSettings();
        settings.setUserId(user.getId());
        if (req.defaultExchange() != null && !req.defaultExchange().isBlank()) settings.setDefaultMarket(req.defaultExchange().trim());
        if (req.preferredOrderType() != null && !req.preferredOrderType().isBlank()) settings.setDefaultOrderType(req.preferredOrderType().trim());
        settingsRepository.save(settings);

        // Save trading profile (Step 2 & 4)
        TradingProfile tp = new TradingProfile();
        tp.setUserId(user.getId());
        if (req.experienceLevel() != null && !req.experienceLevel().isBlank()) tp.setExperienceLevel(req.experienceLevel().trim());
        if (req.priorExperience() != null && !req.priorExperience().isBlank()) tp.setPriorExperience(req.priorExperience().trim());
        tp.setPreferredMarkets(trimOrNull(req.preferredMarkets()));
        tp.setPreferredStyles(trimOrNull(req.preferredStyles()));
        tp.setPrimaryGoals(trimOrNull(req.primaryGoals()));
        if (req.defaultExchange() != null && !req.defaultExchange().isBlank()) tp.setDefaultExchange(req.defaultExchange().trim());
        if (req.preferredBenchmark() != null && !req.preferredBenchmark().isBlank()) tp.setPreferredBenchmark(req.preferredBenchmark().trim());
        if (req.preferredOrderType() != null && !req.preferredOrderType().isBlank()) tp.setPreferredOrderType(req.preferredOrderType().trim());
        tradingProfileRepository.save(tp);

        // Save optional financial profile ONLY when NOT skipped and explicitly provided
        boolean skipped = Boolean.TRUE.equals(req.financialProfileSkipped());
        boolean hasFinancialData = hasAnyText(
                req.monthlyIncomeRange(), req.monthlySavingsRange(),
                req.investingExperience(), req.riskTolerance(), req.investmentHorizon()
        );
        if (!skipped && hasFinancialData) {
            FinancialProfile fp = new FinancialProfile();
            fp.setUserId(user.getId());
            fp.setMonthlyIncomeRange(trimOrNull(req.monthlyIncomeRange()));
            fp.setMonthlySavingsRange(trimOrNull(req.monthlySavingsRange()));
            fp.setInvestingExperience(trimOrNull(req.investingExperience()));
            fp.setRiskTolerance(trimOrNull(req.riskTolerance()));
            fp.setInvestmentHorizon(trimOrNull(req.investmentHorizon()));
            financialProfileRepository.save(fp);
        }

        // Save learning preferences (Step 5)
        if (hasAnyText(req.preferredLearningMethods(), req.learningGoals())) {
            LearningPreferences lp = new LearningPreferences();
            lp.setUserId(user.getId());
            lp.setPreferredMethods(trimOrNull(req.preferredLearningMethods()));
            lp.setLearningGoals(trimOrNull(req.learningGoals()));
            learningPreferencesRepository.save(lp);
        }

        // Save onboarding status & acknowledgements (Step 6)
        OnboardingStatus os = new OnboardingStatus();
        os.setUserId(user.getId());
        os.setFinancialProfileSkipped(skipped || !hasFinancialData);
        Instant now = Instant.now();
        if (Boolean.TRUE.equals(req.termsAccepted())) os.setTermsAcceptedAt(now);
        if (Boolean.TRUE.equals(req.privacyAccepted())) os.setPrivacyAcceptedAt(now);
        if (Boolean.TRUE.equals(req.paperTradingAcknowledged())) os.setPaperAckAt(now);
        boolean completed = Boolean.TRUE.equals(req.termsAccepted())
                && Boolean.TRUE.equals(req.privacyAccepted())
                && Boolean.TRUE.equals(req.paperTradingAcknowledged());
        os.setCompleted(completed);
        if (completed) os.setCompletedAt(now);
        onboardingStatusRepository.save(os);

        // Create EXACTLY ONE paper trading account + opening ledger entry atomically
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

    private String trimOrNull(String val) {
        if (val == null) return null;
        String t = val.trim();
        return t.isEmpty() ? null : t;
    }

    private boolean hasAnyText(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) return true;
        }
        return false;
    }
}
