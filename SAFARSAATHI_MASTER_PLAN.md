# SafarSaathi (सफर साथी) — Unified Master Plan & Repository Guide

## 1. Product Vision & Pilot Launch
- **Platform:** Local Transit (E-Rickshaw & Bike 12-Hour Live Radar) + Intercity Carpooling for Assam.
- **Languages:** English, Assamese (`as`), Hindi (`hi`).
- **Pilot Towns:** Guwahati, Nagaon, Jorhat, Dibrugarh (expandable via Admin Portal).
- **Dual Mode:** Single account with instant **Passenger ⇄ Driver** switch.

## 2. Monetization & Payment Architecture
- **Driver Listing Pass:** ₹100 for 12-hour live duty pass / ride listing, with an **Admin Free/Paid Mode Toggle**.
- **Passenger Fare:** 0% platform commission — settled directly between passenger and driver.
- **Gateways:** Razorpay / BillDesk (Application ID `2611303598`, Video KYC) for automated ₹100 pass checkout.

## 3. Security, KYC & DPDP Act 2023 Compliance
- **Driver KYC:** Profile photo, Driving Licence (front/back), Vehicle RC, and **Masked Aadhaar** only (full unmasked Aadhaar numbers are never stored).
- **Retention:** Rejected/deleted driver documents purged after 90 days.
- **In-App Calling:** Agora SDK masked voice calls.
- **Public Policy Pages (`web/public/`):** `privacy.html`, `terms.html`, `refund.html`, `account-deletion.html`.
- **Regulatory Checks:** Assam Motor Vehicle Aggregator Rules 2022 & 2025 (verify white-plate carpooling rules before commercial carpool launch).

## 4. Production Infrastructure & What Was Fixed in This Package
- **Firebase Project:** `safar-saathi-e9f53` (Blaze plan + India `+91` Phone OTP), configured in `.firebaserc` and `web/.env.example`.
- **Play Console:** Account `aman technology` (`aminulmoral110@gmail.com`), Listing package `com.webapp.safarsathi` *(Note: align `android/app/build.gradle.kts` `applicationId` if publishing to the existing listing)*.
- **Fixes Applied Over Previous Repo:**
  1. Flattened repository structure (`android/`, `web/`, `cloud-functions/`, `brand-assets/`) — removed ~100+ redundant QA screenshots and nested `.devfactory/`/`Planning/` folders for direct GitHub drag-and-drop upload.
  2. Replaced `"DEMO ONLY"` sample privacy text in `android/` (`en`, `hi`, `as`) with DPDP Act 2023 & Google Play compliant policy text.
  3. Added `web/public/{privacy,terms,refund,account-deletion}.html` for Play Store & Razorpay/BillDesk verification.
  4. Added `cloud-functions/scripts/seed-production-config.mjs` to provision `config/retentionPolicy` and the 4 Assam pilot towns.
