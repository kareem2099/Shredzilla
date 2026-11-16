/**
 * Supporter tips: which Google Play purchases count. Kept free of Firebase so it can be unit tested.
 * Product ids match the app's ProCatalog (SupportTip).
 */
const PACKAGE_NAME = "com.FreeRave.shredzilla";
const TIP_PRODUCTS = ["tip_pre_workout_shot", "tip_protein_scoop", "tip_creatine_tub"];

/** A request the server will look up at all: a known tip product and a plausible token. */
function validTipRequest(productId, purchaseToken) {
  return TIP_PRODUCTS.includes(productId) &&
    typeof purchaseToken === "string" && purchaseToken.length >= 20 && purchaseToken.length <= 4096;
}

/**
 * Whether Google Play's record of a one-time purchase (androidpublisher purchases.products.get)
 * is a completed, paid tip. purchaseState 0 = purchased (1 cancelled, 2 pending). Consumed tips
 * still report 0, so being consumed doesn't matter.
 */
function tipCounts(purchase) {
  return purchase != null && purchase.purchaseState === 0;
}

module.exports = { PACKAGE_NAME, TIP_PRODUCTS, validTipRequest, tipCounts };
