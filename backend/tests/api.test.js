process.env.SKIP_DB_CONNECT = "1";
const test = require("node:test");
const assert = require("node:assert/strict");
const http = require("node:http");
const mongoose = require("mongoose");
const app = require("../server");
const { User, Vehicle, Booking, EmailOtp } = app.models;

let server;
let baseUrl;
let lastSentOtp = null;

// Simple in-memory stores for fast, Mongo-free route integration testing
const users = [];
const vehicles = [];
const bookings = [];
const otps = [];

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
  User.findByIdAndUpdate = (id, update) => ({
    select: async () => {
      const found = users.find((u) => u._id === String(id));
      if (!found) return null;
      Object.assign(found, update);
      const { password, ...rest } = found;
      return rest;
    }
  });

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

  Booking.create = async (doc) => {
    const b = { _id: makeId(), ...doc, createdAt: new Date() };
    bookings.push(b);
    return b;
  };
  Booking.find = (filter = {}) => ({
    sort: async () => bookings.filter((b) => String(b.userId) === String(filter.userId))
  });
  Booking.findOne = async (q) => {
    const found = bookings.find(
      (b) => b._id === String(q._id) && String(b.userId) === String(q.userId)
    );
    return found ? wrapDoc(found, bookings) : null;
  };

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
    availableFrom: "15 Dec 2026, 09:00 AM",
    availableTo: "25 Dec 2026, 09:00 PM",
    rcVerified: true,
    insuranceValid: true,
    pricePerDay: 4200,
    pricePerHour: 700,
    imageBase64: "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQEASABIAAD/"
  }, token);
  assert.equal(createdVehicle.status, 201);
  const vehicleId = createdVehicle.json.vehicle._id;
  assert.ok(createdVehicle.json.vehicle.imageUrl.includes(`/api/vehicles/${vehicleId}/image`));

  // 5b. Vehicle image endpoint serves binary image
  const imgRes = await fetch(`${baseUrl}/api/vehicles/${vehicleId}/image`);
  assert.equal(imgRes.status, 200);
  assert.equal(imgRes.headers.get("content-type"), "image/jpeg");

  // 6. Public listing includes new vehicle
  const list1 = await req("GET", "/api/vehicles");
  assert.equal(list1.status, 200);
  assert.equal(list1.json.vehicles.length, 1);

  // 7. Payment order + Razorpay signature verification booking
  const crypto = require("node:crypto");
  process.env.RAZORPAY_KEY_SECRET = "test_rzp_secret";
  const orderRes = await req("POST", "/api/payments/create-order", {
    vehicleId,
    totalAmount: 4956,
    driverLicense: "KA0120200012345"
  }, token);
  assert.equal(orderRes.status, 200);

  const badSig = await req("POST", "/api/payments/verify-and-book", {
    vehicleId,
    vehicleName: "Hyundai Ioniq 5",
    durationType: "daily",
    pickupDate: "15 Dec 2026, 09:00 AM",
    dropoffDate: "16 Dec 2026, 09:00 AM",
    totalAmount: 4956,
    paymentMethod: "Razorpay",
    driverLicense: "KA0120200012345",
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
    pickupDate: "15 Dec 2026, 09:00 AM",
    dropoffDate: "16 Dec 2026, 09:00 AM",
    totalAmount: 4956,
    paymentMethod: "Razorpay",
    driverLicense: "KA0120200012345",
    razorpayOrderId: "order_test_1",
    razorpayPaymentId: "pay_test_1",
    razorpaySignature: validSig
  }, token);
  assert.equal(book1.status, 201);
  assert.equal(book1.json.booking.paymentId, "pay_test_1");
  const bookingId = book1.json.booking._id;

  // 8. Double-booking blocked with 409
  const book2 = await req("POST", "/api/bookings", {
    vehicleId,
    vehicleName: "Hyundai Ioniq 5",
    durationType: "daily",
    pickupDate: "12 Dec 2026",
    dropoffDate: "13 Dec 2026",
    totalAmount: 4956,
    paymentMethod: "UPI"
  }, token);
  assert.equal(book2.status, 409);

  // 9. Cancel booking releases vehicle back to available
  const cancelled = await req("PATCH", `/api/bookings/${bookingId}/cancel`, {}, token);
  assert.equal(cancelled.status, 200);
  assert.equal(cancelled.json.booking.status, "cancelled");

  const list2 = await req("GET", "/api/vehicles");
  assert.equal(list2.json.vehicles.length, 1);
  assert.equal(list2.json.vehicles[0].isAvailable, true);

  // 10. Forgot password reset + login with new password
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
