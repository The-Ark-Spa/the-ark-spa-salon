const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");

test("public booking configuration keeps only WhatsApp active until a receiver exists", () => {
  const contentPath = path.join(__dirname, "data", "site-content.json");
  const data = JSON.parse(fs.readFileSync(contentPath, "utf8"));
  assert.equal(data.bookingMode, "whatsapp");
  assert.equal(data.bookingEnabled, true);
  assert.equal(data.whatsappBookingEnabled, true);
  assert.equal(data.websiteAppointmentsEnabled, false);
  assert.equal(data.websiteBookingEnabled, false);
  assert.equal(data.appBookingEnabled, false);
});
