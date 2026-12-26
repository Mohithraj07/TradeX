# TradeX v1.1.0 — Guided Onboarding Implementation Report

**Branch**: `feature/guided-onboarding-v1.1` (branched cleanly off `main` @ `v1.0.7`)  
**Migration**: `V3__onboarding_profiles.sql` (strictly additive, backward-compatible)

## Implemented Features
1. **6-Step Guided Registration Wizard (`/register`)**:
   - Step 1: Personal Information (no PAN/Aadhaar/passport/bank IDs)
   - Step 2: Trading Experience, Markets, Styles & Primary Goals
   - Step 3: Optional Range-Only Financial Profile with prominent **Skip This Step** action and explicit privacy notice
   - Step 4: Virtual Trading Account Configuration (`₹1,00,000`, `₹5,00,000`, `₹10,00,000`, `₹50,00,000` presets + custom `₹10,000`–`₹10,00,00,000`)
   - Step 5: Learning Preferences & Goals
   - Step 6: Security & Confirmation (password + confirm + show/hide + review summary + Terms/Privacy/Paper-Trading-Only acknowledgements)
2. **Redesigned Login Page (`/login`)**: 2-column dark fintech layout, purely decorative SVG chart (no fake live quotes), show/hide password toggle, inline forgot-password local-mode notice, accessible labels.
3. **Backend Profile APIs (`/api/v1/profile/*`)**: Private, authenticated-user-scoped CRUD for personal, trading, optional financial (with `DELETE /api/v1/profile/financial`), learning preferences, and onboarding status.
4. **Settings Profile Card (`/settings`)**: Displays onboarding/profile status and **Delete Financial Profile** action without affecting virtual balance or ledger.
