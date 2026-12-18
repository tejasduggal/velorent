/**
 * Velorent Backend – Express + MongoDB REST API
 * Works locally (`npm start`), on Render, and as a Vercel Express / Serverless app.
 */

require("dotenv").config();
const crypto = require("crypto");
const express = require("express");
const mongoose = require("mongoose");
const bcrypt = require("bcryptjs");
const jwt = require("jsonwebtoken");
const cors = require("cors");
const nodemailer = require("nodemailer");

const app = express();
const PORT = process.env.PORT || 5000;
const JWT_SECRET = process.env.JWT_SECRET || "velorent_dev_secret_change_in_prod";
const MONGO_URI = process.env.MONGO_URI || "mongodb://127.0.0.1:27017/velorent";
const CORS_ORIGIN = process.env.CORS_ORIGIN || "*";

if (process.env.NODE_ENV === "production" && !process.env.JWT_SECRET) {
  console.warn("⚠️  WARNING: JWT_SECRET is not set in production environment!");
}

// ── Middleware ────────────────────────────────────────────────────────────────
app.use(cors({
  origin: CORS_ORIGIN === "*" ? "*" : CORS_ORIGIN.split(",").map((s) => s.trim())
}));
app.use(express.json({ limit: "4mb" }));

// ── Schemas & Models ──────────────────────────────────────────────────────────
const userSchema = new mongoose.Schema({
  name: { type: String, required: true, trim: true },
  email: { type: String, required: true, unique: true, lowercase: true, trim: true },
  phone: { type: String, required: true, trim: true },
  password: { type: String, required: true },
  ratingAverage: { type: Number, default: 0 },
  ratingCount: { type: Number, default: 0 },
  createdAt: { type: Date, default: Date.now }
});
const User = mongoose.models.User || mongoose.model("User", userSchema);

const emailOtpSchema = new mongoose.Schema({
  email: { type: String, required: true, unique: true, lowercase: true, trim: true },
  otpHash: { type: String, required: true },
  expiresAt: { type: Date, required: true },
  attempts: { type: Number, default: 0 },
  sentAt: { type: Date, default: Date.now }
});
const EmailOtp = mongoose.models.EmailOtp || mongoose.model("EmailOtp", emailOtpSchema);

const CATEGORY_DEFAULT_IMAGES = {
  Compact: "https://images.unsplash.com/photo-1541899481282-d53bffe3c35d?auto=format&fit=crop&w=900&q=80",
  SUV: "https://images.unsplash.com/photo-1519641471654-76ce0107ad1b?auto=format&fit=crop&w=900&q=80",
  Sedan: "https://images.unsplash.com/photo-1555215695-3004980ad54e?auto=format&fit=crop&w=900&q=80",
  Electric: "https://images.unsplash.com/photo-1560958089-b8a1929cea89?auto=format&fit=crop&w=900&q=80",
  Luxury: "https://images.unsplash.com/photo-1503376780353-7e6692767b70?auto=format&fit=crop&w=900&q=80"
};

const vehicleSchema = new mongoose.Schema({
  name: { type: String, required: true, trim: true },
  model: { type: String, required: true, trim: true },
  category: {
    type: String,
    required: true,
    enum: ["Sedan", "SUV", "Luxury", "Compact", "Electric"]
  },
  fuelType: { type: String, default: "Petrol", trim: true },
  seats: { type: Number, default: 5, min: 1, max: 16 },
  transmission: { type: String, default: "Manual", trim: true },
  mileage: { type: String, default: "N/A", trim: true },
  year: { type: Number, default: 2023 },
  city: { type: String, required: true, trim: true },
  pickupAddress: { type: String, default: "", trim: true },
  registrationNumber: { type: String, default: "", trim: true, uppercase: true },
  availableFrom: { type: String, default: "", trim: true },
  availableTo: { type: String, default: "", trim: true },
  availableFromMs: { type: Number, default: 0 },
  availableToMs: { type: Number, default: 0 },
  allowedBookingType: { type: String, enum: ["both", "daily", "hourly"], default: "both" },
  rcVerified: { type: Boolean, default: false },
  insuranceValid: { type: Boolean, default: false },
  description: { type: String, default: "", trim: true },
  pricePerDay: { type: Number, default: 0, min: 0 },
  pricePerHour: { type: Number, default: 0, min: 0 },
  securityDeposit: { type: Number, default: 0, min: 0 },
  imageUrl: { type: String, default: "", trim: true },
  imageData: { type: Buffer, select: false },
  imageContentType: { type: String, default: "image/jpeg" },
  isAvailable: { type: Boolean, default: true },
  hostId: { type: mongoose.Schema.Types.ObjectId, ref: "User", required: true },
  hostName: { type: String, default: "", trim: true },
  hostRatingAverage: { type: Number, default: 0 },
  hostRatingCount: { type: Number, default: 0 },
  createdAt: { type: Date, default: Date.now }
});
const Vehicle = mongoose.models.Vehicle || mongoose.model("Vehicle", vehicleSchema);

const bookingSchema = new mongoose.Schema({
  vehicleId: { type: mongoose.Schema.Types.ObjectId, ref: "Vehicle", required: true },
  vehicleName: { type: String, trim: true },
  vehicleCategory: { type: String, trim: true },
  vehicleCity: { type: String, trim: true },
  pickupAddress: { type: String, trim: true },
  driverLicense: { type: String, default: "", trim: true, uppercase: true },
  idProofType: { type: String, enum: ["DL", "Aadhaar", "PAN"], default: "DL" },
  idProofNumber: { type: String, default: "", trim: true },
  idProofMasked: { type: String, default: "", trim: true },
  idProofImageData: { type: Buffer, select: false },
  idProofContentType: { type: String, default: "image/jpeg" },
  idProofImageUrl: { type: String, default: "", trim: true },
  userId: { type: mongoose.Schema.Types.ObjectId, ref: "User", required: true },
  hostId: { type: mongoose.Schema.Types.ObjectId, ref: "User" },
  hostName: { type: String, default: "", trim: true },
  renterName: { type: String, default: "", trim: true },
  durationType: { type: String, enum: ["daily", "hourly"], required: true },
  pickupDate: { type: String, required: true, trim: true },
  dropoffDate: { type: String, required: true, trim: true },
  pickupTimestampMs: { type: Number, default: 0 },
  dropoffTimestampMs: { type: Number, default: 0 },
  rentalHours: { type: Number, default: 0 },
  securityDeposit: { type: Number, default: 0 },
  totalAmount: { type: Number, required: true, min: 1 },
  paymentMethod: { type: String, default: "UPI", trim: true },
  paymentStatus: { type: String, enum: ["paid", "pending", "demo"], default: "paid" },
  paymentId: { type: String, default: "", trim: true },
  orderId: { type: String, default: "", trim: true },
  status: { type: String, enum: ["confirmed", "completed", "cancelled"], default: "confirmed" },
  completedAt: { type: Date },
  renterRatedHost: { type: Boolean, default: false },
  hostRatedRenter: { type: Boolean, default: false },
  renterToHostRating: { type: Number, default: 0 },
  renterToHostComment: { type: String, default: "", trim: true },
  hostToRenterRating: { type: Number, default: 0 },
  hostToRenterComment: { type: String, default: "", trim: true },
  createdAt: { type: Date, default: Date.now }
});
const Booking = mongoose.models.Booking || mongoose.model("Booking", bookingSchema);

const reviewSchema = new mongoose.Schema({
  bookingId: { type: mongoose.Schema.Types.ObjectId, ref: "Booking", required: true },
  vehicleId: { type: mongoose.Schema.Types.ObjectId, ref: "Vehicle" },
  vehicleName: { type: String, default: "", trim: true },
  fromUserId: { type: mongoose.Schema.Types.ObjectId, ref: "User", required: true },
  fromUserName: { type: String, default: "", trim: true },
  toUserId: { type: mongoose.Schema.Types.ObjectId, ref: "User", required: true },
  toUserName: { type: String, default: "", trim: true },
  role: { type: String, enum: ["renter_to_host", "host_to_renter"], required: true },
  rating: { type: Number, required: true, min: 1, max: 5 },
  comment: { type: String, default: "", trim: true },
  createdAt: { type: Date, default: Date.now }
});
const Review = mongoose.models.Review || mongoose.model("Review", reviewSchema);

// ── Serverless-Safe Database Initialization ───────────────────────────────────
let dbInitPromise = null;
let lastDbError = null;
let seeded = false;

async function connectDb() {
  if (mongoose.connection.readyState === 1) return;
  await mongoose.connect(MONGO_URI, { serverSelectionTimeoutMS: 8000 });
  console.log("✅ MongoDB connected");
}

async function ensureDbReady() {
  if (mongoose.connection.readyState === 1 && seeded) return;
  if (!dbInitPromise) {
    dbInitPromise = connectDb()
      .then(async () => {
        lastDbError = null;
        if (!seeded) {
          await seedDemoVehicles();
          seeded = true;
        }
      })
      .catch((err) => {
        lastDbError = err.message;
        dbInitPromise = null;
        throw err;
      });
  }
  return dbInitPromise;
}

// Ensure DB is connected for all /api/* requests (skip in tests when models are mocked)
app.use("/api", async (req, res, next) => {
  if (process.env.SKIP_DB_CONNECT === "1") return next();
  try {
    await ensureDbReady();
    next();
  } catch (err) {
    res.status(503).json({
      success: false,
      message: "Database connection failed: " + err.message
    });
  }
});

// ── Helpers ───────────────────────────────────────────────────────────────────
function isValidEmail(email) {
  return typeof email === "string" && /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim());
}

function isValidObjectId(id) {
  return mongoose.Types.ObjectId.isValid(id);
}

const ALLOWED_BOOKING_TYPES = ["both", "daily", "hourly"];

function normalizeBookingType(val) {
  if (val === undefined || val === null || String(val).trim() === "") return "both";
  const clean = String(val).trim().toLowerCase();
  return ALLOWED_BOOKING_TYPES.includes(clean) ? clean : null;
}

function parseBase64Image(rawBase64, maxBytes = 2.5 * 1024 * 1024, label = "Image") {
  if (!rawBase64 || !String(rawBase64).trim()) {
    return { buffer: null, contentType: "image/jpeg", error: null };
  }
  let cleanB64 = String(rawBase64).trim();
  let contentType = "image/jpeg";
  const match = cleanB64.match(/^data:(image\/[a-zA-Z+.-]+);base64,(.+)$/);
  if (match) {
    contentType = match[1];
    cleanB64 = match[2];
  }
  const buffer = Buffer.from(cleanB64, "base64");
  if (!buffer.length || buffer.length > maxBytes) {
    return { buffer: null, contentType, error: `${label} must be non-empty and under 2.5 MB` };
  }
  return { buffer, contentType, error: null };
}

function normalizeIdProofType(rawType) {
  if (!rawType) return null;
  const s = String(rawType).trim().toLowerCase();
  if (s === "dl" || s.includes("driving") || s.includes("license")) return "DL";
  if (s === "aadhaar" || s === "aadhar" || s.includes("aadhaar") || s.includes("aadhar")) return "Aadhaar";
  if (s === "pan" || s.includes("pan card")) return "PAN";
  return null;
}

function validateAndFormatIdProof(rawType, rawNumber, legacyDriverLicense) {
  const type = normalizeIdProofType(rawType) || (legacyDriverLicense ? "DL" : null);
  const sourceNum = rawNumber !== undefined && rawNumber !== null && String(rawNumber).trim() !== ""
    ? String(rawNumber)
    : (legacyDriverLicense ? String(legacyDriverLicense) : "");

  if (!type) {
    return { valid: false, message: "Select a valid ID proof type (Driving License, Aadhaar, or PAN)" };
  }

  const clean = sourceNum.replace(/[\s-]+/g, "").toUpperCase();
  if (type === "Aadhaar") {
    if (!/^\d{12}$/.test(clean)) {
      return { valid: false, message: "Enter a valid 12-digit Aadhaar number" };
    }
    return { valid: true, type, cleanNumber: clean, masked: "XXXX XXXX " + clean.slice(-4) };
  }
  if (type === "PAN") {
    if (!/^[A-Z]{5}[0-9]{4}[A-Z]$/.test(clean)) {
      return { valid: false, message: "Enter a valid 10-character PAN number (e.g. ABCDE1234F)" };
    }
    return { valid: true, type, cleanNumber: clean, masked: "XXXXXX" + clean.slice(-4) };
  }

  // Driving License (DL)
  if (!/^(?=.*[A-Z])(?=.*\d)[A-Z0-9]{8,20}$/.test(clean)) {
    return { valid: false, message: "Enter a valid Driving License number (8-20 letters & digits)" };
  }
  const masked = clean.slice(0, 4) + "••••" + clean.slice(-4);
  return { valid: true, type, cleanNumber: clean, masked };
}

function validateBookingAgainstVehicle(vehicle, body) {
  const { durationType, pickupTimestampMs, dropoffTimestampMs, durationUnits, totalAmount } = body || {};
  if (durationType !== "daily" && durationType !== "hourly") {
    return { ok: false, status: 400, message: "Booking durationType must be daily or hourly" };
  }

  const allowed = normalizeBookingType(vehicle.allowedBookingType) || "both";
  if (allowed === "daily" && durationType !== "daily") {
    return { ok: false, status: 400, message: "Host allows Daily bookings only for this schedule." };
  }
  if (allowed === "hourly" && durationType !== "hourly") {
    return { ok: false, status: 400, message: "Host allows Hourly bookings only for this schedule." };
  }

  const rate = durationType === "daily" ? Number(vehicle.pricePerDay || 0) : Number(vehicle.pricePerHour || 0);
  if (!Number.isFinite(rate) || rate <= 0) {
    return { ok: false, status: 400, message: "Host has not set a rate for this booking mode." };
  }

  const pMs = Number(pickupTimestampMs || 0);
  const dMs = Number(dropoffTimestampMs || 0);
  const hasBoundedSchedule = Number(vehicle.availableFromMs || 0) > 0 && Number(vehicle.availableToMs || 0) > 0;

  if (hasBoundedSchedule && (!Number.isFinite(pMs) || !Number.isFinite(dMs) || pMs <= 0 || dMs <= 0)) {
    return { ok: false, status: 400, message: "Select pick-up and drop-off date & time within the host schedule." };
  }

  if (pMs > 0 || dMs > 0) {
    if (!Number.isFinite(pMs) || !Number.isFinite(dMs) || dMs <= pMs) {
      return { ok: false, status: 400, message: "Drop-off time must be after pick-up time." };
    }
    if (pMs < Date.now() - 10 * 60 * 1000) {
      return { ok: false, status: 400, message: "Pick-up time cannot be in the past." };
    }
    if (hasBoundedSchedule) {
      if (pMs < vehicle.availableFromMs || dMs > vehicle.availableToMs) {
        return {
          ok: false,
          status: 400,
          message: `Selected time must be within host window (${vehicle.availableFrom} to ${vehicle.availableTo}).`
        };
      }
    }
  }

  let units = Number(durationUnits || 0);
  if (pMs > 0 && dMs > pMs) {
    const computedUnits = durationType === "daily"
      ? Math.max(1, Math.floor((dMs - pMs) / (24 * 60 * 60 * 1000)))
      : Math.max(1, Math.round((dMs - pMs) / (60 * 60 * 1000)));
    if (units >= 1 && units !== computedUnits) {
      return { ok: false, status: 400, message: "Selected duration does not match pick-up/drop-off timestamps." };
    }
    units = computedUnits;
  } else if (!(units >= 1)) {
    units = 1;
  }

  const expectedBase = Math.round(units * rate);
  const expectedTax = Math.round(expectedBase * 0.18);
  const expectedDeposit = Math.max(0, Number(vehicle.securityDeposit || 0));
  const expectedTotal = expectedBase + expectedTax + expectedDeposit;

  if (!Number.isFinite(Number(totalAmount)) || Math.abs(Number(totalAmount) - expectedTotal) > 2) {
    return {
      ok: false,
      status: 400,
      message: `Amount mismatch: expected ₹${expectedTotal} based on host's set rates.`
    };
  }

  return { ok: true, units, expectedTotal, expectedDeposit };
}

function signToken(user) {
  return jwt.sign({ id: user._id.toString(), email: user.email }, JWT_SECRET, {
    expiresIn: "30d"
  });
}

function sanitizeUser(user, token) {
  const payload = {
    _id: user._id,
    name: user.name,
    email: user.email,
    phone: user.phone,
    ratingAverage: Number(user.ratingAverage || 0),
    ratingCount: Number(user.ratingCount || 0)
  };
  if (token) payload.token = token;
  return payload;
}

async function resolveBookingParticipant(booking, reqUserId) {
  const isRenter = String(booking.userId) === String(reqUserId);
  let hostId = booking.hostId ? String(booking.hostId) : null;
  let vehicle = null;
  if (!hostId && booking.vehicleId) {
    vehicle = await Vehicle.findById(booking.vehicleId);
    if (vehicle && vehicle.hostId) {
      hostId = String(vehicle.hostId);
    }
  }
  const isHost = Boolean(hostId && String(hostId) === String(reqUserId));
  return { isRenter, isHost, hostId, vehicle };
}

function authMiddleware(req, res, next) {
  const authHeader = req.headers["authorization"];
  if (!authHeader) {
    return res.status(401).json({ success: false, message: "No token provided" });
  }
  const token = authHeader.startsWith("Bearer ") ? authHeader.slice(7).trim() : authHeader.trim();
  if (!token) {
    return res.status(401).json({ success: false, message: "No token provided" });
  }
  try {
    req.user = jwt.verify(token, JWT_SECRET);
    next();
  } catch (err) {
    return res.status(401).json({ success: false, message: "Invalid or expired token" });
  }
}

// ── Health Routes ─────────────────────────────────────────────────────────────
app.get("/", (req, res) => {
  res.json({ ok: true, service: "velorent-api", version: "1.4.0" });
});

app.get("/health", async (req, res) => {
  if (process.env.SKIP_DB_CONNECT !== "1") {
    try {
      await ensureDbReady();
    } catch (_) {
      // Captured in lastDbError
    }
  }
  const states = ["disconnected", "connected", "connecting", "disconnecting"];
  const dbState = states[mongoose.connection.readyState] || "unknown";
  res.status(dbState === "connected" || process.env.SKIP_DB_CONNECT === "1" ? 200 : 503).json({
    ok: dbState === "connected" || process.env.SKIP_DB_CONNECT === "1",
    service: "velorent-api",
    dbState,
    ...(lastDbError ? { error: lastDbError } : {})
  });
});

// ── Email OTP Helper ──────────────────────────────────────────────────────────
function escapeHtml(str) {
  return String(str || "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;");
}

app.sendOtpEmail = async (toEmail, name, otp) => {
  const user = process.env.SMTP_USER;
  const pass = process.env.SMTP_PASS;
  if (!user || !pass) {
    const err = new Error("Email OTP service not configured. Add SMTP_USER and SMTP_PASS on the server.");
    err.statusCode = 503;
    throw err;
  }

  const port = Number(process.env.SMTP_PORT || 465);
  const transporter = nodemailer.createTransport({
    host: process.env.SMTP_HOST || "smtp.gmail.com",
    port,
    secure: port === 465,
    auth: { user, pass }
  });

  const safeName = escapeHtml(name || "Traveller");
  const from = process.env.SMTP_FROM || `Velorent <${user}>`;
  await transporter.sendMail({
    from,
    to: toEmail,
    subject: `${otp} is your Velorent verification code`,
    text: `Hi ${name || "Traveller"}, your Velorent verification code is ${otp}. It expires in 10 minutes.`,
    html: `
      <div style="background:#0A0E1A;color:#FFFFFF;font-family:Arial,sans-serif;padding:32px;border-radius:16px;max-width:480px;margin:0 auto;border:1px solid #253040;">
        <h2 style="margin:0 0 8px;letter-spacing:2px;">VELO<span style="color:#00B4FF;">RENT</span></h2>
        <p style="color:#B0BEC5;margin:0 0 20px;font-size:14px;">Hi ${safeName}, use this verification code to complete your sign up:</p>
        <div style="background:#1A2235;border:1px solid #00B4FF;border-radius:12px;padding:18px;text-align:center;font-size:32px;font-weight:bold;letter-spacing:8px;color:#00B4FF;margin-bottom:20px;">
          ${otp}
        </div>
        <p style="color:#78909C;font-size:12px;margin:0;">This code expires in 10 minutes. If you didn't request this, you can safely ignore this email.</p>
      </div>
    `
  });
};

// ── Auth Routes ───────────────────────────────────────────────────────────────
app.post("/api/auth/send-otp", async (req, res) => {
  try {
    const { name, email } = req.body || {};
    if (!email || !isValidEmail(email)) {
      return res.status(400).json({ success: false, message: "Enter a valid email address" });
    }

    const normalizedEmail = email.trim().toLowerCase();
    const existing = await User.findOne({ email: normalizedEmail });
    if (existing) {
      return res.status(409).json({ success: false, message: "Email already registered. Please log in." });
    }

    const prev = await EmailOtp.findOne({ email: normalizedEmail });
    if (prev && prev.sentAt && Date.now() - new Date(prev.sentAt).getTime() < 30 * 1000) {
      return res.status(429).json({
        success: false,
        message: "Please wait 30 seconds before requesting another OTP."
      });
    }

    const otp = String(crypto.randomInt(100000, 1000000));
    const otpHash = await bcrypt.hash(otp, 10);
    const expiresAt = new Date(Date.now() + 10 * 60 * 1000);

    await EmailOtp.findOneAndUpdate(
      { email: normalizedEmail },
      { email: normalizedEmail, otpHash, expiresAt, attempts: 0, sentAt: new Date() },
      { upsert: true, new: true }
    );

    await app.sendOtpEmail(normalizedEmail, name, otp);
    res.json({ success: true, message: "Verification code sent to " + normalizedEmail });
  } catch (err) {
    res.status(err.statusCode || 500).json({ success: false, message: err.message });
  }
});

app.post("/api/auth/signup", async (req, res) => {
  try {
    const { name, email, phone, password, otp } = req.body || {};
    if (!name || !email || !phone || !password || !otp) {
      return res.status(400).json({ success: false, message: "All fields including OTP are required" });
    }
    if (!isValidEmail(email)) {
      return res.status(400).json({ success: false, message: "Invalid email address" });
    }
    if (String(password).length < 6) {
      return res.status(400).json({ success: false, message: "Password must be at least 6 characters" });
    }

    const normalizedEmail = email.trim().toLowerCase();
    const existing = await User.findOne({ email: normalizedEmail });
    if (existing) {
      return res.status(409).json({ success: false, message: "Email already registered" });
    }

    const otpRecord = await EmailOtp.findOne({ email: normalizedEmail });
    if (!otpRecord) {
      return res.status(400).json({ success: false, message: "Please request an OTP first" });
    }
    if (new Date(otpRecord.expiresAt).getTime() < Date.now()) {
      await EmailOtp.deleteOne({ email: normalizedEmail });
      return res.status(400).json({ success: false, message: "OTP expired. Please request a new code." });
    }
    if ((otpRecord.attempts || 0) >= 5) {
      await EmailOtp.deleteOne({ email: normalizedEmail });
      return res.status(429).json({ success: false, message: "Too many wrong attempts. Request a new OTP." });
    }

    const otpOk = await bcrypt.compare(String(otp).trim(), otpRecord.otpHash);
    if (!otpOk) {
      otpRecord.attempts = (otpRecord.attempts || 0) + 1;
      await otpRecord.save();
      return res.status(400).json({ success: false, message: "Incorrect verification code" });
    }

    await EmailOtp.deleteOne({ email: normalizedEmail });

    const hashed = await bcrypt.hash(String(password), 10);
    const user = await User.create({
      name: name.trim(),
      email: normalizedEmail,
      phone: phone.trim(),
      password: hashed
    });
    const token = signToken(user);
    res.status(201).json({ success: true, user: sanitizeUser(user, token) });
  } catch (err) {
    res.status(500).json({ success: false, message: err.message });
  }
});

app.post("/api/auth/login", async (req, res) => {
  try {
    const { email, password } = req.body || {};
    if (!email || !password) {
      return res.status(400).json({ success: false, message: "Email and password required" });
    }

    const user = await User.findOne({ email: String(email).trim().toLowerCase() });
    if (!user) {
      return res.status(404).json({ success: false, message: "No account found with that email" });
    }

    const match = await bcrypt.compare(String(password), user.password);
    if (!match) {
      return res.status(401).json({ success: false, message: "Incorrect password" });
    }

    const token = signToken(user);
    res.json({ success: true, user: sanitizeUser(user, token) });
  } catch (err) {
    res.status(500).json({ success: false, message: err.message });
  }
});

app.post("/api/auth/forgot-password", async (req, res) => {
  try {
    const { email, phone, newPassword } = req.body || {};
    if (!email || !phone || !newPassword) {
      return res.status(400).json({
        success: false,
        message: "Email, phone number, and new password are required"
      });
    }
    if (String(newPassword).length < 6) {
      return res.status(400).json({
        success: false,
        message: "New password must be at least 6 characters"
      });
    }

    const user = await User.findOne({ email: String(email).trim().toLowerCase() });
    if (!user || user.phone.trim() !== String(phone).trim()) {
      return res.status(404).json({
        success: false,
        message: "Email and phone number do not match any account"
      });
    }

    user.password = await bcrypt.hash(String(newPassword), 10);
    await user.save();
    res.json({ success: true, message: "Password updated successfully. Please log in." });
  } catch (err) {
    res.status(500).json({ success: false, message: err.message });
  }
});

app.get("/api/auth/me", authMiddleware, async (req, res) => {
  try {
    const user = await User.findById(req.user.id).select("-password");
    if (!user) return res.status(404).json({ success: false, message: "User not found" });
    res.json({ success: true, user: sanitizeUser(user) });
  } catch (err) {
    res.status(500).json({ success: false, message: err.message });
  }
});

app.put("/api/auth/me", authMiddleware, async (req, res) => {
  try {
    const { name, phone } = req.body || {};
    if (!name || !phone) {
      return res.status(400).json({ success: false, message: "Name and phone are required" });
    }
    const user = await User.findByIdAndUpdate(
      req.user.id,
      { name: String(name).trim(), phone: String(phone).trim() },
      { new: true }
    ).select("-password");
    if (!user) return res.status(404).json({ success: false, message: "User not found" });
    res.json({ success: true, user: sanitizeUser(user) });
  } catch (err) {
    res.status(500).json({ success: false, message: err.message });
  }
});

// ── Vehicle Routes ────────────────────────────────────────────────────────────
app.get("/api/vehicles", async (req, res) => {
  try {
    const filter = {};
    if (req.query.includeBooked !== "true") {
      filter.isAvailable = true;
    }
    if (req.query.category && req.query.category !== "All") {
      filter.category = req.query.category;
    }
    if (req.query.city) {
      filter.city = new RegExp(String(req.query.city).trim(), "i");
    }
    if (req.query.q) {
      const regex = new RegExp(String(req.query.q).trim(), "i");
      filter.$or = [{ name: regex }, { model: regex }, { city: regex }, { category: regex }];
    }

    const vehicles = await Vehicle.find(filter).sort({ createdAt: -1 });
    res.json({ success: true, vehicles });
  } catch (err) {
    res.status(500).json({ success: false, message: err.message });
  }
});

app.get("/api/vehicles/host/mine", authMiddleware, async (req, res) => {
  try {
    const vehicles = await Vehicle.find({ hostId: req.user.id }).sort({ createdAt: -1 });
    res.json({ success: true, vehicles });
  } catch (err) {
    res.status(500).json({ success: false, message: err.message });
  }
});

app.get("/api/vehicles/:id/image", async (req, res) => {
  try {
    if (!isValidObjectId(req.params.id)) {
      return res.status(400).send("Invalid ID");
    }
    const vehicle = await Vehicle.findById(req.params.id).select("+imageData imageContentType");
    if (!vehicle || !vehicle.imageData) {
      return res.status(404).send("Image not found");
    }
    res.setHeader("Content-Type", vehicle.imageContentType || "image/jpeg");
    res.setHeader("Cache-Control", "public, max-age=86400");
    return res.send(vehicle.imageData);
  } catch (err) {
    return res.status(500).send(err.message);
  }
});

app.get("/api/vehicles/:id", async (req, res) => {
  try {
    if (!isValidObjectId(req.params.id)) {
      return res.status(400).json({ success: false, message: "Invalid vehicle ID" });
    }
    const vehicle = await Vehicle.findById(req.params.id);
    if (!vehicle) return res.status(404).json({ success: false, message: "Vehicle not found" });
    const vObj = vehicle.toObject ? vehicle.toObject() : { ...vehicle };
    if ((!vObj.hostName || !vObj.hostRatingCount) && vObj.hostId) {
      const host = await User.findById(vObj.hostId).select("-password");
      if (host) {
        if (!vObj.hostName) vObj.hostName = host.name;
        vObj.hostRatingAverage = Number(host.ratingAverage || 0);
        vObj.hostRatingCount = Number(host.ratingCount || 0);
      }
    }
    let reviews = [];
    if (vObj.hostId) {
      const list = await Review.find({ toUserId: vObj.hostId, role: "renter_to_host" }).sort({ createdAt: -1 });
      reviews = list.slice(0, 5);
    }
    res.json({ success: true, vehicle: vObj, reviews });
  } catch (err) {
    res.status(500).json({ success: false, message: err.message });
  }
});

app.post("/api/vehicles", authMiddleware, async (req, res) => {
  try {
    const {
      name, model, category, fuelType, seats, transmission,
      mileage, year, city, pickupAddress, registrationNumber,
      availableFrom, availableTo, availableFromMs, availableToMs,
      allowedBookingType, rcVerified, insuranceValid,
      description, pricePerDay, pricePerHour, securityDeposit,
      imageUrl, imageBase64
    } = req.body || {};

    const bookingModeExplicit = allowedBookingType !== undefined && String(allowedBookingType).trim() !== "";
    const normalizedMode = normalizeBookingType(allowedBookingType);
    if (!normalizedMode) {
      return res.status(400).json({
        success: false,
        message: "Booking type must be both, daily, or hourly"
      });
    }

    if (!name || !model || !category || !city || !pickupAddress || !registrationNumber || !availableFrom || !availableTo) {
      return res.status(400).json({
        success: false,
        message: "Required fields missing (name, model, category, city, pickup address, registration number, availability window)"
      });
    }
    if (!rcVerified || !insuranceValid) {
      return res.status(400).json({
        success: false,
        message: "Please confirm valid RC & active vehicle insurance formalities"
      });
    }

    const fromMs = Number(availableFromMs || 0);
    const toMs = Number(availableToMs || 0);
    if ((fromMs > 0 || toMs > 0) && (!Number.isFinite(fromMs) || !Number.isFinite(toMs) || toMs - fromMs < 60 * 60 * 1000)) {
      return res.status(400).json({
        success: false,
        message: "Availability end date/time must be at least 1 hour after start date/time"
      });
    }

    const parsedDay = Number(pricePerDay || 0);
    let parsedHour = Number(pricePerHour || 0);
    const parsedDeposit = Number(securityDeposit || 0);
    if (!Number.isFinite(parsedDeposit) || parsedDeposit < 0) {
      return res.status(400).json({ success: false, message: "Security deposit cannot be negative" });
    }

    if ((normalizedMode === "daily" || normalizedMode === "both") && (!Number.isFinite(parsedDay) || parsedDay <= 0)) {
      return res.status(400).json({ success: false, message: "Daily rate set by host must be greater than 0" });
    }
    if (normalizedMode === "hourly" && (!Number.isFinite(parsedHour) || parsedHour <= 0)) {
      return res.status(400).json({ success: false, message: "Hourly rate set by host must be greater than 0" });
    }
    if (normalizedMode === "both") {
      if (!Number.isFinite(parsedHour) || parsedHour <= 0) {
        if (bookingModeExplicit) {
          return res.status(400).json({ success: false, message: "Enter your Hourly rate or switch booking mode to Daily Only" });
        }
        parsedHour = Math.round(parsedDay / 6);
      }
    }

    const parsedPhoto = parseBase64Image(imageBase64, 2.5 * 1024 * 1024, "Vehicle photo");
    if (parsedPhoto.error) {
      return res.status(400).json({ success: false, message: parsedPhoto.error });
    }

    const explicitUrl = imageUrl ? String(imageUrl).trim() : "";
    if (!parsedPhoto.buffer && !explicitUrl) {
      return res.status(400).json({
        success: false,
        message: "Please capture or select a photo of your vehicle"
      });
    }

    const hostUser = await User.findById(req.user.id).select("-password");
    const vehicle = await Vehicle.create({
      name: String(name).trim(),
      model: String(model).trim(),
      category,
      fuelType: fuelType || "Petrol",
      seats: Number(seats) || 5,
      transmission: transmission || "Manual",
      mileage: mileage || "N/A",
      year: Number(year) || 2024,
      city: String(city).trim(),
      pickupAddress: String(pickupAddress).trim(),
      registrationNumber: String(registrationNumber).trim().toUpperCase(),
      availableFrom: String(availableFrom).trim(),
      availableTo: String(availableTo).trim(),
      availableFromMs: fromMs,
      availableToMs: toMs,
      allowedBookingType: normalizedMode,
      rcVerified: Boolean(rcVerified),
      insuranceValid: Boolean(insuranceValid),
      description: description ? String(description).trim() : "",
      pricePerDay: normalizedMode === "hourly" ? 0 : Math.round(parsedDay),
      pricePerHour: normalizedMode === "daily" ? 0 : Math.round(parsedHour),
      securityDeposit: Math.round(parsedDeposit),
      imageUrl: explicitUrl,
      ...(parsedPhoto.buffer ? { imageData: parsedPhoto.buffer, imageContentType: parsedPhoto.contentType } : {}),
      hostId: req.user.id,
      hostName: hostUser ? hostUser.name : "",
      hostRatingAverage: hostUser ? Number(hostUser.ratingAverage || 0) : 0,
      hostRatingCount: hostUser ? Number(hostUser.ratingCount || 0) : 0
    });

    if (parsedPhoto.buffer && !explicitUrl) {
      const proto = req.headers["x-forwarded-proto"] || req.protocol || "https";
      const host = req.get("host");
      vehicle.imageUrl = `${proto}://${host}/api/vehicles/${vehicle._id}/image`;
      await vehicle.save();
    }

    const cleanVehicle = vehicle.toObject ? vehicle.toObject() : { ...vehicle };
    delete cleanVehicle.imageData;
    res.status(201).json({ success: true, vehicle: cleanVehicle });
  } catch (err) {
    res.status(500).json({ success: false, message: err.message });
  }
});

app.patch("/api/vehicles/:id/toggle", authMiddleware, async (req, res) => {
  try {
    if (!isValidObjectId(req.params.id)) {
      return res.status(400).json({ success: false, message: "Invalid vehicle ID" });
    }
    const vehicle = await Vehicle.findOne({ _id: req.params.id, hostId: req.user.id });
    if (!vehicle) return res.status(404).json({ success: false, message: "Vehicle not found" });
    vehicle.isAvailable = !vehicle.isAvailable;
    await vehicle.save();
    res.json({ success: true, vehicle });
  } catch (err) {
    res.status(500).json({ success: false, message: err.message });
  }
});

app.delete("/api/vehicles/:id", authMiddleware, async (req, res) => {
  try {
    if (!isValidObjectId(req.params.id)) {
      return res.status(400).json({ success: false, message: "Invalid vehicle ID" });
    }
    const vehicle = await Vehicle.findOneAndDelete({ _id: req.params.id, hostId: req.user.id });
    if (!vehicle) return res.status(404).json({ success: false, message: "Vehicle not found" });
    res.json({ success: true, message: "Vehicle listing removed" });
  } catch (err) {
    res.status(500).json({ success: false, message: err.message });
  }
});

// ── Payment Gateway Routes (Razorpay + Direct UPI Fallback) ───────────────────
app.createRazorpayOrder = async (amountPaise, receipt) => {
  const keyId = process.env.RAZORPAY_KEY_ID;
  const keySecret = process.env.RAZORPAY_KEY_SECRET;
  if (!keyId || !keySecret) return null;

  const auth = Buffer.from(`${keyId}:${keySecret}`).toString("base64");
  const resp = await fetch("https://api.razorpay.com/v1/orders", {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      Authorization: `Basic ${auth}`
    },
    body: JSON.stringify({
      amount: amountPaise,
      currency: "INR",
      receipt,
      payment_capture: 1
    })
  });
  const data = await resp.json();
  if (!resp.ok) {
    throw new Error((data && data.error && data.error.description) || "Razorpay order creation failed");
  }
  return { keyId, orderId: data.id, amountPaise: data.amount, currency: data.currency };
};

app.get("/api/payments/config", (req, res) => {
  const configured = Boolean(process.env.RAZORPAY_KEY_ID && process.env.RAZORPAY_KEY_SECRET);
  res.json({
    success: true,
    razorpayEnabled: configured,
    keyId: configured ? process.env.RAZORPAY_KEY_ID : null,
    merchantUpiId: process.env.MERCHANT_UPI_ID || null,
    merchantName: "Velorent Rentals"
  });
});

app.post("/api/payments/create-order", authMiddleware, async (req, res) => {
  try {
    const {
      vehicleId, totalAmount, durationType, idProofType, idProofNumber,
      driverLicense, hasIdProofPhoto, idProofImageBase64
    } = req.body || {};
    if (!vehicleId || !totalAmount) {
      return res.status(400).json({ success: false, message: "Vehicle and amount are required" });
    }
    const idCheck = validateAndFormatIdProof(idProofType, idProofNumber, driverLicense);
    if (!idCheck.valid) {
      return res.status(400).json({ success: false, message: idCheck.message });
    }
    if (!hasIdProofPhoto && !(idProofImageBase64 && String(idProofImageBase64).trim())) {
      return res.status(400).json({ success: false, message: "Please capture or upload a photo of your DL, Aadhaar, or PAN card" });
    }
    if (!isValidObjectId(vehicleId)) {
      return res.status(400).json({ success: false, message: "Invalid vehicle ID" });
    }

    const vehicle = await Vehicle.findById(vehicleId);
    if (!vehicle) return res.status(404).json({ success: false, message: "Vehicle not found" });
    if (!vehicle.isAvailable) {
      return res.status(409).json({ success: false, message: "This vehicle is already booked" });
    }

    if (durationType) {
      const check = validateBookingAgainstVehicle(vehicle, req.body);
      if (!check.ok) {
        return res.status(check.status).json({ success: false, message: check.message });
      }
    }

    const amountPaise = Math.max(100, Math.round(Number(totalAmount) * 100));
    const rzpOrder = await app.createRazorpayOrder(amountPaise, "velo_" + Date.now());
    if (rzpOrder) {
      return res.json({
        success: true,
        gateway: "razorpay",
        keyId: rzpOrder.keyId,
        orderId: rzpOrder.orderId,
        amountPaise: rzpOrder.amountPaise,
        currency: rzpOrder.currency
      });
    }

    return res.json({
      success: true,
      gateway: "direct",
      keyId: null,
      orderId: "VELO_ORD_" + Date.now(),
      amountPaise,
      currency: "INR",
      merchantUpiId: process.env.MERCHANT_UPI_ID || null
    });
  } catch (err) {
    res.status(500).json({ success: false, message: err.message });
  }
});

async function finalizeBooking(req, res) {
  const {
    vehicleId, vehicleName, durationType,
    pickupDate, dropoffDate, pickupTimestampMs, dropoffTimestampMs, durationUnits,
    totalAmount, paymentMethod,
    driverLicense, idProofType, idProofNumber, idProofImageBase64,
    razorpayOrderId, razorpayPaymentId, razorpaySignature
  } = req.body || {};

  if (!vehicleId || !durationType || !pickupDate || !dropoffDate || !totalAmount) {
    return res.status(400).json({ success: false, message: "Missing booking fields" });
  }
  if (!isValidObjectId(vehicleId)) {
    return res.status(400).json({ success: false, message: "Invalid vehicle ID" });
  }

  const idCheck = validateAndFormatIdProof(idProofType, idProofNumber, driverLicense);
  if (!idCheck.valid) {
    return res.status(400).json({ success: false, message: idCheck.message });
  }
  const parsedIdPhoto = parseBase64Image(idProofImageBase64, 2.5 * 1024 * 1024, "ID proof photo");
  if (parsedIdPhoto.error) {
    return res.status(400).json({ success: false, message: parsedIdPhoto.error });
  }
  if (!parsedIdPhoto.buffer) {
    return res.status(400).json({ success: false, message: "Please attach a clear photo of your DL, Aadhaar, or PAN card" });
  }

  // Verify Razorpay HMAC signature whenever Razorpay credentials and signature are used
  const keySecret = process.env.RAZORPAY_KEY_SECRET;
  if (razorpaySignature) {
    if (!keySecret || !razorpayOrderId || !razorpayPaymentId) {
      return res.status(400).json({ success: false, message: "Incomplete payment verification payload" });
    }
    const expected = crypto
      .createHmac("sha256", keySecret)
      .update(`${razorpayOrderId}|${razorpayPaymentId}`)
      .digest("hex");
    const a = Buffer.from(expected, "utf8");
    const b = Buffer.from(String(razorpaySignature), "utf8");
    if (a.length !== b.length || !crypto.timingSafeEqual(a, b)) {
      return res.status(400).json({ success: false, message: "Payment signature verification failed" });
    }
  }

  // Check vehicle rules/rates/schedule before atomically claiming availability
  const candidate = await Vehicle.findById(vehicleId);
  if (!candidate) {
    return res.status(404).json({ success: false, message: "Vehicle not found" });
  }
  if (!candidate.isAvailable) {
    return res.status(409).json({ success: false, message: "This vehicle was just booked by someone else" });
  }
  const ruleCheck = validateBookingAgainstVehicle(candidate, {
    durationType,
    pickupTimestampMs,
    dropoffTimestampMs,
    durationUnits,
    totalAmount
  });
  if (!ruleCheck.ok) {
    return res.status(ruleCheck.status).json({ success: false, message: ruleCheck.message });
  }

  const vehicle = await Vehicle.findOneAndUpdate(
    { _id: vehicleId, isAvailable: true },
    { $set: { isAvailable: false } },
    { new: true }
  );
  if (!vehicle) {
    return res.status(409).json({
      success: false,
      message: "This vehicle was just booked by someone else"
    });
  }

  const [renterUser, hostUser] = await Promise.all([
    User.findById(req.user.id).select("-password"),
    vehicle.hostId ? User.findById(vehicle.hostId).select("-password") : Promise.resolve(null)
  ]);

  const booking = await Booking.create({
    vehicleId: vehicle._id,
    vehicleName: vehicleName || vehicle.name,
    vehicleCategory: vehicle.category,
    vehicleCity: vehicle.city,
    pickupAddress: vehicle.pickupAddress || vehicle.city,
    driverLicense: idCheck.type === "DL" ? idCheck.masked : "",
    idProofType: idCheck.type,
    idProofNumber: idCheck.masked,
    idProofMasked: idCheck.masked,
    idProofImageData: parsedIdPhoto.buffer,
    idProofContentType: parsedIdPhoto.contentType,
    userId: req.user.id,
    hostId: vehicle.hostId,
    hostName: hostUser ? hostUser.name : (vehicle.hostName || "Vehicle Host"),
    renterName: renterUser ? renterUser.name : "Renter",
    durationType,
    pickupDate,
    dropoffDate,
    pickupTimestampMs: Number(pickupTimestampMs || 0),
    dropoffTimestampMs: Number(dropoffTimestampMs || 0),
    rentalHours: durationType === "hourly" ? ruleCheck.units : 0,
    securityDeposit: ruleCheck.expectedDeposit,
    totalAmount: ruleCheck.expectedTotal,
    paymentMethod: paymentMethod || (razorpayPaymentId ? "Razorpay" : "UPI"),
    paymentStatus: "paid",
    paymentId: razorpayPaymentId || ("TXN_" + Date.now()),
    orderId: razorpayOrderId || "",
    status: "confirmed"
  });

  const proto = req.headers["x-forwarded-proto"] || req.protocol || "https";
  const host = req.get("host");
  if (host && booking._id) {
    booking.idProofImageUrl = `${proto}://${host}/api/bookings/${booking._id}/id-proof`;
    await booking.save();
  }

  const cleanBooking = booking.toObject ? booking.toObject() : { ...booking };
  delete cleanBooking.idProofImageData;
  return res.status(201).json({ success: true, booking: cleanBooking });
}

// ── Booking Routes ────────────────────────────────────────────────────────────
app.post("/api/payments/verify-and-book", authMiddleware, async (req, res) => {
  try {
    return await finalizeBooking(req, res);
  } catch (err) {
    return res.status(500).json({ success: false, message: err.message });
  }
});

app.post("/api/bookings", authMiddleware, async (req, res) => {
  try {
    return await finalizeBooking(req, res);
  } catch (err) {
    return res.status(500).json({ success: false, message: err.message });
  }
});

app.get("/api/bookings/user", authMiddleware, async (req, res) => {
  try {
    const bookings = await Booking.find({ userId: req.user.id }).sort({ createdAt: -1 });
    res.json({ success: true, bookings });
  } catch (err) {
    res.status(500).json({ success: false, message: err.message });
  }
});

app.get("/api/bookings/host", authMiddleware, async (req, res) => {
  try {
    const myVehicles = await Vehicle.find({ hostId: req.user.id }).sort({ createdAt: -1 });
    const myVehicleIds = myVehicles.map((v) => v._id);
    const bookings = await Booking.find({
      $or: [
        { hostId: req.user.id },
        ...(myVehicleIds.length ? [{ vehicleId: { $in: myVehicleIds } }] : [])
      ]
    }).sort({ createdAt: -1 });
    res.json({ success: true, bookings });
  } catch (err) {
    res.status(500).json({ success: false, message: err.message });
  }
});

app.get("/api/bookings/:id/id-proof", authMiddleware, async (req, res) => {
  try {
    if (!isValidObjectId(req.params.id)) {
      return res.status(400).send("Invalid ID");
    }
    const booking = await Booking.findById(req.params.id).select("+idProofImageData idProofContentType userId vehicleId");
    if (!booking || !booking.idProofImageData) {
      return res.status(404).send("ID proof image not found");
    }
    let isAuthorized = String(booking.userId) === String(req.user.id);
    if (!isAuthorized && booking.vehicleId) {
      const vehicle = await Vehicle.findById(booking.vehicleId);
      if (vehicle && String(vehicle.hostId) === String(req.user.id)) {
        isAuthorized = true;
      }
    }
    if (!isAuthorized) {
      return res.status(403).send("Forbidden");
    }
    res.setHeader("Content-Type", booking.idProofContentType || "image/jpeg");
    res.setHeader("Cache-Control", "private, max-age=300");
    return res.send(booking.idProofImageData);
  } catch (err) {
    return res.status(500).send(err.message);
  }
});

app.patch("/api/bookings/:id/cancel", authMiddleware, async (req, res) => {
  try {
    if (!isValidObjectId(req.params.id)) {
      return res.status(400).json({ success: false, message: "Invalid booking ID" });
    }
    const booking = await Booking.findOne({ _id: req.params.id, userId: req.user.id });
    if (!booking) return res.status(404).json({ success: false, message: "Booking not found" });
    if (booking.status === "cancelled") {
      return res.status(400).json({ success: false, message: "Booking is already cancelled" });
    }
    if (booking.status === "completed") {
      return res.status(400).json({ success: false, message: "Completed rides cannot be cancelled" });
    }

    booking.status = "cancelled";
    await booking.save();

    if (booking.vehicleId) {
      await Vehicle.findByIdAndUpdate(booking.vehicleId, { isAvailable: true });
    }

    res.json({ success: true, booking });
  } catch (err) {
    res.status(500).json({ success: false, message: err.message });
  }
});

app.patch("/api/bookings/:id/complete", authMiddleware, async (req, res) => {
  try {
    if (!isValidObjectId(req.params.id)) {
      return res.status(400).json({ success: false, message: "Invalid booking ID" });
    }
    const booking = await Booking.findById(req.params.id);
    if (!booking) return res.status(404).json({ success: false, message: "Booking not found" });

    const { isRenter, isHost, hostId } = await resolveBookingParticipant(booking, req.user.id);
    if (!isRenter && !isHost) {
      return res.status(403).json({ success: false, message: "Not authorized to complete this ride" });
    }
    if (booking.status === "cancelled") {
      return res.status(400).json({ success: false, message: "Cancelled booking cannot be completed" });
    }
    if (booking.status === "completed") {
      return res.status(400).json({ success: false, message: "Ride is already completed" });
    }

    if (!booking.hostId && hostId) booking.hostId = hostId;
    booking.status = "completed";
    booking.completedAt = new Date();
    await booking.save();

    if (booking.vehicleId) {
      await Vehicle.findByIdAndUpdate(booking.vehicleId, { isAvailable: true });
    }

    res.json({ success: true, booking });
  } catch (err) {
    res.status(500).json({ success: false, message: err.message });
  }
});

app.post("/api/bookings/:id/feedback", authMiddleware, async (req, res) => {
  try {
    if (!isValidObjectId(req.params.id)) {
      return res.status(400).json({ success: false, message: "Invalid booking ID" });
    }
    const { rating, comment, role: requestedRole } = req.body || {};
    const parsedRating = Number(rating);
    if (!Number.isFinite(parsedRating) || parsedRating < 1 || parsedRating > 5) {
      return res.status(400).json({ success: false, message: "Rating must be between 1 and 5 stars" });
    }
    const roundedRating = Math.round(parsedRating);
    const cleanComment = String(comment || "").trim().slice(0, 500);

    const booking = await Booking.findById(req.params.id);
    if (!booking) return res.status(404).json({ success: false, message: "Booking not found" });
    if (booking.status !== "completed") {
      return res.status(400).json({ success: false, message: "Complete the ride before submitting feedback" });
    }

    const { isRenter, isHost, hostId } = await resolveBookingParticipant(booking, req.user.id);
    if (!isRenter && !isHost) {
      return res.status(403).json({ success: false, message: "Not authorized to submit feedback for this ride" });
    }

    let role;
    if (isRenter && isHost) {
      role = requestedRole === "host_to_renter" ? "host_to_renter" : "renter_to_host";
    } else {
      role = isRenter ? "renter_to_host" : "host_to_renter";
    }

    if (role === "renter_to_host" && booking.renterRatedHost) {
      return res.status(409).json({ success: false, message: "You already rated this host for this ride" });
    }
    if (role === "host_to_renter" && booking.hostRatedRenter) {
      return res.status(409).json({ success: false, message: "You already rated this renter for this ride" });
    }

    const targetId = role === "renter_to_host" ? (hostId || booking.hostId) : booking.userId;
    if (!targetId) {
      return res.status(400).json({ success: false, message: "Target user could not be identified for feedback" });
    }

    const [fromUser, toUser] = await Promise.all([
      User.findById(req.user.id).select("-password"),
      User.findById(targetId).select("-password")
    ]);

    const review = await Review.create({
      bookingId: booking._id,
      vehicleId: booking.vehicleId,
      vehicleName: booking.vehicleName || "",
      fromUserId: req.user.id,
      fromUserName: fromUser ? fromUser.name : "Velorent Member",
      toUserId: targetId,
      toUserName: toUser ? toUser.name : (role === "renter_to_host" ? "Host" : "Renter"),
      role,
      rating: roundedRating,
      comment: cleanComment
    });

    if (role === "renter_to_host") {
      booking.renterRatedHost = true;
      booking.renterToHostRating = roundedRating;
      booking.renterToHostComment = cleanComment;
    } else {
      booking.hostRatedRenter = true;
      booking.hostToRenterRating = roundedRating;
      booking.hostToRenterComment = cleanComment;
    }
    await booking.save();

    // Recalculate target user's average rating and sync vehicle cards if target is a host
    const allReviews = await Review.find({ toUserId: targetId }).sort({ createdAt: -1 });
    const count = allReviews.length;
    const sum = allReviews.reduce((acc, item) => acc + Number(item.rating || 0), 0);
    const avg = count > 0 ? Math.round((sum / count) * 10) / 10 : 0;

    await User.findByIdAndUpdate(targetId, { ratingAverage: avg, ratingCount: count });
    await Vehicle.updateMany({ hostId: targetId }, { hostRatingAverage: avg, hostRatingCount: count });

    res.status(201).json({
      success: true,
      booking,
      review,
      targetRating: { ratingAverage: avg, ratingCount: count }
    });
  } catch (err) {
    res.status(500).json({ success: false, message: err.message });
  }
});

app.get("/api/reviews/user/:userId", async (req, res) => {
  try {
    if (!isValidObjectId(req.params.userId)) {
      return res.status(400).json({ success: false, message: "Invalid user ID" });
    }
    const [targetUser, reviews] = await Promise.all([
      User.findById(req.params.userId).select("-password"),
      Review.find({ toUserId: req.params.userId }).sort({ createdAt: -1 })
    ]);
    res.json({
      success: true,
      ratingAverage: targetUser ? Number(targetUser.ratingAverage || 0) : 0,
      ratingCount: targetUser ? Number(targetUser.ratingCount || 0) : reviews.length,
      reviews: reviews.slice(0, 20)
    });
  } catch (err) {
    res.status(500).json({ success: false, message: err.message });
  }
});

// ── Seed Demo Data (first run) ────────────────────────────────────────────────
async function seedDemoVehicles() {
  const count = await Vehicle.countDocuments();
  if (count > 0) return;

  const systemUser =
    (await User.findOne({ email: "host@velorent.in" })) ||
    (await User.create({
      name: "Velorent Fleet Host",
      email: "host@velorent.in",
      phone: "9999999999",
      password: await bcrypt.hash("Demo@123", 10)
    }));

  const demos = [
    {
      name: "Maruti Swift",
      model: "Swift VXI 2023",
      category: "Compact",
      fuelType: "Petrol",
      seats: 5,
      transmission: "Manual",
      mileage: "22 km/l",
      year: 2023,
      city: "Mumbai",
      description: "Peppy, fuel-efficient hatchback ideal for daily city commutes.",
      pricePerDay: 900,
      pricePerHour: 150,
      imageUrl: CATEGORY_DEFAULT_IMAGES.Compact
    },
    {
      name: "Hyundai Creta",
      model: "Creta SX 2022",
      category: "SUV",
      fuelType: "Diesel",
      seats: 5,
      transmission: "Automatic",
      mileage: "17 km/l",
      year: 2022,
      city: "Delhi",
      description: "Spacious mid-size SUV with panoramic sunroof and highway comfort.",
      pricePerDay: 1800,
      pricePerHour: 300,
      imageUrl: CATEGORY_DEFAULT_IMAGES.SUV
    },
    {
      name: "Honda City",
      model: "City ZX 2023",
      category: "Sedan",
      fuelType: "Petrol",
      seats: 5,
      transmission: "Automatic",
      mileage: "18 km/l",
      year: 2023,
      city: "Bangalore",
      description: "Refined executive sedan with smooth CVT and generous legroom.",
      pricePerDay: 1400,
      pricePerHour: 220,
      imageUrl: CATEGORY_DEFAULT_IMAGES.Sedan
    },
    {
      name: "Tata Nexon EV",
      model: "Nexon EV Prime",
      category: "Electric",
      fuelType: "Electric",
      seats: 5,
      transmission: "Automatic",
      mileage: "312 km range",
      year: 2023,
      city: "Pune",
      description: "Silent zero-emission electric SUV with fast-charging support.",
      pricePerDay: 1600,
      pricePerHour: 260,
      imageUrl: CATEGORY_DEFAULT_IMAGES.Electric
    },
    {
      name: "Mercedes C-Class",
      model: "C 200 2022",
      category: "Luxury",
      fuelType: "Petrol",
      seats: 5,
      transmission: "Automatic",
      mileage: "14 km/l",
      year: 2022,
      city: "Mumbai",
      description: "Executive luxury sedan with ambient lighting and premium cabin.",
      pricePerDay: 7000,
      pricePerHour: 1200,
      imageUrl: CATEGORY_DEFAULT_IMAGES.Luxury
    },
    {
      name: "Toyota Fortuner",
      model: "Fortuner Legender",
      category: "SUV",
      fuelType: "Diesel",
      seats: 7,
      transmission: "Automatic",
      mileage: "12 km/l",
      year: 2022,
      city: "Hyderabad",
      description: "Commanding 7-seater 4x2 SUV built for long family road trips.",
      pricePerDay: 3500,
      pricePerHour: 600,
      imageUrl: CATEGORY_DEFAULT_IMAGES.SUV
    }
  ];

  for (const d of demos) {
    await Vehicle.create({
      ...d,
      pickupAddress: `${d.city} Central Hub`,
      registrationNumber: "VL-DEMO-001",
      availableFrom: "Today, 06:00 AM",
      availableTo: "Open Availability",
      availableFromMs: 0,
      availableToMs: 0,
      allowedBookingType: "both",
      securityDeposit: 0,
      rcVerified: true,
      insuranceValid: true,
      hostId: systemUser._id,
      hostName: systemUser.name,
      hostRatingAverage: Number(systemUser.ratingAverage || 0),
      hostRatingCount: Number(systemUser.ratingCount || 0),
      isAvailable: true
    });
  }
  console.log("✅ Demo vehicles seeded");
}

if (require.main === module) {
  ensureDbReady()
    .then(() => {
      app.listen(PORT, () => {
        console.log(`🚗 Velorent server running on http://localhost:${PORT}`);
      });
    })
    .catch((err) => {
      console.error("❌ Failed to start server:", err);
      process.exit(1);
    });
}

// Export Express `app` as default so Vercel Express runtime invokes it directly
app.connectDb = connectDb;
app.seedDemoVehicles = seedDemoVehicles;
app.models = { User, Vehicle, Booking, EmailOtp, Review };
module.exports = app;
