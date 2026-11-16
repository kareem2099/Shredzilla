const test = require("node:test");
const assert = require("node:assert");
const { validTipRequest, tipCounts } = require("../tips");

const token = "a".repeat(120);

test("only known tip products with a plausible token are looked up", () => {
  assert.equal(validTipRequest("tip_protein_scoop", token), true);
  assert.equal(validTipRequest("pro_lifetime", token), false); // Pro isn't a tip
  assert.equal(validTipRequest("tip_gold_bar", token), false);
  assert.equal(validTipRequest("tip_protein_scoop", "short"), false);
  assert.equal(validTipRequest("tip_protein_scoop", 42), false);
});

test("only completed purchases count", () => {
  assert.equal(tipCounts({ purchaseState: 0, consumptionState: 1 }), true);
  assert.equal(tipCounts({ purchaseState: 1 }), false); // cancelled or refunded
  assert.equal(tipCounts({ purchaseState: 2 }), false); // still pending
  assert.equal(tipCounts(null), false);
});
