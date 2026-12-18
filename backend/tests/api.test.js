process.env.SKIP_DB_CONNECT = "1";
const test = require("node:test");
const assert = require("node:assert/strict");
const http = require("node:http");
const mongoose = require("mongoose");
const app = require("../server");
const { User, Vehicle, Booking, EmailOtp, Review } = app.models;

let server;
let baseUrl;
let lastSentOtp = null;

// Simple in-memory stores for fast, Mongo-free route integration testing
const users = [];
const vehicles = [];
const bookings = [];
const otps = [];
const reviews = [];

function makeId() {
  return new mongoose.Types.ObjectId().toString();
}

function wrapDoc(obj, store) {
  return {
    ...obj,
    save: async function () {
      const idx = store.findIndex((x) => x._id === this._id);
      if (idx >= 0) store[idx] = { ...this };
      return this;
    }
  };
}

function patchModels() {
  User.findOne = async (q) => {
    const found = users.find((u) => (!q.email || u.email === q.email));
    return found ? wrapDoc(found, users) : null;
  };
  User.create = async (doc) => {
    const u = { _id: makeId(), ...doc, createdAt: new Date() };
    users.push(u);
    return wrapDoc(u, users);
  };
  User.findById = (id) => ({
    select: async () => {
      const found = users.find((u) => u._id === String(id));
      if (!found) return null;
      const { password, ...rest } = found;
      return rest;
    }
  });
  User.findByIdAndUpdate = (id, update) => {
    const found = users.find((u) => u._id === String(id));
    let resObj = null;
    if (found) {
      Object.assign(found, update);
      const { password, ...rest } = found;
      resObj = rest;
    }
    const p = Promise.resolve(resObj);
    p.select = async () => resObj;
    return p;
  };

  Vehicle.find = (filter = {}) => ({
    sort: async () => vehicles.filter((v) => {
      if (filter.isAvailable !== undefined && v.isAvailable !== filter.isAvailable) return false;
      if (filter.category && v.category !== filter.category) return false;
      if (filter.hostId && String(v.hostId) !== String(filter.hostId)) return false;
      return true;
    })
  });
  Vehicle.findById = (id) => {
    const found = vehicles.find((v) => v._id === String(id)) || null;
    if (!found) {
      const p = Promise.resolve(null);
      p.select = async () => null;
      return p;
    }
    const p = Promise.resolve(found);
    p.select = async () => found;
    return p;
  };
  Vehicle.create = async (doc) => {
    const v = { _id: makeId(), isAvailable: true, ...doc, createdAt: new Date() };
    v.save = async function () {
      const idx = vehicles.findIndex((x) => x._id === this._id);
      if (idx >= 0) vehicles[idx] = { ...this };
      return this;
    };
    v.toObject = function () { return { ...this }; };
    vehicles.push(v);
    return v;
  };
  Vehicle.findOne = async (q) => {
    const found = vehicles.find(
      (v) => v._id === String(q._id) && String(v.hostId) === String(q.hostId)
    );
    return found ? wrapDoc(found, vehicles) : null;
  };
  Vehicle.findOneAndDelete = async (q) => {
    const idx = vehicles.findIndex(
      (v) => v._id === String(q._id) && String(v.hostId) === String(q.hostId)
    );
    if (idx < 0) return null;
    return vehicles.splice(idx, 1)[0];
  };
  Vehicle.findOneAndUpdate = async (q, update) => {
    const found = vehicles.find(
      (v) => v._id === String(q._id) && (q.isAvailable === undefined || v.isAvailable === q.isAvailable)
    );
    if (!found) return null;
    if (update.$set) Object.assign(found, update.$set);
    return found;
  };
  Vehicle.findByIdAndUpdate = async (id, update) => {
    const found = vehicles.find((v) => v._id === String(id));
    if (!found) return null;
    Object.assign(found, update);
    return found;
  };
  Vehicle.updateMany = async (filter, update) => {
    for (const v of vehicles) {
      if (!filter.hostId || String(v.hostId) === String(filter.hostId)) {
        Object.assign(v, update);
      }
    }
    return { acknowledged: true };
  };

  Booking.create = async (doc) => {
    const b = { _id: makeId(), ...doc, createdAt: new Date() };
    b.save = async function () {
      const idx = bookings.findIndex((x) => x._id === this._id);
      if (idx >= 0) bookings[idx] = { ...this };
      return this;
    };
    b.toObject = function () { return { ...this }; };
    bookings.push(b);
    return b;
  };
  Booking.findById = (id) => {
    const found = bookings.find((b) => b._id === String(id)) || null;
    if (!found) {
      const p = Promise.resolve(null);
      p.select = async () => null;
      return p;
    }
    const p = Promise.resolve(found);
    p.select = async () => found;
    return p;
  };
  Booking.find = (filter = {}) => ({
    sort: async () => bookings.filter((b) => {
      if (filter.userId) return String(b.userId) === String(filter.userId);
      if (Array.isArray(filter.$or)) {
        return filter.$or.some((cond) => {
          if (cond.hostId) return String(b.hostId) === String(cond.hostId);
          if (cond.vehicleId && cond.vehicleId.$in) {
            return cond.vehicleId.$in.map(String).includes(String(b.vehicleId));
          }
          return false;
        });
      }
      return true;
    })
  });
  Booking.findOne = async (q) => {
    const found = bookings.find(
      (b) => b._id === String(q._id) && String(b.userId) === String(q.userId)
    );
    return found ? wrapDoc(found, bookings) : null;
  };

  Review.create = async (doc) => {
    const r = { _id: makeId(), ...doc, createdAt: new Date() };
    reviews.push(r);
    return r;
  };
  Review.find = (filter = {}) => ({
    sort: async () => reviews.filter((r) => {
      if (filter.toUserId && String(r.toUserId) !== String(filter.toUserId)) return false;
      if (filter.role && r.role !== filter.role) return false;
      return true;
    }).reverse()
  });

  EmailOtp.findOne = async (q) => {
    const found = otps.find((o) => o.email === q.email);
    return found ? wrapDoc(found, otps) : null;
  };
  EmailOtp.findOneAndUpdate = async (q, update) => {
    const idx = otps.findIndex((o) => o.email === q.email);
    if (idx >= 0) {
      otps[idx] = { ...otps[idx], ...update };
      return wrapDoc(otps[idx], otps);
    }
    const created = { _id: makeId(), ...update };
    otps.push(created);
    return wrapDoc(created, otps);
  };
  EmailOtp.deleteOne = async (q) => {
    const idx = otps.findIndex((o) => o.email === q.email);
    if (idx >= 0) otps.splice(idx, 1);
  };
  app.sendOtpEmail = async (_to, _name, otp) => {
    lastSentOtp = otp;
  };
}

async function req(method, path, body, token) {
  const res = await fetch(baseUrl + path, {
    method,
    headers: {
      "Content-Type": "application/json",
      ...(token ? { Authorization: `Bearer ${token}` } : {})
    },
    body: body ? JSON.stringify(body) : undefined
  });
  const json = await res.json();
  return { status: res.status, json };
}

test.before(async () => {
  patchModels();
  server = http.createServer(app);
  await new Promise((resolve) => server.listen(0, "127.0.0.1", resolve));
  const addr = server.address();
  baseUrl = `http://127.0.0.1:${addr.port}`;
});

test.after(async () => {
  await new Promise((resolve) => server.close(resolve));
});

test("Health + Auth + Vehicle + Atomic Booking + Cancel end-to-end flow", async () => {
  // 1. Health check
  const health = await req("GET", "/health");
  assert.equal(health.status, 200);
  assert.equal(health.json.ok, true);

  // 2. Send Email OTP + Signup validation
  const otpRes = await req("POST", "/api/auth/send-otp", {
    name: "Aarav Mehta",
    email: "aarav@velorent.in"
  });
  assert.equal(otpRes.status, 200);
  assert.match(lastSentOtp, /^\d{6}$/);

  const wrongOtp = await req("POST", "/api/auth/signup", {
    name: "Aarav Mehta",
    email: "aarav@velorent.in",
    phone: "9876543210",
    password: "Password123",
    otp: "000000"
  });
  assert.equal(wrongOtp.status, 400);

  // 3. Signup success with verified OTP
  const signup = await req("POST", "/api/auth/signup", {
    name: "Aarav Mehta",
    email: "aarav@velorent.in",
    phone: "9876543210",
    password: "Password123",
    otp: lastSentOtp
  });
  assert.equal(signup.status, 201);
  assert.equal(signup.json.success, true);
  assert.ok(signup.json.user.token);

  const token = signup.json.user.token;

  // 4. Update profile
  const updated = await req("PUT", "/api/auth/me", {
    name: "Aarav M.",
    phone: "9876500000"
  }, token);
  assert.equal(updated.status, 200);
  assert.equal(updated.json.user.name, "Aarav M.");

  // 5. Host vehicle upload requires photo + formalities
  const noPhotoVehicle = await req("POST", "/api/vehicles", {
    name: "Hyundai Ioniq 5",
    model: "Ioniq 5 2024",
    category: "Electric",
    city: "Bangalore",
    pickupAddress: "Indiranagar 100ft Road",
    registrationNumber: "KA01EV1234",
    availableFrom: "15 Dec 2026, 09:00 AM",
    availableTo: "25 Dec 2026, 09:00 PM",
    rcVerified: true,
    insuranceValid: true,
    pricePerDay: 4200
  }, token);
  assert.equal(noPhotoVehicle.status, 400);

  const now = Date.now();
  const availFromMs = now + 10 * 60 * 1000;
  const availToMs = now + 4 * 24 * 60 * 60 * 1000;
  const validPhotoB64 = "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQEASABIAAD/";

  const createdVehicle = await req("POST", "/api/vehicles", {
    name: "Hyundai Ioniq 5",
    model: "Ioniq 5 2024",
    category: "Electric",
    fuelType: "Electric",
    seats: 5,
    transmission: "Automatic",
    city: "Bangalore",
    pickupAddress: "Indiranagar 100ft Road",
    registrationNumber: "KA01EV1234",
    availableFrom: "Today, 09:00 AM",
    availableTo: "+4 Days, 09:00 PM",
    availableFromMs: availFromMs,
    availableToMs: availToMs,
    allowedBookingType: "both",
    rcVerified: true,
    insuranceValid: true,
    pricePerDay: 4200,
    pricePerHour: 700,
    securityDeposit: 500,
    imageBase64: validPhotoB64
  }, token);
  assert.equal(createdVehicle.status, 201);
  const vehicleId = createdVehicle.json.vehicle._id;
  assert.ok(createdVehicle.json.vehicle.imageUrl.includes(`/api/vehicles/${vehicleId}/image`));

  // 5b. Host can list an hourly-only vehicle without daily rate
  const hourlyOnlyVehicle = await req("POST", "/api/vehicles", {
    name: "Tata Tiago EV",
    model: "Tiago XZ+ 2024",
    category: "Compact",
    city: "Bangalore",
    pickupAddress: "Koramangala",
    registrationNumber: "KA05EV9988",
    availableFrom: "Today, 09:00 AM",
    availableTo: "Today, 08:00 PM",
    availableFromMs: availFromMs,
    availableToMs: availFromMs + 8 * 60 * 60 * 1000,
    allowedBookingType: "hourly",
    rcVerified: true,
    insuranceValid: true,
    pricePerDay: 0,
    pricePerHour: 250,
    imageBase64: validPhotoB64
  }, token);
  assert.equal(hourlyOnlyVehicle.status, 201);
  const hourlyVehicleId = hourlyOnlyVehicle.json.vehicle._id;

  // Daily booking on hourly-only vehicle must be rejected
  const wrongModeOrder = await req("POST", "/api/payments/create-order", {
    vehicleId: hourlyVehicleId,
    durationType: "daily",
    pickupTimestampMs: availFromMs + 60000,
    dropoffTimestampMs: availFromMs + 2 * 60 * 60 * 1000,
    totalAmount: 1000,
    idProofType: "PAN",
    idProofNumber: "ABCDE1234F",
    hasIdProofPhoto: true
  }, token);
  assert.equal(wrongModeOrder.status, 400);

  // 5c. Vehicle image endpoint serves binary image
  const imgRes = await fetch(`${baseUrl}/api/vehicles/${vehicleId}/image`);
  assert.equal(imgRes.status, 200);
  assert.equal(imgRes.headers.get("content-type"), "image/jpeg");

  // 6. Public listing includes new vehicles
  const list1 = await req("GET", "/api/vehicles");
  assert.equal(list1.status, 200);
  assert.equal(list1.json.vehicles.length, 2);

  // 7. ID Proof format, schedule window & rate verification + Razorpay checkout
  const crypto = require("node:crypto");
  process.env.RAZORPAY_KEY_SECRET = "test_rzp_secret";

  const tripPickupMs = availFromMs + 30 * 60 * 1000;
  const tripDropoffMs = tripPickupMs + 24 * 60 * 60 * 1000;
  // Expected: 4200 + 18% GST (756) + 500 deposit = 5456
  const expectedTotal = 5456;

  // Invalid Aadhaar must fail
  const badAadhaar = await req("POST", "/api/payments/create-order", {
    vehicleId,
    durationType: "daily",
    durationUnits: 1,
    pickupTimestampMs: tripPickupMs,
    dropoffTimestampMs: tripDropoffMs,
    totalAmount: expectedTotal,
    idProofType: "Aadhaar",
    idProofNumber: "12345",
    hasIdProofPhoto: true
  }, token);
  assert.equal(badAadhaar.status, 400);

  // Out-of-schedule timestamp must fail
  const outOfWindow = await req("POST", "/api/payments/create-order", {
    vehicleId,
    durationType: "daily",
    durationUnits: 1,
    pickupTimestampMs: availToMs + 1000,
    dropoffTimestampMs: availToMs + 24 * 60 * 60 * 1000,
    totalAmount: expectedTotal,
    idProofType: "Aadhaar",
    idProofNumber: "123456789012",
    hasIdProofPhoto: true
  }, token);
  assert.equal(outOfWindow.status, 400);

  const orderRes = await req("POST", "/api/payments/create-order", {
    vehicleId,
    durationType: "daily",
    durationUnits: 1,
    pickupTimestampMs: tripPickupMs,
    dropoffTimestampMs: tripDropoffMs,
    totalAmount: expectedTotal,
    idProofType: "Aadhaar",
    idProofNumber: "123456789012",
    hasIdProofPhoto: true
  }, token);
  assert.equal(orderRes.status, 200);

  const badSig = await req("POST", "/api/payments/verify-and-book", {
    vehicleId,
    vehicleName: "Hyundai Ioniq 5",
    durationType: "daily",
    durationUnits: 1,
    pickupDate: "Today, 09:30 AM",
    dropoffDate: "Tomorrow, 09:30 AM",
    pickupTimestampMs: tripPickupMs,
    dropoffTimestampMs: tripDropoffMs,
    totalAmount: expectedTotal,
    paymentMethod: "Razorpay",
    idProofType: "Aadhaar",
    idProofNumber: "123456789012",
    idProofImageBase64: validPhotoB64,
    razorpayOrderId: "order_test_1",
    razorpayPaymentId: "pay_test_1",
    razorpaySignature: "invalid_sig"
  }, token);
  assert.equal(badSig.status, 400);

  const validSig = crypto
    .createHmac("sha256", "test_rzp_secret")
    .update("order_test_1|pay_test_1")
    .digest("hex");
  const book1 = await req("POST", "/api/payments/verify-and-book", {
    vehicleId,
    vehicleName: "Hyundai Ioniq 5",
    durationType: "daily",
    durationUnits: 1,
    pickupDate: "Today, 09:30 AM",
    dropoffDate: "Tomorrow, 09:30 AM",
    pickupTimestampMs: tripPickupMs,
    dropoffTimestampMs: tripDropoffMs,
    totalAmount: expectedTotal,
    paymentMethod: "Razorpay",
    idProofType: "Aadhaar",
    idProofNumber: "123456789012",
    idProofImageBase64: validPhotoB64,
    razorpayOrderId: "order_test_1",
    razorpayPaymentId: "pay_test_1",
    razorpaySignature: validSig
  }, token);
  assert.equal(book1.status, 201);
  assert.equal(book1.json.booking.paymentId, "pay_test_1");
  assert.equal(book1.json.booking.idProofType, "Aadhaar");
  assert.equal(book1.json.booking.idProofMasked, "XXXX XXXX 9012");
  const bookingId = book1.json.booking._id;

  // Protected ID proof endpoint returns 200 to authorized owner
  const idImgRes = await fetch(`${baseUrl}/api/bookings/${bookingId}/id-proof`, {
    headers: { Authorization: `Bearer ${token}` }
  });
  assert.equal(idImgRes.status, 200);

  // 8. Double-booking blocked with 409
  const book2 = await req("POST", "/api/bookings", {
    vehicleId,
    vehicleName: "Hyundai Ioniq 5",
    durationType: "daily",
    durationUnits: 1,
    pickupDate: "Today, 09:30 AM",
    dropoffDate: "Tomorrow, 09:30 AM",
    pickupTimestampMs: tripPickupMs,
    dropoffTimestampMs: tripDropoffMs,
    totalAmount: expectedTotal,
    paymentMethod: "UPI",
    idProofType: "PAN",
    idProofNumber: "ABCDE1234F",
    idProofImageBase64: validPhotoB64
  }, token);
  assert.equal(book2.status, 409);

  // 9. Cancel booking releases vehicle back to available
  const cancelled = await req("PATCH", `/api/bookings/${bookingId}/cancel`, {}, token);
  assert.equal(cancelled.status, 200);
  assert.equal(cancelled.json.booking.status, "cancelled");

  const list2 = await req("GET", "/api/vehicles");
  assert.equal(list2.json.vehicles.length, 2);
  const releasedVehicle = list2.json.vehicles.find((v) => v._id === vehicleId);
  assert.equal(releasedVehicle.isAvailable, true);

  // 10. Create a second user (Renter) to test Complete Ride + Bidirectional Feedback
  await req("POST", "/api/auth/send-otp", { name: "Riya Sharma", email: "riya@velorent.in" });
  const renterSignup = await req("POST", "/api/auth/signup", {
    name: "Riya Sharma",
    email: "riya@velorent.in",
    phone: "9811111111",
    password: "Password123",
    otp: lastSentOtp
  });
  assert.equal(renterSignup.status, 201);
  const renterToken = renterSignup.json.user.token;

  const renterOrder = await req("POST", "/api/payments/create-order", {
    vehicleId,
    durationType: "daily",
    durationUnits: 1,
    pickupTimestampMs: tripPickupMs,
    dropoffTimestampMs: tripDropoffMs,
    totalAmount: expectedTotal,
    idProofType: "PAN",
    idProofNumber: "ABCDE1234F",
    hasIdProofPhoto: true
  }, renterToken);
  assert.equal(renterOrder.status, 200);

  const renterBook = await req("POST", "/api/bookings", {
    vehicleId,
    vehicleName: "Hyundai Ioniq 5",
    durationType: "daily",
    durationUnits: 1,
    pickupDate: "Today, 09:30 AM",
    dropoffDate: "Tomorrow, 09:30 AM",
    pickupTimestampMs: tripPickupMs,
    dropoffTimestampMs: tripDropoffMs,
    totalAmount: expectedTotal,
    paymentMethod: "UPI",
    idProofType: "PAN",
    idProofNumber: "ABCDE1234F",
    idProofImageBase64: validPhotoB64
  }, renterToken);
  assert.equal(renterBook.status, 201);
  const completedBookingId = renterBook.json.booking._id;

  // Cannot leave feedback before completing the ride
  const earlyFeedback = await req("POST", `/api/bookings/${completedBookingId}/feedback`, {
    rating: 5,
    comment: "Too early"
  }, renterToken);
  assert.equal(earlyFeedback.status, 400);

  // Host can inspect incoming booking on their vehicle
  const hostBookings = await req("GET", "/api/bookings/host", null, token);
  assert.equal(hostBookings.status, 200);
  assert.ok(hostBookings.json.bookings.some((b) => b._id === completedBookingId));

  // Complete ride releases vehicle and unlocks feedback
  const completed = await req("PATCH", `/api/bookings/${completedBookingId}/complete`, {}, renterToken);
  assert.equal(completed.status, 200);
  assert.equal(completed.json.booking.status, "completed");

  const renterFeedback = await req("POST", `/api/bookings/${completedBookingId}/feedback`, {
    rating: 5,
    comment: "Super clean EV and smooth handover!"
  }, renterToken);
  assert.equal(renterFeedback.status, 201);
  assert.equal(renterFeedback.json.targetRating.ratingAverage, 5);
  assert.equal(renterFeedback.json.targetRating.ratingCount, 1);

  // Duplicate feedback blocked with 409
  const dupFeedback = await req("POST", `/api/bookings/${completedBookingId}/feedback`, {
    rating: 4,
    comment: "Duplicate"
  }, renterToken);
  assert.equal(dupFeedback.status, 409);

  // Host rates renter back
  const hostFeedback = await req("POST", `/api/bookings/${completedBookingId}/feedback`, {
    rating: 4,
    comment: "Punctual and careful driver"
  }, token);
  assert.equal(hostFeedback.status, 201);
  assert.equal(hostFeedback.json.targetRating.ratingAverage, 4);

  // Vehicle details include updated host rating & recent review
  const detail = await req("GET", `/api/vehicles/${vehicleId}`);
  assert.equal(detail.status, 200);
  assert.equal(detail.json.vehicle.hostRatingAverage, 5);
  assert.equal(detail.json.reviews.length, 1);

  // Renter profile reflects host feedback rating
  const renterMe = await req("GET", "/api/auth/me", null, renterToken);
  assert.equal(renterMe.status, 200);
  assert.equal(renterMe.json.user.ratingAverage, 4);
  assert.equal(renterMe.json.user.ratingCount, 1);

  // 11. Forgot password reset + login with new password
  const reset = await req("POST", "/api/auth/forgot-password", {
    email: "aarav@velorent.in",
    phone: "9876500000",
    newPassword: "NewPassword123"
  });
  assert.equal(reset.status, 200);

  const login = await req("POST", "/api/auth/login", {
    email: "aarav@velorent.in",
    password: "NewPassword123"
  });
  assert.equal(login.status, 200);
  assert.ok(login.json.user.token);
});
