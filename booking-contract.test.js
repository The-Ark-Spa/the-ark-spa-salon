const test = require("node:test");
const assert = require("node:assert/strict");
const contract = require("./booking-contract.js");

function validInput(overrides = {}) {
  return {
    id: "ark-test-1",
    createdAt: "2026-12-05T10:00:00.000Z",
    customer: { name: "Test Customer", phone: "+91 9876543210" },
    requestedSlot: { date: "2026-12-10", time: "14:30" },
    selections: [{ service: "Swedish Massage", offer: "", duration: "60 Minutes", regularPrice: 2000, quotedPrice: 2000 }],
    destinations: { whatsapp: true, website: false, app: false },
    ...overrides
  };
}

test("creates a versioned intake payload with normalized phone and totals", () => {
  const payload = contract.createPayload(validInput());
  assert.equal(payload.format, "the-ark-spa-booking-intake");
  assert.equal(payload.schemaVersion, 1);
  assert.equal(payload.customer.phone, "9876543210");
  assert.equal(payload.partySize, 1);
  assert.equal(payload.totals.quotedAmount, 2000);
  assert.equal(payload.delivery.whatsapp, "customer_confirmation_required");
});

test("keeps all three destinations independent", () => {
  const payload = contract.createPayload(validInput({
    destinations: { whatsapp: false, website: true, app: true }
  }));
  assert.deepEqual(payload.destinations, { whatsapp: false, website: true, app: true });
  assert.equal(payload.delivery.whatsapp, "disabled");
  assert.equal(payload.delivery.website, "pending_receiver");
  assert.equal(payload.delivery.app, "pending_receiver");
});

test("supports multiple guests and sums quoted prices", () => {
  const payload = contract.createPayload(validInput({
    selections: [
      { service: "Swedish Massage", duration: "60 Minutes", quotedPrice: 1500 },
      { service: "Foot Acupressure", duration: "30 Minutes", quotedPrice: 800 }
    ]
  }));
  assert.equal(payload.partySize, 2);
  assert.equal(payload.totals.quotedAmount, 2300);
});

test("rejects invalid phone, date, time, party size and missing service", () => {
  assert.throws(() => contract.createPayload(validInput({ customer: { phone: "12345" } })), /mobile number/);
  assert.throws(() => contract.createPayload(validInput({ requestedSlot: { date: "2026-02-30", time: "14:30" } })), /date/);
  assert.throws(() => contract.createPayload(validInput({ requestedSlot: { date: "2026-12-10", time: "25:00" } })), /time/);
  assert.throws(() => contract.createPayload(validInput({ selections: [] })), /between 1 and 4/);
  assert.throws(() => contract.createPayload(validInput({ selections: [{ service: "", duration: "60 Minutes" }] })), /service/);
});

test("does not allow an intake with no enabled destination", () => {
  assert.throws(() => contract.createPayload(validInput({
    destinations: { whatsapp: false, website: false, app: false }
  })), /destination/);
});
