package com.tradex.profile.controller;

import com.tradex.auth.entity.UserProfile;
import com.tradex.auth.repository.UserProfileRepository;
import com.tradex.auth.security.SecurityUtils;
import com.tradex.common.response.ApiResponse;
import com.tradex.profile.entity.FinancialProfile;
import com.tradex.profile.entity.LearningPreferences;
import com.tradex.profile.entity.OnboardingStatus;
import com.tradex.profile.entity.TradingProfile;
import com.tradex.profile.repository.FinancialProfileRepository;
import com.tradex.profile.repository.LearningPreferencesRepository;
import com.tradex.profile.repository.OnboardingStatusRepository;
import com.tradex.profile.repository.TradingProfileRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Private authenticated profile & onboarding preferences endpoints.
 * Always scoped to SecurityUtils.currentUserId() — never exposes financial
 * profiles publicly and never modifies trading accounts or virtual capital.
 */
@RestController
@RequestMapping("/api/v1/profile")
public class ProfileController {

    private final UserProfileRepository userProfileRepo;
    private final TradingProfileRepository tradingProfileRepo;
    private final FinancialProfileRepository financialProfileRepo;
    private final LearningPreferencesRepository learningPrefsRepo;
    private final OnboardingStatusRepository onboardingStatusRepo;

    public ProfileController(
            UserProfileRepository userProfileRepo,
            TradingProfileRepository tradingProfileRepo,
            FinancialProfileRepository financialProfileRepo,
            LearningPreferencesRepository learningPrefsRepo,
            OnboardingStatusRepository onboardingStatusRepo) {
        this.userProfileRepo = userProfileRepo;
        this.tradingProfileRepo = tradingProfileRepo;
        this.financialProfileRepo = financialProfileRepo;
        this.learningPrefsRepo = learningPrefsRepo;
        this.onboardingStatusRepo = onboardingStatusRepo;
    }

    @GetMapping
    public ApiResponse<Map<String, Object>> getProfile() {
        UUID userId = SecurityUtils.currentUserId();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("personal", userProfileRepo.findByUserId(userId).orElse(null));
        out.put("trading", tradingProfileRepo.findByUserId(userId).orElse(null));
        out.put("financial", financialProfileRepo.findByUserId(userId).orElse(null));
        out.put("learning", learningPrefsRepo.findByUserId(userId).orElse(null));
        out.put("onboarding", onboardingStatusRepo.findByUserId(userId).orElse(null));
        return ApiResponse.ok(out);
    }

    @PutMapping("/personal")
    @Transactional
    public ApiResponse<UserProfile> updatePersonal(@RequestBody Map<String, String> body) {
        UUID userId = SecurityUtils.currentUserId();
        UserProfile p = userProfileRepo.findByUserId(userId).orElseGet(() -> {
            UserProfile n = new UserProfile();
            n.setUserId(userId);
            return n;
        });
        if (body.containsKey("fullName")) p.setFullName(trimOrNull(body.get("fullName"), 150));
        if (body.containsKey("phone")) p.setPhone(trimOrNull(body.get("phone"), 32));
        if (body.containsKey("country")) p.setCountry(trimOrNull(body.get("country"), 64));
        if (body.containsKey("stateRegion")) p.setStateRegion(trimOrNull(body.get("stateRegion"), 100));
        if (body.containsKey("preferredLanguage")) p.setPreferredLanguage(trimOrNull(body.get("preferredLanguage"), 32));
        if (body.containsKey("avatarUrl")) p.setAvatarUrl(trimOrNull(body.get("avatarUrl"), 500));
        return ApiResponse.ok("Personal profile updated", userProfileRepo.save(p));
    }

    @PutMapping("/trading")
    @Transactional
    public ApiResponse<TradingProfile> updateTrading(@RequestBody Map<String, String> body) {
        UUID userId = SecurityUtils.currentUserId();
        TradingProfile t = tradingProfileRepo.findByUserId(userId).orElseGet(() -> {
            TradingProfile n = new TradingProfile();
            n.setUserId(userId);
            return n;
        });
        if (body.containsKey("experienceLevel")) t.setExperienceLevel(trimOrNull(body.get("experienceLevel"), 32));
        if (body.containsKey("priorExperience")) t.setPriorExperience(trimOrNull(body.get("priorExperience"), 32));
        if (body.containsKey("preferredMarkets")) t.setPreferredMarkets(trimOrNull(body.get("preferredMarkets"), 255));
        if (body.containsKey("preferredStyles")) t.setPreferredStyles(trimOrNull(body.get("preferredStyles"), 255));
        if (body.containsKey("primaryGoals")) t.setPrimaryGoals(trimOrNull(body.get("primaryGoals"), 500));
        if (body.containsKey("defaultExchange")) t.setDefaultExchange(trimOrNull(body.get("defaultExchange"), 16));
        if (body.containsKey("preferredBenchmark")) t.setPreferredBenchmark(trimOrNull(body.get("preferredBenchmark"), 32));
        if (body.containsKey("preferredOrderType")) t.setPreferredOrderType(trimOrNull(body.get("preferredOrderType"), 20));
        return ApiResponse.ok("Trading preferences updated", tradingProfileRepo.save(t));
    }

    @PutMapping("/financial")
    @Transactional
    public ApiResponse<FinancialProfile> updateFinancial(@RequestBody Map<String, String> body) {
        UUID userId = SecurityUtils.currentUserId();
        FinancialProfile f = financialProfileRepo.findByUserId(userId).orElseGet(() -> {
            FinancialProfile n = new FinancialProfile();
            n.setUserId(userId);
            return n;
        });
        if (body.containsKey("monthlyIncomeRange")) f.setMonthlyIncomeRange(trimOrNull(body.get("monthlyIncomeRange"), 40));
        if (body.containsKey("monthlySavingsRange")) f.setMonthlySavingsRange(trimOrNull(body.get("monthlySavingsRange"), 40));
        if (body.containsKey("investingExperience")) f.setInvestingExperience(trimOrNull(body.get("investingExperience"), 32));
        if (body.containsKey("riskTolerance")) f.setRiskTolerance(trimOrNull(body.get("riskTolerance"), 24));
        if (body.containsKey("investmentHorizon")) f.setInvestmentHorizon(trimOrNull(body.get("investmentHorizon"), 24));
        return ApiResponse.ok("Optional financial profile saved", financialProfileRepo.save(f));
    }

    @DeleteMapping("/financial")
    @Transactional
    public ApiResponse<Void> deleteFinancial() {
        UUID userId = SecurityUtils.currentUserId();
        financialProfileRepo.deleteByUserId(userId);
        onboardingStatusRepo.findByUserId(userId).ifPresent(os -> {
            os.setFinancialProfileSkipped(true);
            onboardingStatusRepo.save(os);
        });
        return ApiResponse.ok("Optional financial profile deleted", null);
    }

    @PutMapping("/learning")
    @Transactional
    public ApiResponse<LearningPreferences> updateLearning(@RequestBody Map<String, String> body) {
        UUID userId = SecurityUtils.currentUserId();
        LearningPreferences l = learningPrefsRepo.findByUserId(userId).orElseGet(() -> {
            LearningPreferences n = new LearningPreferences();
            n.setUserId(userId);
            return n;
        });
        if (body.containsKey("preferredMethods")) l.setPreferredMethods(trimOrNull(body.get("preferredMethods"), 255));
        if (body.containsKey("learningGoals")) l.setLearningGoals(trimOrNull(body.get("learningGoals"), 500));
        return ApiResponse.ok("Learning preferences updated", learningPrefsRepo.save(l));
    }

    @GetMapping("/onboarding-status")
    public ApiResponse<OnboardingStatus> getOnboardingStatus() {
        UUID userId = SecurityUtils.currentUserId();
        OnboardingStatus status = onboardingStatusRepo.findByUserId(userId).orElseGet(() -> {
            OnboardingStatus s = new OnboardingStatus();
            s.setUserId(userId);
            s.setCompleted(false);
            return s;
        });
        return ApiResponse.ok(status);
    }

    @PostMapping("/onboarding-complete")
    @Transactional
    public ApiResponse<OnboardingStatus> completeOnboarding() {
        UUID userId = SecurityUtils.currentUserId();
        OnboardingStatus os = onboardingStatusRepo.findByUserId(userId).orElseGet(() -> {
            OnboardingStatus n = new OnboardingStatus();
            n.setUserId(userId);
            return n;
        });
        os.setCompleted(true);
        if (os.getCompletedAt() == null) os.setCompletedAt(Instant.now());
        return ApiResponse.ok("Onboarding marked complete", onboardingStatusRepo.save(os));
    }

    private String trimOrNull(String val, int maxLen) {
        if (val == null) return null;
        String trimmed = val.trim();
        if (trimmed.isEmpty()) return null;
        return trimmed.length() > maxLen ? trimmed.substring(0, maxLen) : trimmed;
    }
}
