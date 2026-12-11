# Velorent — Vehicle Rental Android App & Backend

A dark-themed Android vehicle rental marketplace (`com.velorent.app`) with a Node.js + Express + MongoDB REST backend. Supports Renter & Host modes, live search & category filtering, daily/hourly pricing with GST, atomic booking conflict prevention, trip cancellation, profile editing, and password reset.

---

## Project Structure

- `app/` — Native Android app (Java, Material 3 Dark Theme, Retrofit 2, OkHttp, Glide)
- `backend/` — Express + MongoDB REST API (`server.js`) + automated API tests (`tests/api.test.js`)
- `docs/` — Dark-themed download website (`index.html` + `privacy.html`) ready for free hosting on GitHub Pages
- `PRIVACY_POLICY.md` — Privacy policy markdown
- `keystore.properties.example` — Template for release APK/AAB signing

---

## 1. Run Locally (Development)

### A. Backend (Node.js + MongoDB)
1. Install Node.js 18+ LTS and MongoDB locally (or use a free MongoDB Atlas cluster).
2. Create `backend/.env` from `backend/.env.example`:
   ```powershell
   cd backend
   copy .env.example .env
   npm install
   npm start
   ```
   On first run, the server seeds 6 demo vehicles automatically.
3. Run backend tests:
   ```powershell
   npm test
   ```

### B. Android App (Debug Build)
Debug builds connect automatically to `http://10.0.2.2:5000/` (Android Emulator → your PC localhost).
```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```
Output APK: `app/build/outputs/apk/debug/app-debug.apk`.

---

## 2. Deploy Backend to Public HTTPS (Required for Play Store)

Real Android phones downloaded from the Play Store cannot reach `10.0.2.2`. Host `backend/` on a public HTTPS provider before building your release AAB:

1. **Database:** Create a free cluster on [MongoDB Atlas](https://www.mongodb.com/atlas), add a database user, allow network access (`0.0.0.0/0`), and copy the `mongodb+srv://...` connection string.
2. **API Hosting (e.g., Render / Railway):**
   - Connect your GitHub repo and set **Root Directory** to `backend`.
   - Build Command: `npm install`
   - Start Command: `npm start`
   - Environment Variables:
     - `NODE_ENV=production`
     - `MONGO_URI=<your MongoDB Atlas URI>`
     - `JWT_SECRET=<random 32+ character secret>`
3. Copy your live HTTPS URL (e.g., `https://velorent-api.onrender.com/`) and set `VELORENT_PROD_BASE_URL` in `gradle.properties`.

---

## 3. Publish to GitHub

Before pushing, verify `.gitignore` excludes `local.properties`, `keystore.properties`, `*.jks`, `backend/.env`, `backend/node_modules/`, and `build/`.

```powershell
git init
git add .
git status   # Confirm no .env, keystore.properties, or .jks files appear!
git commit -m "Initial release-ready Velorent Android app and backend"
git branch -M main
git remote add origin https://github.com/<YOUR_USERNAME>/velorent.git
git push -u origin main
```

---

## 4. Free Website Distribution (GitHub Pages + Signed APK, \$0)

If you want anyone to download and install Velorent directly from your own website without paying the Google Play Store fee:

1. **Generate a Signing Keystore** (required — Android phones will reject unsigned release APKs):
   ```powershell
   keytool -genkey -v -keystore velorent-upload.jks -keyalg RSA -keysize 2048 -validity 10000 -alias velorent
   ```
2. **Configure `keystore.properties`** (never commit this file or `.jks` to Git):
   ```powershell
   copy keystore.properties.example keystore.properties
   ```
3. **Set Your Live HTTPS Backend URL** in `gradle.properties` (`VELORENT_PROD_BASE_URL`).
4. **Build the Signed Release APK** (websites distribute `.apk`, whereas Play Store uses `.aab`):
   ```powershell
   .\gradlew.bat :app:assembleRelease
   ```
   Output: `app/build/outputs/apk/release/app-release.apk`
5. **Host the Website for Free on GitHub Pages**:
   - Copy `app/build/outputs/apk/release/app-release.apk` to `docs/velorent-v1.0.0.apk` (or upload it to **GitHub Releases** and update the download `href` in `docs/index.html` to `https://github.com/<USERNAME>/velorent/releases/latest/download/velorent-v1.0.0.apk`).
   - Push to GitHub, then go to **Repo → Settings → Pages → Deploy from branch → `main` / `/docs`**.
   - Your public download site will be live at `https://<USERNAME>.github.io/velorent/`.

---

## 5. Optional: Upload to Google Play Store

1. **Generate an Upload Keystore** (keep this file safe and **never** commit it to Git):
   ```powershell
   keytool -genkey -v -keystore velorent-upload.jks -keyalg RSA -keysize 2048 -validity 10000 -alias velorent
   ```
2. **Configure Signing:**
   ```powershell
   copy keystore.properties.example keystore.properties
   ```
   Edit `keystore.properties` with your keystore passwords and alias.
3. **Set Production API URL:**
   Update `VELORENT_PROD_BASE_URL` in `gradle.properties` to your deployed HTTPS backend URL.
4. **Build the Signed App Bundle (`.aab`):**
   ```powershell
   .\gradlew.bat :app:bundleRelease
   ```
   Upload `app/build/outputs/bundle/release/app-release.aab` in **Google Play Console**.
5. **Play Console Checklist:**
   - Host `PRIVACY_POLICY.md` (e.g. via GitHub Pages) and paste its URL into Play Console → App Content → Privacy Policy.
   - Complete the **Data Safety** form (Account info: Name, Email, Phone; encrypted in transit over HTTPS).
   - Upload App Icon (512×512 PNG), Feature Graphic (1024×500 PNG), and at least 2 phone screenshots in dark mode.
   - Start with an **Internal Testing** track to verify real-device sign up, vehicle listing, and booking before promoting to **Production**.
