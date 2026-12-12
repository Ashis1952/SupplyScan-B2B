# SupplyScan B2B — Multi-Tenant SaaS Supply Chain, Anti-Counterfeit & Cashback Platform

> **AI Session Context / Handoff Blueprint:** This document contains the complete technical architecture, file map, Firestore schema, role permissions, and completed milestones (Phases 1–5 + Hybrid Monetization) for **SupplyScan B2B** (`com.ashis1952.supplyscan`). If continuing development in a new session, read this entire specification first to preserve full architectural continuity.

---

## ১. প্রজেক্ট পরিচিতি (Project Overview)
**SupplyScan B2B** হলো ম্যানুফ্যাকচারিং ও ডিস্ট্রিবিউশন কোম্পানিগুলোর জন্য তৈরি একটি মাল্টি-টেন্যান্ট (Multi-Tenant) অ্যান্ড্রয়েড SaaS প্ল্যাটফর্ম। এই অ্যাপের মাধ্যমে একটি কোম্পানি কারখানায় পণ্য উৎপাদন থেকে শুরু করে ডিপো, ডিলার, রিটেইলার ও মেকানিক পর্যন্ত প্রতিটি পণ্যের ইউনিক QR কোড ট্র্যাকিং, এরিয়া এনক্রোচমেন্ট (এক এরিয়ার পণ্য অন্য এরিয়ায় বিক্রি) প্রতিরোধ, B2B অর্ডার ও ডিলার লেজার পরিচালনা এবং মেকানিক/রিটেইলারদের বিকাশ/নগদ/রকেট ক্যাশব্যাক প্রদান করতে পারে।

* **অ্যাপের নাম:** SupplyScan B2B
* **প্যাকেজ আইডি (Package Name):** `com.ashis1952.supplyscan`
* **GitHub Repository:** `Ashis1952/SupplyScan-B2B`
* **ভাষা সাপোর্ট (Bilingual):** বাংলা ও ইংরেজি (অ্যাপের ভেতরে তাৎক্ষণিক ভাষা পরিবর্তনের সুইচযুক্ত)
* **ডিস্ট্রিবিউশন মডেল:** Google Play Store (`.aab`) এবং ডাইরেক্ট শেয়ারিং (`.apk`)—উভয় মাধ্যমেই পূর্ণাঙ্গভাবে ব্যবহারযোগ্য।

---

## ২. টেকনোলজি স্ট্যাক ও বিল্ড কনফিগারেশন (Tech Stack & SDKs)
* **Language & UI:** Kotlin, Jetpack Compose, Material Design 3
* **Architecture:** Clean Architecture (Model – Repository – Compose UI)
* **SDK Versions:** `compileSdk = 36`, `targetSdk = 36`, `minSdk = 24`
* **Backend & Database:**
  * Firebase Authentication (Email/Password + Secondary FirebaseApp instance for Admin-created staff accounts without logging out the Admin)
  * Cloud Firestore (Tenant-isolated security rules + Global QR lookup routing)
* **QR & Barcode Engine:**
  * **Scanning:** CameraX + Google ML Kit Barcode/QR Scanning
  * **Generation:** ZXing (`core`) + Google Guava (`33.3.1-android`)
* **PDF Export Engine:** Android Native `PdfDocument` (A4 Printable QR Sticker Sheets & A4 B2B Invoices/Challans)
* **Monetization:** Google Play Billing Library `8.0.0` + Custom Super Admin Manual Quota Top-Up Panel
* **CI/CD Pipeline:** GitHub Actions (`.github/workflows/`) — প্রতিটি কমিটে স্বয়ংক্রিয়ভাবে সাইন করা `app-release.aab` এবং `app-release.apk` তৈরি করে (GitHub Secrets-এ সংরক্ষিত `release-keystore.jks` ও `google-services.json` ব্যবহার করে)।

---

## ৩. ৯-স্তরের ইউজার রোল ও অ্যাক্সেস কন্ট্রোল (9-Tier RBAC Architecture)

| ক্রম | রোল কোড (`UserRole`) | পদবী | প্রধান কাজ ও অধিকারসমূহ |
| :--- | :--- | :--- | :--- |
| ১ | `SUPER_ADMIN` | সুপার অ্যাডমিন (SaaS মালিক) | নিবন্ধিত সব কোম্পানি দেখা, সার্চ করা এবং APK/বিকাশ/ব্যাংক পেমেন্টের বিপরীতে ম্যানুয়ালি QR কোটা ও Pro প্ল্যান বাড়ানো। |
| ২ | `COMPANY_ADMIN` | কোম্পানি অ্যাডমিন / মালিক | নতুন কোম্পানি নিবন্ধন (ইউনিক `CMP-XXXXXX` ID ও ১০০ ফ্রি ট্রায়াল QR প্রাপ্তি), প্রোডাক্ট SKU, ব্যাচ QR, স্টাফ/ডিপো/ডিলার অ্যাকাউন্ট তৈরি, অর্ডার/লেজার দেখা, ক্যাশব্যাক অনুমোদন ও SaaS প্ল্যান আপগ্রেড। |
| ৩ | `PRODUCTION_UNIT` | প্রোডাকশন ইউনিট / কারখানা | প্রোডাক্ট SKU ক্যাটালগ তৈরি, ব্যাচ QR কোড জেনারেট, প্রিন্টযোগ্য A4 স্টিকার PDF এক্সপোর্ট এবং কারখানা থেকে ডিপোতে পণ্য প্রেরণ (`FACTORY_DISPATCHED`) স্ক্যান। |
| ৪ | `DEPOT_WAREHOUSE` | ডিপো / ওয়্যারহাউস স্টাফ | কারখানা থেকে পণ্য রিসিভ (`DEPOT_IN`) স্ক্যান, ফাইন্যান্স অনুমোদিত অর্ডার অনুযায়ী টার্গেট এরিয়া লক করে ডিসপ্যাচ (`DEPOT_OUT`) স্ক্যান এবং A4 চালান প্রিন্ট। |
| ৫ | `FINANCE_MANAGER` | অ্যাকাউন্টস ও ফাইন্যান্স ম্যানেজার | এরিয়া অফিসার/ডিলারের B2B অর্ডার অনুমোদন, ডিজিটাল A4 ইনভয়েস তৈরি, ডিলার লেজার ও বাকি হিসাব, ব্যাংক/বিকাশ পেমেন্ট TrxID ভেরিফিকেশন এবং মেকানিক/রিটেইলারদের ক্যাশব্যাক পেআউট অনুমোদন (TrxID সহ) বা বাতিল (অটো পয়েন্ট রিফান্ড)। |
| ৬ | `AREA_OFFICER` | এরিয়া / মার্কেটিং অফিসার | নিজ টেরিটরির ডিলারদের জন্য ডিসকাউন্টসহ নতুন B2B অর্ডার প্লেস করা, অর্ডার স্ট্যাটাস দেখা এবং ডিলার বাকি কালেকশন এন্ট্রি দেওয়া। |
| ৭ | `DISTRIBUTOR` | ডিস্ট্রিবিউটর / ডিলার | ডিপো থেকে আসা পণ্য QR স্ক্যান করে এরিয়া লক যাচাই (`DEALER_IN`), কোম্পানিতে নতুন অর্ডার দেওয়া, A4 ইনভয়েস ডাউনলোড ও নিজস্ব লেজার দেখা। |
| ৮ | `RETAILER` | রিটেইলার / দোকান মালিক | আসল পণ্য যাচাই ও রিটেইলার বোনাস পয়েন্ট সংগ্রহ (`RETAILER_IN`), এবং বিকাশ/নগদ/রকেটে ক্যাশব্যাক উত্তোলন। |
| ৯ | `MECHANIC` | মেকানিক / টেকনিশিয়ান | পণ্যের QR স্ক্যান করে ক্যাশব্যাক পয়েন্ট রিডিম (`REDEEMED`), স্বয়ংক্রিয়ভাবে `lastCompanyId` লিংক হওয়া এবং বিকাশ/নগদ/রকেটে পয়েন্ট উত্তোলন। |

---

## ৪. সম্পন্ন হওয়া ধাপসমূহ (Completed Development Phases 1–5)

* **ধাপ ১ (Foundation & CI/CD):** প্রজেক্ট সেটআপ (`com.ashis1952.supplyscan`), বাংলা-ইংরেজি দ্বিভাষিক সিস্টেম (`LanguageManager`), GitHub Actions অটো-বিল্ড ও সাইনিং ওয়ার্কফ্লো এবং মাল্টি-টেন্যান্ট Firestore Security Rules।
* **ধাপ ২ (9-Tier Auth & SaaS Billing):** কোম্পানি ওনার রেজিস্ট্রেশন (`CMP-XXXXXX` অটো জেনারেশন), ফিল্ড পার্টনার রেজিস্ট্রেশন, কোম্পানি অ্যাডমিন কর্তৃক সেকেন্ডারি Auth ইনস্ট্যান্স ব্যবহার করে স্টাফ/ডিপো/ডিলার অ্যাকাউন্ট তৈরি এবং Google Play Billing 8.0.0 ইন্টিগ্রেশন।
* **ধাপ ৩ (Product SKU, Batch QR & ML Kit Scanner):** প্রোডাক্ট SKU ক্যাটালগ (মেকানিক ও রিটেইলার পয়েন্টসহ), ব্যাচ QR জেনারেশন (প্রতি ব্যাচে ১–২০০টি, কোম্পানির কোটা থেকে অটো কর্তন), প্রিন্টযোগ্য A4 QR স্টিকার PDF এক্সপোর্টার এবং রোল-ভিত্তিক ML Kit লাইভ ক্যামেরা স্ক্যানার।
* **ধাপ ৪ (B2B Orders, A4 Invoices & Dealer Ledger):** এরিয়া অফিসার ও ডিলারের অর্ডার প্লেসমেন্ট, ফাইন্যান্স ম্যানেজারের অর্ডার অনুমোদন, A4 ডিজিটাল ইনভয়েস PDF জেনারেটর এবং ডিলার লেজার (মোট বিল, ভেরিফাইড জমা, বর্তমান বাকি ও TrxID পেমেন্ট ভেরিফিকেশন)।
* **ধাপ ৫ (Cashback Wallet & Payout Approvals):** মেকানিক ও রিটেইলারদের রিওয়ার্ড ওয়ালেট (১ পয়েন্ট = ১ টাকা, সর্বনিম্ন ১০ পয়েন্ট), বিকাশ/নগদ/রকেটে উত্তোলন রিকোয়েস্ট (সাবমিট করার সাথে সাথে পয়েন্ট রিজার্ভ লক), ফাইন্যান্স ম্যানেজারের পেআউট অনুমোদন (`TrxID` সংরক্ষণ) এবং বাতিল করলে স্বয়ংক্রিয়ভাবে ইউজারের ওয়ালেটে পয়েন্ট রিফান্ড লজিক।
* **হাইব্রিড মনিটাইজেশন আপডেট (Hybrid SaaS Control):** Company Admin ড্যাশবোর্ডে `Upgrade Pro / QR` ডায়ালগ (Play Store থেকে ৩টি Pro প্যাকেজ কেনা অথবা ম্যানুয়াল টপ-আপের জন্য Company ID কপি করা) এবং Super Admin ড্যাশবোর্ডে সব কোম্পানির তালিকা ও `+500 / +2000 / +10000 / +50000` বা কাস্টম QR কোটা যোগ করার প্যানেল।

---

## ৫. প্রজেক্টের ফাইল কাঠামো (File Structure Map)
`app/src/main/java/com/ashis1952/supplyscan/` ডিরেক্টরির অধীনে থাকা প্রধান ফাইলসমূহ:

```text
com.ashis1952.supplyscan/
├── MainActivity.kt                          # অ্যাপ এন্ট্রি পয়েন্ট, সেশন চেক ও লগইন/ড্যাশবোর্ড রাউটিং
├── core/
│   ├── billing/
│   │   └── SaaSBillingManager.kt            # Google Play Billing 8.0.0 সাবস্ক্রিপশন ম্যানেজার
│   └── locale/
│       └── LanguageManager.kt               # বাংলা ও ইংরেজি ভাষা পরিবর্তন ও UI বাটন
├── data/
│   ├── model/
│   │   ├── Models.kt                        # UserRole, UserProfile, CompanyProfile, QrLifecycleStatus
│   │   ├── SupplyChainModels.kt             # ProductSku, QrUnitRecord, GlobalQrLookup, ScanResultOutcome
│   │   ├── OrderLedgerModels.kt             # B2BOrder, OrderItem, DealerPayment, OrderStatus
│   │   └── PayoutModels.kt                  # PayoutStatus, PayoutRequest
│   └── repository/
│       ├── AuthRepository.kt                # Auth, Company/Staff তৈরি, Super Admin কোম্পানি ও কোটা ম্যানেজমেন্ট
│       ├── SupplyChainRepository.kt         # SKU, Batch QR জেনারেশন ও রোল-ভিত্তিক QR স্ক্যান লজিক
│       ├── OrderLedgerRepository.kt         # B2B অর্ডার, অনুমোদন, ডিলার লেজার ও পেমেন্ট ভেরিফিকেশন
│       └── PayoutRepository.kt              # ক্যাশব্যাক উত্তোলন, TrxID পেআউট অনুমোদন ও অটো পয়েন্ট রিফান্ড
└── ui/
    ├── auth/
    │   └── AuthScreens.kt                   # Login, Company Owner Signup ও Field Partner Signup স্ক্রিন
    ├── dashboards/
    │   └── RoleDashboards.kt                # ৯টি রোলের ড্যাশবোর্ড রাউটার, Super Admin প্যানেল ও Pro Upgrade ডায়ালগ
    ├── production/
    │   ├── ProductCatalogScreen.kt          # প্রোডাক্ট SKU তৈরি ও তালিকা
    │   └── BatchQrGeneratorScreen.kt        # ব্যাচ QR জেনারেশন ও A4 স্টিকার PDF এক্সপোর্ট
    ├── scanner/
    │   └── QrScannerScreen.kt               # CameraX + ML Kit লাইভ QR স্ক্যানার ও এরিয়া লক ইনপুট
    ├── orders/
    │   ├── CreateB2BOrderScreen.kt          # ডিলার অর্ডার তৈরি ও ডিসকাউন্ট ক্যালকুলেশন
    │   ├── OrderManagementScreen.kt         # অর্ডার অনুমোদন, স্ট্যাটাস আপডেট ও A4 ইনভয়েস PDF
    │   └── DealerLedgerScreen.kt            # ডিলার লেজার, বাকি হিসাব ও পেমেন্ট ভেরিফিকেশন
    └── rewards/
        └── PayoutScreens.kt                 # RewardWalletScreen ও PayoutApprovalScreen
```

---

## ৬. Cloud Firestore ডাটাবেস স্কিমা (Firestore Collections)
* `users/{uid}`: ইউজারের নাম, ইমেইল, ফোন, `role`, `companyId`, `lastCompanyId`, `territoryId`, `rewardPoints`, `isActive`।
* `companies/{companyId}`: কোম্পানির নাম, ঠিকানা, BIN, `ownerUid`, `planId`, `subscriptionStatus`, `remainingQrQuota`।
  * `companies/{companyId}/products/{skuId}`: পণ্যের নাম, প্যাক সাইজ, মূল্য, `mechanicPoints`, `retailerPoints`।
  * `companies/{companyId}/qr_codes/{qrId}`: ইউনিক QR আইডি (`SS-XXXXXX-XXXXXXXXXX`), ব্যাচ নম্বর, `status`, `assignedDepot`, `assignedTerritory`, `redeemedByUid`।
  * `companies/{companyId}/orders/{orderId}`: ডিলার তথ্য, পণ্যের তালিকা, ডিসকাউন্ট, নেট বিল, স্ট্যাটাস।
  * `companies/{companyId}/payments/{paymentId}`: ডিলারের জমা দেওয়া পেমেন্ট ও `trxId`।
* `global_qr_lookup/{qrId}`: দ্রুত ক্রস-টেন্যান্ট রাউটিংয়ের জন্য `qrId` এবং `companyId` ম্যাপিং।
* `payout_requests/{requestId}`: মেকানিক/রিটেইলারের পেআউট রিকোয়েস্ট (`walletProvider`, `walletNumber`, `pointsRequested`, `amountBdt`, `status`, `paymentTrxId`)।
* `saas_plans/{planId}`: SaaS প্ল্যানের তথ্য।

---

## ৭. গুরুত্বপূর্ণ সেটআপ ও রিলিজ নোট (Deployment & Admin Guide)
1. **Super Admin অ্যাকাউন্ট তৈরি:** অ্যাপে সাধারণভাবে একটি অ্যাকাউন্ট সাইন-আপ করে **Firebase Console → Firestore Database → `users` → আপনার UID ডকুমেন্ট**-এ গিয়ে `role` ফিল্ডটি পরিবর্তন করে **`SUPER_ADMIN`** লিখে আপডেট করুন। এরপর অ্যাপে লগইন করলে সরাসরি Super Admin প্যানেল ওপেন হবে।
2. **Google Play Billing Subscription IDs:** প্লে কনসোলে সাবস্ক্রিপশন প্রোডাক্ট হিসেবে `saas_starter_monthly` (২,০০০ QR), `saas_growth_monthly` (১০,০০০ QR), এবং `saas_enterprise_monthly` (৫০,০০০ QR) যুক্ত করতে হবে।
3. **Direct APK Distribution:** প্লে স্টোর ছাড়া সরাসরি `.apk` শেয়ার করলে Billing ছাড়া বাকি সব ফিচার (QR জেনারেট/স্ক্যান, অর্ডার, লেজার, ক্যাশব্যাক ও Super Admin ম্যানুয়াল QR কোটা টপ-আপ) ১০০% কাজ করবে।

---

## ৮. পরবর্তী সম্ভাব্য উন্নয়ন পরিকল্পনা (Future Roadmap / Phase 6+)
নতুন সেশনে প্রয়োজন অনুযায়ী নিচের ফিচারগুলো যুক্ত করা যেতে পারে:
* [ ] **অ্যানালিটিক্স ও রিপোর্ট ড্যাশবোর্ড:** কোম্পানি অ্যাডমিন ও ফাইন্যান্স ম্যানেজারের জন্য মাসিক বিক্রয়, QR স্ক্যান এবং ক্যাশব্যাক খরচের চার্ট ও এক্সেল/PDF রিপোর্ট।
* [ ] **পুশ নোটিফিকেশন (FCM):** নতুন অর্ডার প্লেস, অর্ডার অনুমোদন, এরিয়া এনক্রোচমেন্ট অ্যালার্ট এবং ক্যাশব্যাক পেআউট সম্পন্ন হলে রিয়েল-টাইম নোটিফিকেশন।
* [ ] **ডিপো-টু-ডিপো স্টক ট্রান্সফার:** কেন্দ্রীয় ডিপো থেকে আঞ্চলিক ডিপোতে স্টক স্থানান্তরের আলাদা ট্র্যাকিং।
* [ ] **ডিলার রিটার্ন ও ড্যামেজ ম্যানেজমেন্ট:** নষ্ট বা মেয়াদোত্তীর্ণ পণ্যের QR বাতিল ও স্টক অ্যাডজাস্টমেন্ট।
