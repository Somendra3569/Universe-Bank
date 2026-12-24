package com.somendraadithya.infinitymoney;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;

import com.android.billingclient.api.AcknowledgePurchaseParams;
import com.android.billingclient.api.BillingClient;
import com.android.billingclient.api.BillingClient.BillingResponseCode;
import com.android.billingclient.api.BillingClient.ProductType;
import com.android.billingclient.api.BillingClientStateListener;
import com.android.billingclient.api.BillingFlowParams;
import com.android.billingclient.api.BillingResult;
import com.android.billingclient.api.PendingPurchasesParams;
import com.android.billingclient.api.ProductDetails;
import com.android.billingclient.api.Purchase;
import com.android.billingclient.api.QueryProductDetailsParams;
import com.android.billingclient.api.QueryPurchasesParams;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Collections;
import java.util.List;

/**
 * The one-time Pro purchase, sold by Google Play. The last known answer is kept
 * so Pro also works offline; Google Play corrects it whenever it can be reached.
 */
final class Pro {
    /** Must match the product ID in Play Console. */
    private static final String PRODUCT = "universe_vault_pro";

    private final Activity activity;
    private final Runnable changed;
    private final SharedPreferences prefs;
    private final boolean test;             // a debug build: unlocks without paying
    private final BillingClient client;
    private volatile ProductDetails details;
    private volatile String price;
    private volatile boolean pending;
    private volatile boolean failed;

    Pro(Activity activity, Runnable changed) {
        this.activity = activity;
        this.changed = changed;
        prefs = activity.getSharedPreferences("pro", Context.MODE_PRIVATE);
        test = (activity.getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0;
        client = test ? null : BillingClient.newBuilder(activity)
                .setListener(this::onPurchases)
                .enablePendingPurchases(
                        PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
                .enableAutoServiceReconnection()
                .build();
    }

    static boolean isOwned(Context c) {
        return c.getSharedPreferences("pro", Context.MODE_PRIVATE).getBoolean("owned", false);
    }

    String state() {
        try {
            return new JSONObject().put("owned", prefs.getBoolean("owned", false))
                    .put("price", price).put("pending", pending)
                    .put("failed", failed).put("test", test).toString();
        } catch (JSONException e) {
            return "{}";
        }
    }

    /** Asks Google Play what is owned and what it costs. Call whenever the app comes to the front. */
    void check() {
        if (test) return;
        if (client.isReady()) {
            query();
            return;
        }
        if (client.getConnectionState() == BillingClient.ConnectionState.CONNECTING) return;
        client.startConnection(new BillingClientStateListener() {
            @Override
            public void onBillingSetupFinished(BillingResult r) {
                if (r.getResponseCode() == BillingResponseCode.OK) {
                    query();
                } else {
                    failed = true;
                    changed.run();
                }
            }

            @Override
            public void onBillingServiceDisconnected() {
                // reconnects by itself on the next call
            }
        });
    }

    private void query() {
        client.queryPurchasesAsync(
                QueryPurchasesParams.newBuilder().setProductType(ProductType.INAPP).build(),
                (r, purchases) -> {
                    if (r.getResponseCode() == BillingResponseCode.OK) settle(purchases, true);
                });
        client.queryProductDetailsAsync(
                QueryProductDetailsParams.newBuilder().setProductList(Collections.singletonList(
                        QueryProductDetailsParams.Product.newBuilder()
                                .setProductId(PRODUCT).setProductType(ProductType.INAPP).build()))
                        .build(),
                (r, result) -> {
                    List<ProductDetails> found = result.getProductDetailsList();
                    ProductDetails.OneTimePurchaseOfferDetails offer =
                            found.isEmpty() ? null : found.get(0).getOneTimePurchaseOfferDetails();
                    if (offer != null) {
                        details = found.get(0);
                        price = offer.getFormattedPrice();
                    }
                    failed = offer == null && price == null;
                    changed.run();
                });
    }

    void buy() {
        if (test) {
            prefs.edit().putBoolean("owned", true).apply();
            changed.run();
            return;
        }
        ProductDetails d = details;
        if (d == null) {
            check();
            return;
        }
        BillingFlowParams.ProductDetailsParams.Builder item =
                BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(d);
        ProductDetails.OneTimePurchaseOfferDetails offer = d.getOneTimePurchaseOfferDetails();
        if (offer != null && offer.getOfferToken() != null) item.setOfferToken(offer.getOfferToken());
        client.launchBillingFlow(activity, BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(Collections.singletonList(item.build())).build());
    }

    private void onPurchases(BillingResult r, List<Purchase> purchases) {
        if (r.getResponseCode() == BillingResponseCode.OK && purchases != null) {
            settle(purchases, false);
        } else if (r.getResponseCode() == BillingResponseCode.ITEM_ALREADY_OWNED) {
            query();
        }
    }

    /** @param complete the list is everything owned, so a missing purchase was refunded */
    private void settle(List<Purchase> purchases, boolean complete) {
        boolean owned = false, waiting = false;
        for (Purchase p : purchases) {
            if (!p.getProducts().contains(PRODUCT)) continue;
            if (p.getPurchaseState() == Purchase.PurchaseState.PENDING) waiting = true;
            if (p.getPurchaseState() != Purchase.PurchaseState.PURCHASED) continue;
            owned = true;
            // Google refunds a purchase that is not acknowledged within three days
            if (!p.isAcknowledged()) {
                client.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder()
                        .setPurchaseToken(p.getPurchaseToken()).build(), done -> { });
            }
        }
        pending = waiting;
        if (owned || complete) prefs.edit().putBoolean("owned", owned).apply();
        changed.run();
    }

    void close() {
        if (client != null) client.endConnection();
    }
}
