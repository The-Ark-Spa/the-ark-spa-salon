const test = require("node:test");
const assert = require("node:assert/strict");
const contract = require("./private-data-contract.js");

function validDocument() {
  return {
    schemaVersion: 1,
    updatedAt: "2026-12-05T10:00:00.000Z",
    appointments: [{
      id: "appointment-test-1",
      createdAt: "2026-12-05T10:00:00.000Z",
      customer: { name: "Test Customer", phone: "+91 9876543210" },
      service: { name: "Swedish Massage" },
      booking: { date: "2026-12-10", time: "14:30", channel: "whatsapp" },
      status: "new"
    }]
  };
}

test("accepts valid private appointment records with ISO date and 24-hour time", () => {
  assert.equal(contract.validateAppointments(validDocument()).appointments.length, 1);
});

test("accepts an empty versioned appointments document", () => {
  assert.deepEqual(contract.validateAppointments({ schemaVersion: 1, appointments: [] }).appointments, []);
});

test("rejects impossible calendar dates and malformed time", () => {
  const invalidDate = validDocument();
  invalidDate.appointments[0].booking.date = "2026-02-30";
  assert.throws(() => contract.validateAppointments(invalidDate), /invalid date or time/);
  const invalidTime = validDocument();
  invalidTime.appointments[0].booking.time = "25:30";
  assert.throws(() => contract.validateAppointments(invalidTime), /invalid date or time/);
});

test("rejects duplicate IDs and unsupported statuses or channels", () => {
  const duplicate = validDocument();
  duplicate.appointments.push({ ...duplicate.appointments[0] });
  assert.throws(() => contract.validateAppointments(duplicate), /duplicate ID/);
  const badStatus = validDocument();
  badStatus.appointments[0].status = "pending";
  assert.throws(() => contract.validateAppointments(badStatus), /unsupported status/);
  const badChannel = validDocument();
  badChannel.appointments[0].booking.channel = "unknown";
  assert.throws(() => contract.validateAppointments(badChannel), /unsupported booking channel/);
});

test("validates the private owner settings envelope", () => {
  const valid = { schemaVersion: 1, settings: { openingHours: "10:00-21:00" } };
  assert.equal(contract.validateSettings(valid), valid);
  assert.throws(() => contract.validateSettings({ schemaVersion: 2, settings: {} }), /invalid schema/);
  assert.throws(() => contract.validateSettings({ schemaVersion: 1, settings: [] }), /invalid schema/);
});

test("accepts Owner App and combined App + Website booking channels", () => {
  for (const channel of ["app", "app+website"]) {
    const document = validDocument();
    document.appointments[0].booking.channel = channel;
    assert.equal(contract.validateAppointments(document).appointments[0].booking.channel, channel);
  }
});
