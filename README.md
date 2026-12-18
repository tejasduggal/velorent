# VELORENT — Full-Stack Dark-Theme Vehicle Rental App

Download the latest signed Android APK directly from the animated website:  
**[https://tejasduggal.github.io/velorent/](https://tejasduggal.github.io/velorent/)**

Live Serverless API (Vercel + MongoDB Atlas):  
**[https://velorent-five.vercel.app/](https://velorent-five.vercel.app/)**

---

## Features (`v1.4.0`)
- **Material 3 Dark Theme:** Enforced midnight-blue & neon-accent UI across every screen, dialog, date/time picker, and spinner.
- **Email OTP Sign-Up Verification:** 6-digit OTP sent via `nodemailer` SMTP with expiry & resend cooldown.
- **Payment Gateway:** Official **Razorpay Checkout** SDK (UPI, GPay, PhonePe, Cards, Netbanking) with server-side HMAC-SHA256 signature verification and Direct UPI fallback.
- **Host Mode Onboarding & Formalities:**
  - Mandatory live Camera / Gallery vehicle photo upload (`FileProvider` + compressed JPEG stored & served via `/api/vehicles/:id/image`)
  - Registration / Plate Number, RC & Active Insurance confirmation checkboxes
  - Availability Date & Time window pickers, booking mode selector (**Daily Only**, **Hourly Only**, or **Daily & Hourly**), exact host-set Daily/Hourly rates, and optional Refundable Security Deposit
  - City & Pickup Address with optional **GPS Auto-Fill** (`Geocoder`)
  - **Complete Ride & Two-Way Feedback:** Renters and hosts can complete confirmed rides, submit 1–5 star ratings + written feedback, and view verified host ratings & recent rider reviews on vehicle pages
  - **Pause / Mark Available, Incoming Bookings & Delete listing controls**
- **Renter Experience:**
  - Live search, category chips (`All`, `Sedan`, `SUV`, `Luxury`, `Compact`, `Electric`), pull-to-refresh
  - Schedule & booking-mode enforcement matching the host's exact time window and allowed rental mode
  - **Mandatory Renter ID Proof (`DL`, `Aadhaar`, or `PAN`)** with number validation + Camera/Gallery document photo upload prior to checkout
  - Pickup/Drop-off Date & Time selection, automatic 18% GST calculation, atomic double-booking lock, trip cancellation, and Edit Profile

---

## Repository Structure
- `app/` — Native Android app (`com.velorent.app`, Java, Retrofit 2, OkHttp, Glide, Razorpay SDK)
- `backend/` — Express + MongoDB REST API (`server.js`), Vercel serverless entry (`api/index.js`), and integration tests (`tests/api.test.js`)
- `docs/` — Animated GitHub Pages download site (`index.html`, `privacy.html`, `velorent-v1.4.0.apk`)
- `PRIVACY_POLICY.md` — App privacy policy
- `keystore.properties.example` — Release signing template (keep `keystore.properties` and `*.jks` out of Git)

---

## Backend Environment Variables (Vercel / `.env`)
See `backend/.env.example`:
- `NODE_ENV=production`
- `MONGO_URI` — MongoDB Atlas connection string
- `JWT_SECRET` — Random 32+ character JWT secret
- `SMTP_USER` / `SMTP_PASS` — Gmail + Google App Password for Email OTP
- `RAZORPAY_KEY_ID` / `RAZORPAY_KEY_SECRET` — Razorpay API keys (`rzp_test_...` or `rzp_live_...`)
- `MERCHANT_UPI_ID` *(optional)* — Fallback merchant UPI ID

---

## Local Development & Testing
```powershell
# Backend tests
cd backend
npm install
npm test

# Android unit tests + signed release APK
cd ..
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio1\jbr'
.\gradlew.bat :app:testDebugUnitTest :app:assembleRelease
```
