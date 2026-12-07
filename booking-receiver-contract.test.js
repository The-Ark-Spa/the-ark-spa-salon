const test = require("node:test");
const assert = require("node:assert/strict");
const receiverContract = require("./booking-receiver-contract");

function validPayload() {
  return {
    format: "the-ark-spa-booking-intake",
    schemaVersion: 1,
    id: "booking-test-001",
    createdAt: "2026-12-05T10:00:00.000Z",
    status: "prepared",
    source: "website",
    customer: { name: "Test Customer", phone: "9876543210" },
    partySize: 1,
    selections: [{ person: 1, service: "Swedish Therapy", offer: "", duration: "60 min", regularPrice: 1800, quotedPrice: 1500 }],
    totals: { quotedAmount: 1500, currency: "INR" },
    requestedSlot: { date: "2026-12-10", time: "14:30" },
    destinations: { whatsapp: true, website: true, app: false },
    delivery: { whatsapp: "customer_confirmation_required", website: "pending_receiver", app: "disabled" }
  };
}

test("receiver contract accepts a valid prepared booking", () => {
  assert.equal(receiverContract.validateIntake(validPayload()).id, "booking-test-001");
});

test("receiver refuses to initialize without a trusted persistence adapter", () => {
  assert.throws(() => receiverContract.createReceiver({}), /trusted private-data persistence adapter/);
});

test("receiver validates before calling the persistence adapter", async () => {
  let writes = 0;
  const receiver = receiverContract.createReceiver({
    persist: async () => { writes += 1; return { persisted: true }; }
  });
  const payload = validPayload();
  payload.requestedSlot.date = "2026-02-30";
  await assert.rejects(receiver.receive(payload), /date or time is invalid/);
  assert.equal(writes, 0);
});

test("receiver reports success only after persistence is explicitly confirmed", async () => {
  const receiver = receiverContract.createReceiver({
    persist: async payload => ({ persisted: true, id: payload.id })
  });
  assert.deepEqual(await receiver.receive(validPayload()), {
    status: "received",
    bookingId: "booking-test-001"
  });
});

test("receiver does not report success when persistence is not confirmed", async () => {
  const receiver = receiverContract.createReceiver({
    persist: async () => ({ persisted: false })
  });
  await assert.rejects(receiver.receive(validPayload()), /did not confirm persistence/);
});

test("event attachment is detachable and routes the existing intake event", async () => {
  const listeners = new Map();
  let persisted = 0;
  let outcome = null;
  const target = {
    addEventListener: (name, listener) => listeners.set(name, listener),
    removeEventListener: name => listeners.delete(name)
  };
  const receiver = receiverContract.createReceiver({
    persist: async () => { persisted += 1; return { persisted: true }; },
    onResult: result => { outcome = result; }
  });
  const detach = receiver.attach(target);
  await listeners.get(receiverContract.EVENT_NAME)({ detail: { payload: validPayload() } });
  assert.equal(persisted, 1);
  assert.equal(outcome.status, "received");
  detach();
  assert.equal(listeners.has(receiverContract.EVENT_NAME), false);
});
