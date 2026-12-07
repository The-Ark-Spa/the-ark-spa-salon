const test = require("node:test");
const assert = require("node:assert/strict");
const Receiver = require("./booking-receiver.js");

const valid = {
  name: "Test Guest", phone: "+91 9876543210",
  date: "2026-12-10", time: "11:30", service: "Spa therapy",
  offer: "Winter offer", guests: 2, notes: "Please call"
};

test("normalizes valid booking into stable v1 envelope", () => {
  const envelope = Receiver.createEnvelope(valid, { source: "website", id: "test-1" });
  assert.equal(envelope.schema, "ark.booking.v1");
  assert.equal(envelope.id, "test-1");
  assert.equal(envelope.booking.name, "Test Guest");
  assert.equal(envelope.booking.guests, 2);
});

test("rejects missing required fields", () => {
  assert.throws(() => Receiver.normalize({ name: "Guest" }), (error) =>
    error.code === "INVALID_BOOKING" && error.fields.includes("phone"));
});

test("rejects invalid phone number", () => {
  assert.throws(() => Receiver.normalize({ ...valid, phone: "abc123" }),
    (error) => error.code === "INVALID_PHONE");
});

test("submits only through configured transport and returns receipt", async () => {
  const receiver = Receiver.create({
    transport: { async send(envelope) {
      assert.equal(envelope.schema, "ark.booking.v1");
      return { ok: true, receipt: "saved-123" };
    }}
  });
  const result = await receiver.submit(valid, { source: "android" });
  assert.equal(result.ok, true);
  assert.equal(result.receipt, "saved-123");
});

test("does not report success when transport rejects delivery", async () => {
  const receiver = Receiver.create({
    transport: { async send() { return { ok: false, code: "WRITE_DENIED" }; } }
  });
  await assert.rejects(receiver.submit(valid), (error) => error.code === "WRITE_DENIED");
});

test("fails closed when no transport is connected", async () => {
  const receiver = Receiver.create();
  await assert.rejects(receiver.submit(valid), (error) => error.code === "RECEIVER_NOT_CONNECTED");
});
