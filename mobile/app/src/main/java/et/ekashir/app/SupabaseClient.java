package et.ekashir.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * e-Cashier Backend Client
 * Connects the Android native application to the NestJS REST API,
 * which in turn persists financial data, user identity, OTP, and subscriptions
 * via Prisma ORM to Supabase PostgreSQL.
 *
 * Architecture:
 * Android SQLite -> NestJS REST API (:4000/api/v1) -> Prisma ORM -> Supabase PostgreSQL
 */
public class SupabaseClient {

    private static final String PREF_NAME = "e-CashierBackendConfig";
    private static final String KEY_URL = "backend_url";
    private static final String KEY_ACCESS_TOKEN = "access_token";
    private static final String KEY_REFRESH_TOKEN = "refresh_token";
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_USER_PHONE = "user_phone";
    private static final String KEY_USER_NAME = "user_name";
    private static final String KEY_PHONE_VERIFIED = "phone_verified";
    private static final String KEY_SUB_PLAN = "sub_plan";
    private static final String KEY_SUB_STATUS = "sub_status";
    private static final String KEY_SUB_DAYS = "sub_days";
    private static final String KEY_SYNC_ENABLED = "sync_enabled";

    // Production & Local Backend URLs
    public static final String PRODUCTION_BACKEND_URL = "https://e-kashir-backend.onrender.com/api/v1";
    public static final String LOCAL_DEV_BACKEND_URL = "http://172.16.14.26:4000/api/v1";
    public static final String DEFAULT_BACKEND_URL = PRODUCTION_BACKEND_URL;
    public static final String FALLBACK_BACKEND_URL = LOCAL_DEV_BACKEND_URL;
    public static final String DEFAULT_DRIVER_PHONE = "0911223344";
    public static final String DEFAULT_DRIVER_PASS = "Password123!";

    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(4);
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    private static SupabaseClient sInstance;

    public static synchronized SupabaseClient getInstance() {
        if (sInstance == null) {
            sInstance = new SupabaseClient();
        }
        return sInstance;
    }

    public static class ApiResponse {
        public int statusCode;
        public String body;
        public boolean isSuccess;
        public String errorMessage;

        public ApiResponse(int statusCode, String body, boolean isSuccess, String errorMessage) {
            this.statusCode = statusCode;
            this.body = body;
            this.isSuccess = isSuccess;
            this.errorMessage = errorMessage;
        }
    }

    public interface ApiCallback {
        void onResponse(ApiResponse response);
    }

    public interface AuthCallback {
        void onSuccess(String userId, String accessToken);
        void onError(String message);
    }

    // ----------------------------------------------------
    // PHONE NUMBER NORMALIZATION UTILITY (E.164)
    // ----------------------------------------------------
    public static String normalizeEthiopianPhone(String input) {
        if (input == null) return "";
        String cleaned = input.replaceAll("[\\s\\-\\.\\(\\)]", "").trim();
        if (cleaned.startsWith("+")) cleaned = cleaned.substring(1);

        if (cleaned.length() == 10 && (cleaned.startsWith("09") || cleaned.startsWith("07"))) {
            cleaned = "251" + cleaned.substring(1);
        } else if (cleaned.length() == 9 && (cleaned.startsWith("9") || cleaned.startsWith("7"))) {
            cleaned = "251" + cleaned;
        }

        String e164 = "+" + cleaned;
        if (e164.matches("^\\+251[79]\\d{8}$")) {
            return e164;
        }
        return input.trim();
    }

    public static String formatPhoneDisplay(String e164) {
        if (e164 == null || e164.length() != 13) return e164 != null ? e164 : "";
        return e164.substring(0, 4) + " " + e164.substring(4, 6) + " " + e164.substring(6, 9) + " " + e164.substring(9);
    }

    // ----------------------------------------------------
    // CONFIGURATION & SESSION
    // ----------------------------------------------------
    public String getBaseUrl(Context context) {
        SharedPreferences sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        String url = sp.getString(KEY_URL, DEFAULT_BACKEND_URL);
        // Automatically migrate stale 172.16.14.24 to current active host IP 172.16.14.26
        if (url != null && url.contains("172.16.14.24")) {
            url = url.replace("172.16.14.24", "172.16.14.26");
            sp.edit().putString(KEY_URL, url).apply();
        }
        return url;
    }

    public void setBaseUrl(Context context, String url) {
        if (url == null || url.trim().isEmpty()) return;
        SharedPreferences sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        sp.edit().putString(KEY_URL, url.trim()).apply();
    }

    public String getAccessToken(Context context) {
        SharedPreferences sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        return sp.getString(KEY_ACCESS_TOKEN, "");
    }

    public String getUserId(Context context) {
        SharedPreferences sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        return sp.getString(KEY_USER_ID, "");
    }

    public String getUserPhone(Context context) {
        SharedPreferences sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        return sp.getString(KEY_USER_PHONE, "");
    }

    public String getUserName(Context context) {
        SharedPreferences sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        return sp.getString(KEY_USER_NAME, "Driver");
    }

    public boolean isPhoneVerified(Context context) {
        SharedPreferences sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        return sp.getBoolean(KEY_PHONE_VERIFIED, false);
    }

    public String getSubscriptionPlan(Context context) {
        SharedPreferences sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        return sp.getString(KEY_SUB_PLAN, "Free 7-Day Trial");
    }

    public String getSubscriptionStatus(Context context) {
        SharedPreferences sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        return sp.getString(KEY_SUB_STATUS, "ACTIVE");
    }

    public int getSubscriptionDaysLeft(Context context) {
        SharedPreferences sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        return sp.getInt(KEY_SUB_DAYS, 7);
    }

    public boolean isSyncEnabled(Context context) {
        SharedPreferences sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        return sp.getBoolean(KEY_SYNC_ENABLED, true);
    }

    public boolean isAuthenticated(Context context) {
        String token = getAccessToken(context);
        return token != null && !token.trim().isEmpty();
    }

    public void setSession(Context context, String userId, String accessToken, String refreshToken, String phone, String name) {
        SharedPreferences sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        sp.edit()
                .putString(KEY_USER_ID, userId)
                .putString(KEY_ACCESS_TOKEN, accessToken)
                .putString(KEY_REFRESH_TOKEN, refreshToken)
                .putString(KEY_USER_PHONE, phone)
                .putString(KEY_USER_NAME, name)
                .putBoolean(KEY_PHONE_VERIFIED, true)
                .apply();
    }

    public void updateSubscriptionDetails(Context context, String planName, String status, int daysLeft) {
        SharedPreferences sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        sp.edit()
                .putString(KEY_SUB_PLAN, planName)
                .putString(KEY_SUB_STATUS, status)
                .putInt(KEY_SUB_DAYS, daysLeft)
                .apply();
    }

    public void clearSession(Context context) {
        SharedPreferences sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        sp.edit()
                .remove(KEY_USER_ID)
                .remove(KEY_ACCESS_TOKEN)
                .remove(KEY_REFRESH_TOKEN)
                .remove(KEY_USER_PHONE)
                .remove(KEY_USER_NAME)
                .remove(KEY_PHONE_VERIFIED)
                .apply();
    }

    public boolean ensureAuthenticated(Context context) {
        if (isAuthenticated(context)) {
            return true;
        }
        return loginSync(context, DEFAULT_DRIVER_PHONE, DEFAULT_DRIVER_PASS);
    }

    // ----------------------------------------------------
    // AUTHENTICATION & OTP METHODS (Asynchronous)
    // ----------------------------------------------------
    public void checkPhoneEligibilityAsync(final Context context, final String phone, final ApiCallback callback) {
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    String baseUrl = getBaseUrl(context);
                    URL url = new URL(baseUrl + "/auth/check-phone");

                    JSONObject json = new JSONObject();
                    json.put("phoneNumber", phone.trim());

                    ApiResponse resp = executeHttp(url, "POST", json.toString(), null);
                    postResponse(callback, resp);
                } catch (Exception e) {
                    postResponse(callback, new ApiResponse(0, null, false, e.getMessage()));
                }
            }
        });
    }

    public void loginWithPinAsync(final Context context, final String phone, final String pin, final ApiCallback callback) {
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    String baseUrl = getBaseUrl(context);
                    URL url = new URL(baseUrl + "/auth/login/pin");

                    JSONObject json = new JSONObject();
                    json.put("phoneNumber", phone.trim());
                    json.put("pin", pin.trim());

                    ApiResponse resp = executeHttp(url, "POST", json.toString(), null);

                    if (resp.isSuccess && resp.body != null) {
                        try {
                            JSONObject body = new JSONObject(resp.body);
                            String accessToken = body.optString("accessToken");
                            String refreshToken = body.optString("refreshToken");
                            JSONObject user = body.optJSONObject("user");
                            String userId = user != null ? user.optString("id") : "";
                            String savedPhone = user != null ? user.optString("phoneNumberNormalized", phone) : phone;
                            String savedName = user != null ? user.optString("fullName", "Driver") : "Driver";

                            setSession(context, userId, accessToken, refreshToken, savedPhone, savedName);

                            JSONObject sub = body.optJSONObject("subscription");
                            if (sub != null) {
                                String status = sub.optString("status", "ACTIVE");
                                JSONObject plan = sub.optJSONObject("plan");
                                String planName = plan != null ? plan.optString("name", "Active Plan") : "Active Plan";
                                updateSubscriptionDetails(context, planName, status, 30);
                            }
                        } catch (Exception ignored) {}
                    }

                    postResponse(callback, resp);
                } catch (Exception e) {
                    postResponse(callback, new ApiResponse(0, null, false, e.getMessage()));
                }
            }
        });
    }

    public void forgotPinRequestAsync(final Context context, final String phone, final ApiCallback callback) {
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    String baseUrl = getBaseUrl(context);
                    URL url = new URL(baseUrl + "/auth/pin/forgot");

                    JSONObject json = new JSONObject();
                    json.put("phoneNumber", phone.trim());

                    ApiResponse resp = executeHttp(url, "POST", json.toString(), null);
                    postResponse(callback, resp);
                } catch (Exception e) {
                    postResponse(callback, new ApiResponse(0, null, false, e.getMessage()));
                }
            }
        });
    }

    public void verifyPinResetOtpAsync(final Context context, final String phone, final String otpCode, final ApiCallback callback) {
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    String baseUrl = getBaseUrl(context);
                    URL url = new URL(baseUrl + "/auth/pin/verify-reset-otp");

                    JSONObject json = new JSONObject();
                    json.put("phoneNumber", phone.trim());
                    json.put("otpCode", otpCode.trim());

                    ApiResponse resp = executeHttp(url, "POST", json.toString(), null);
                    postResponse(callback, resp);
                } catch (Exception e) {
                    postResponse(callback, new ApiResponse(0, null, false, e.getMessage()));
                }
            }
        });
    }

    public void resetPinAsync(final Context context, final String phone, final String pinResetToken, final String newPin, final ApiCallback callback) {
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    String baseUrl = getBaseUrl(context);
                    URL url = new URL(baseUrl + "/auth/pin/reset");

                    JSONObject json = new JSONObject();
                    json.put("phoneNumber", phone.trim());
                    json.put("pinResetToken", pinResetToken.trim());
                    json.put("newPin", newPin.trim());

                    ApiResponse resp = executeHttp(url, "POST", json.toString(), null);
                    postResponse(callback, resp);
                } catch (Exception e) {
                    postResponse(callback, new ApiResponse(0, null, false, e.getMessage()));
                }
            }
        });
    }

    public void sendOtpAsync(final Context context, final String phone, final String purpose, final ApiCallback callback) {
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    String baseUrl = getBaseUrl(context);
                    URL url = new URL(baseUrl + "/auth/otp/send");

                    JSONObject json = new JSONObject();
                    json.put("phoneNumber", phone.trim());
                    json.put("purpose", purpose != null ? purpose : "REGISTRATION");

                    ApiResponse resp = executeHttp(url, "POST", json.toString(), null);
                    postResponse(callback, resp);
                } catch (Exception e) {
                    postResponse(callback, new ApiResponse(0, null, false, e.getMessage()));
                }
            }
        });
    }

    public void verifyOtpAsync(final Context context, final String phone, final String otpCode, final String purpose, final ApiCallback callback) {
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    String baseUrl = getBaseUrl(context);
                    URL url = new URL(baseUrl + "/auth/otp/verify");

                    JSONObject json = new JSONObject();
                    json.put("phoneNumber", phone.trim());
                    json.put("otpCode", otpCode.trim());
                    json.put("purpose", purpose != null ? purpose : "REGISTRATION");

                    ApiResponse resp = executeHttp(url, "POST", json.toString(), null);
                    postResponse(callback, resp);
                } catch (Exception e) {
                    postResponse(callback, new ApiResponse(0, null, false, e.getMessage()));
                }
            }
        });
    }

    public void registerUserAsync(final Context context, final String phone, final String otpCode,
                                  final String fullName, final String language, final String driverType,
                                  final String planId, final String pin, final ApiCallback callback) {
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    String baseUrl = getBaseUrl(context);
                    URL url = new URL(baseUrl + "/auth/register");

                    JSONObject json = new JSONObject();
                    json.put("phoneNumber", phone.trim());
                    json.put("otpCode", otpCode.trim());
                    json.put("fullName", fullName.trim());
                    json.put("preferredLanguage", language != null ? language : "EN");
                    json.put("driverType", driverType != null ? driverType : "TAXI_DRIVER");
                    json.put("selectedPlanId", planId != null ? planId : "free-trial");
                    if (pin != null && !pin.trim().isEmpty()) {
                        json.put("pin", pin.trim());
                    }

                    ApiResponse resp = executeHttp(url, "POST", json.toString(), null);

                    if (resp.isSuccess && resp.body != null) {
                        try {
                            JSONObject body = new JSONObject(resp.body);
                            String accessToken = body.optString("accessToken");
                            String refreshToken = body.optString("refreshToken");
                            JSONObject user = body.optJSONObject("user");
                            String userId = user != null ? user.optString("id") : "";
                            String savedPhone = user != null ? user.optString("phoneNumberNormalized", phone) : phone;
                            String savedName = user != null ? user.optString("fullName", fullName) : fullName;

                            setSession(context, userId, accessToken, refreshToken, savedPhone, savedName);

                            JSONObject sub = body.optJSONObject("subscription");
                            if (sub != null) {
                                String status = sub.optString("status", "TRIAL");
                                updateSubscriptionDetails(context, "Free 7-Day Trial", status, 7);
                            }
                        } catch (Exception ignored) {}
                    }

                    postResponse(callback, resp);
                } catch (Exception e) {
                    postResponse(callback, new ApiResponse(0, null, false, e.getMessage()));
                }
            }
        });
    }

    public void registerUserAsync(final Context context, final String phone, final String otpCode,
                                  final String fullName, final String language, final String driverType,
                                  final String planId, final ApiCallback callback) {
        registerUserAsync(context, phone, otpCode, fullName, language, driverType, planId, null, callback);
    }

    public void loginWithOtpAsync(final Context context, final String phone, final String otpCode, final ApiCallback callback) {
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    String baseUrl = getBaseUrl(context);
                    URL url = new URL(baseUrl + "/auth/login/otp");

                    JSONObject json = new JSONObject();
                    json.put("phoneNumber", phone.trim());
                    json.put("otpCode", otpCode.trim());

                    ApiResponse resp = executeHttp(url, "POST", json.toString(), null);

                    if (resp.isSuccess && resp.body != null) {
                        try {
                            JSONObject body = new JSONObject(resp.body);
                            String accessToken = body.optString("accessToken");
                            String refreshToken = body.optString("refreshToken");
                            JSONObject user = body.optJSONObject("user");
                            String userId = user != null ? user.optString("id") : "";
                            String savedPhone = user != null ? user.optString("phoneNumberNormalized", phone) : phone;
                            String savedName = user != null ? user.optString("fullName", "Driver") : "Driver";

                            setSession(context, userId, accessToken, refreshToken, savedPhone, savedName);

                            JSONObject sub = body.optJSONObject("subscription");
                            if (sub != null) {
                                String status = sub.optString("status", "ACTIVE");
                                JSONObject plan = sub.optJSONObject("plan");
                                String planName = plan != null ? plan.optString("name", "Active Plan") : "Active Plan";
                                updateSubscriptionDetails(context, planName, status, 30);
                            }
                        } catch (Exception ignored) {}
                    }

                    postResponse(callback, resp);
                } catch (Exception e) {
                    postResponse(callback, new ApiResponse(0, null, false, e.getMessage()));
                }
            }
        });
    }

    public boolean loginSync(Context context, String phone, String password) {
        try {
            String baseUrl = getBaseUrl(context);
            URL url = new URL(baseUrl + "/auth/login");

            JSONObject json = new JSONObject();
            json.put("phoneNumber", phone.trim());
            json.put("password", password);

            ApiResponse resp = executeHttp(url, "POST", json.toString(), null);
            if (resp.isSuccess && resp.body != null) {
                JSONObject respJson = new JSONObject(resp.body);
                String accessToken = respJson.optString("accessToken");
                JSONObject userObj = respJson.optJSONObject("user");
                String userId = userObj != null ? userObj.optString("id") : "";
                String name = userObj != null ? userObj.optString("fullName", "Driver") : "Driver";

                setSession(context, userId, accessToken, "", phone, name);
                return true;
            }
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    public void fetchProfileAsync(final Context context, final ApiCallback callback) {
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    String baseUrl = getBaseUrl(context);
                    String token = getAccessToken(context);
                    URL url = new URL(baseUrl + "/auth/profile");

                    ApiResponse resp = executeHttp(url, "GET", null, token);
                    if (resp.isSuccess && resp.body != null) {
                        try {
                            JSONObject body = new JSONObject(resp.body);
                            String name = body.optString("fullName", "");
                            JSONObject sub = body.optJSONObject("subscription");
                            if (sub != null) {
                                String status = sub.optString("status", "ACTIVE");
                                int days = sub.optInt("daysRemaining", 0);
                                JSONObject plan = sub.optJSONObject("plan");
                                String planName = plan != null ? plan.optString("name", "Plan") : "Plan";
                                updateSubscriptionDetails(context, planName, status, days);
                            }
                        } catch (Exception ignored) {}
                    }
                    postResponse(callback, resp);
                } catch (Exception e) {
                    postResponse(callback, new ApiResponse(0, null, false, e.getMessage()));
                }
            }
        });
    }

    // ----------------------------------------------------
    // SUBSCRIPTION API METHODS
    // ----------------------------------------------------
    public void fetchSubscriptionPlansAsync(final Context context, final ApiCallback callback) {
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    String baseUrl = getBaseUrl(context);
                    URL url = new URL(baseUrl + "/subscriptions/plans");
                    ApiResponse resp = executeHttp(url, "GET", null, null);
                    postResponse(callback, resp);
                } catch (Exception e) {
                    postResponse(callback, new ApiResponse(0, null, false, e.getMessage()));
                }
            }
        });
    }

    public void fetchMySubscriptionAsync(final Context context, final ApiCallback callback) {
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    String baseUrl = getBaseUrl(context);
                    String token = getAccessToken(context);
                    URL url = new URL(baseUrl + "/subscriptions/my");
                    ApiResponse resp = executeHttp(url, "GET", null, token);
                    postResponse(callback, resp);
                } catch (Exception e) {
                    postResponse(callback, new ApiResponse(0, null, false, e.getMessage()));
                }
            }
        });
    }

    public void selectSubscriptionPlanAsync(final Context context, final String planId, final ApiCallback callback) {
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    String baseUrl = getBaseUrl(context);
                    String token = getAccessToken(context);
                    URL url = new URL(baseUrl + "/subscriptions/select-plan");

                    JSONObject json = new JSONObject();
                    json.put("planId", planId);

                    ApiResponse resp = executeHttp(url, "POST", json.toString(), token);
                    postResponse(callback, resp);
                } catch (Exception e) {
                    postResponse(callback, new ApiResponse(0, null, false, e.getMessage()));
                }
            }
        });
    }

    public void requestTelegramLinkAsync(final Context context, final String phone, final String purpose, final ApiCallback callback) {
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    String baseUrl = getBaseUrl(context);
                    URL url = new URL(baseUrl + "/telegram/request-link");

                    JSONObject json = new JSONObject();
                    json.put("phoneNumber", phone.trim());
                    json.put("purpose", purpose != null ? purpose : "REGISTRATION");

                    ApiResponse resp = executeHttp(url, "POST", json.toString(), null);
                    postResponse(callback, resp);
                } catch (Exception e) {
                    postResponse(callback, new ApiResponse(0, null, false, e.getMessage()));
                }
            }
        });
    }

    public void createPaymentOrderAsync(final Context context, final String planId, final String method, final ApiCallback callback) {
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    String baseUrl = getBaseUrl(context);
                    String token = getAccessToken(context);
                    URL url = new URL(baseUrl + "/subscriptions/orders");

                    JSONObject json = new JSONObject();
                    json.put("planId", planId);
                    json.put("paymentMethod", method != null ? method : "TELEBIRR");

                    ApiResponse resp = executeHttp(url, "POST", json.toString(), token);
                    postResponse(callback, resp);
                } catch (Exception e) {
                    postResponse(callback, new ApiResponse(0, null, false, e.getMessage()));
                }
            }
        });
    }

    public void fetchPaymentOrderByReferenceAsync(final Context context, final String ref, final ApiCallback callback) {
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    String baseUrl = getBaseUrl(context);
                    String token = getAccessToken(context);
                    URL url = new URL(baseUrl + "/subscriptions/orders/reference/" + ref.trim().toUpperCase());

                    ApiResponse resp = executeHttp(url, "GET", null, token);
                    postResponse(callback, resp);
                } catch (Exception e) {
                    postResponse(callback, new ApiResponse(0, null, false, e.getMessage()));
                }
            }
        });
    }


    public void submitSubscriptionPaymentAsync(final Context context, final String planId,
                                              final String provider, final String providerRef,
                                              final int amountCents, final ApiCallback callback) {
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    String baseUrl = getBaseUrl(context);
                    String token = getAccessToken(context);
                    URL url = new URL(baseUrl + "/subscriptions/payment/submit");

                    JSONObject json = new JSONObject();
                    json.put("planId", planId);
                    json.put("provider", provider != null ? provider : "TELEBIRR");
                    json.put("providerReference", providerRef.trim().toUpperCase());
                    json.put("amountCents", amountCents);
                    json.put("notes", "Submitted from e-Cashier mobile application");

                    ApiResponse resp = executeHttp(url, "POST", json.toString(), token);
                    postResponse(callback, resp);
                } catch (Exception e) {
                    postResponse(callback, new ApiResponse(0, null, false, e.getMessage()));
                }
            }
        });
    }

    // ----------------------------------------------------
    // SYNC ENDPOINTS
    // ----------------------------------------------------
    public ApiResponse pushSyncBatch(Context context, String batchJsonPayload) {
        if (!ensureAuthenticated(context)) {
            return new ApiResponse(401, null, false, "Unauthorized: Authentication required");
        }

        try {
            String baseUrl = getBaseUrl(context);
            String token = getAccessToken(context);
            URL url = new URL(baseUrl + "/sync/push");
            return executeHttp(url, "POST", batchJsonPayload, token);
        } catch (Exception e) {
            return new ApiResponse(0, null, false, e.getMessage());
        }
    }

    public ApiResponse pushSmsRule(Context context, String ruleJsonPayload) {
        if (!ensureAuthenticated(context)) {
            return new ApiResponse(401, null, false, "Unauthorized");
        }
        try {
            URL url = new URL(getBaseUrl(context) + "/sync/sms-rules");
            return executeHttp(url, "POST", ruleJsonPayload, getAccessToken(context));
        } catch (Exception e) {
            return new ApiResponse(0, null, false, e.getMessage());
        }
    }

    public ApiResponse fetchSmsRules(Context context) {
        if (!ensureAuthenticated(context)) {
            return new ApiResponse(401, null, false, "Unauthorized");
        }
        try {
            URL url = new URL(getBaseUrl(context) + "/sync/sms-rules");
            return executeHttp(url, "GET", null, getAccessToken(context));
        } catch (Exception e) {
            return new ApiResponse(0, null, false, e.getMessage());
        }
    }

    // =========================================================================
    // OWNER-TO-CASHIER REAL-TIME RELAY ENDPOINTS
    // =========================================================================

    public ApiResponse generateShopCode(Context context, String shopName) {
        if (!ensureAuthenticated(context)) return new ApiResponse(401, null, false, "Unauthorized");
        try {
            JSONObject body = new JSONObject();
            body.put("shopName", shopName != null ? shopName : "e-Cashier Shop");
            URL url = new URL(getBaseUrl(context) + "/relay/shop-code");
            return executeHttp(url, "POST", body.toString(), getAccessToken(context));
        } catch (Exception e) {
            return new ApiResponse(0, null, false, e.getMessage());
        }
    }

    public ApiResponse joinShopByCode(Context context, String shopCode) {
        if (!ensureAuthenticated(context)) return new ApiResponse(401, null, false, "Unauthorized");
        try {
            JSONObject body = new JSONObject();
            body.put("shopCode", shopCode);
            URL url = new URL(getBaseUrl(context) + "/relay/join");
            return executeHttp(url, "POST", body.toString(), getAccessToken(context));
        } catch (Exception e) {
            return new ApiResponse(0, null, false, e.getMessage());
        }
    }

    public ApiResponse getRelayStatus(Context context) {
        if (!ensureAuthenticated(context)) return new ApiResponse(401, null, false, "Unauthorized");
        try {
            URL url = new URL(getBaseUrl(context) + "/relay/status");
            return executeHttp(url, "GET", null, getAccessToken(context));
        } catch (Exception e) {
            return new ApiResponse(0, null, false, e.getMessage());
        }
    }

    public ApiResponse publishRelayPayment(Context context, String jsonPayload) {
        if (!ensureAuthenticated(context)) return new ApiResponse(401, null, false, "Unauthorized");
        try {
            URL url = new URL(getBaseUrl(context) + "/relay/publish");
            return executeHttp(url, "POST", jsonPayload, getAccessToken(context));
        } catch (Exception e) {
            return new ApiResponse(0, null, false, e.getMessage());
        }
    }

    public ApiResponse retractRelayPayment(Context context, String reference) {
        if (!ensureAuthenticated(context)) return new ApiResponse(401, null, false, "Unauthorized");
        try {
            JSONObject body = new JSONObject();
            body.put("reference", reference);
            URL url = new URL(getBaseUrl(context) + "/relay/retract");
            return executeHttp(url, "POST", body.toString(), getAccessToken(context));
        } catch (Exception e) {
            return new ApiResponse(0, null, false, e.getMessage());
        }
    }

    public ApiResponse fetchPendingRelayEvents(Context context, long sinceMs) {
        if (!ensureAuthenticated(context)) return new ApiResponse(401, null, false, "Unauthorized");
        try {
            URL url = new URL(getBaseUrl(context) + "/relay/pending?sinceMs=" + sinceMs);
            return executeHttp(url, "GET", null, getAccessToken(context));
        } catch (Exception e) {
            return new ApiResponse(0, null, false, e.getMessage());
        }
    }

    public ApiResponse expectRelayPayment(Context context, long amountCents) {
        if (!ensureAuthenticated(context)) return new ApiResponse(401, null, false, "Unauthorized");
        try {
            JSONObject body = new JSONObject();
            body.put("amountCents", amountCents);
            URL url = new URL(getBaseUrl(context) + "/relay/expect");
            return executeHttp(url, "POST", body.toString(), getAccessToken(context));
        } catch (Exception e) {
            return new ApiResponse(0, null, false, e.getMessage());
        }
    }

    public ApiResponse claimRelayPayment(Context context, String eventId) {
        if (!ensureAuthenticated(context)) return new ApiResponse(401, null, false, "Unauthorized");
        try {
            JSONObject body = new JSONObject();
            body.put("eventId", eventId);
            URL url = new URL(getBaseUrl(context) + "/relay/claim");
            return executeHttp(url, "POST", body.toString(), getAccessToken(context));
        } catch (Exception e) {
            return new ApiResponse(0, null, false, e.getMessage());
        }
    }

    public ApiResponse fetchShopCashiers(Context context) {
        if (!ensureAuthenticated(context)) return new ApiResponse(401, null, false, "Unauthorized");
        try {
            URL url = new URL(getBaseUrl(context) + "/relay/cashiers");
            return executeHttp(url, "GET", null, getAccessToken(context));
        } catch (Exception e) {
            return new ApiResponse(0, null, false, e.getMessage());
        }
    }

    public ApiResponse updateShopCashier(Context context, String memberId, String fullName, Boolean isActive) {
        if (!ensureAuthenticated(context)) return new ApiResponse(401, null, false, "Unauthorized");
        try {
            JSONObject body = new JSONObject();
            body.put("memberId", memberId);
            if (fullName != null) body.put("fullName", fullName);
            if (isActive != null) body.put("isActive", isActive);
            URL url = new URL(getBaseUrl(context) + "/relay/cashiers/update");
            return executeHttp(url, "POST", body.toString(), getAccessToken(context));
        } catch (Exception e) {
            return new ApiResponse(0, null, false, e.getMessage());
        }
    }

    public ApiResponse removeShopCashier(Context context, String memberId) {
        if (!ensureAuthenticated(context)) return new ApiResponse(401, null, false, "Unauthorized");
        try {
            JSONObject body = new JSONObject();
            body.put("memberId", memberId);
            URL url = new URL(getBaseUrl(context) + "/relay/cashiers/remove");
            return executeHttp(url, "POST", body.toString(), getAccessToken(context));
        } catch (Exception e) {
            return new ApiResponse(0, null, false, e.getMessage());
        }
    }

    public ApiResponse fetchGlobalSmsRules(Context context, long sinceMs) {
        try {
            URL url = new URL(getBaseUrl(context) + "/sms-rules?sinceMs=" + sinceMs);
            return executeHttp(url, "GET", null, null);
        } catch (Exception e) {
            return new ApiResponse(0, null, false, e.getMessage());
        }
    }

    public ApiResponse pullCloudHistory(Context context) {
        if (!ensureAuthenticated(context)) {
            return new ApiResponse(401, null, false, "Unauthorized: Authentication required");
        }

        try {
            String baseUrl = getBaseUrl(context);
            String token = getAccessToken(context);
            URL url = new URL(baseUrl + "/sync/pull");
            return executeHttp(url, "GET", null, token);
        } catch (Exception e) {
            return new ApiResponse(0, null, false, e.getMessage());
        }
    }

    public void syncRoutePresetAsync(final Context context, final MainActivity.RoutePresetItem item) {
        if (item == null || !ensureAuthenticated(context)) return;
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    String baseUrl = getBaseUrl(context);
                    String token = getAccessToken(context);
                    URL url = new URL(baseUrl + "/routes");
                    JSONObject json = new JSONObject();
                    json.put("name", item.name);
                    json.put("startLocation", item.startLocation);
                    json.put("destination", item.destination);
                    if (item.intermediateStops != null && !item.intermediateStops.isEmpty()) {
                        json.put("intermediateStops", item.intermediateStops);
                    }
                    if (item.defaultFareCents > 0) {
                        json.put("defaultFareCents", item.defaultFareCents);
                    }
                    json.put("isFavorite", item.isFavorite);
                    executeHttp(url, "POST", json.toString(), token);
                } catch (Exception ignored) {}
            }
        });
    }

    public ApiResponse getCloudSummary(Context context) {
        if (!ensureAuthenticated(context)) {
            return new ApiResponse(401, null, false, "Unauthorized: Authentication required");
        }

        try {
            String baseUrl = getBaseUrl(context);
            String token = getAccessToken(context);
            URL url = new URL(baseUrl + "/sync/summary");
            return executeHttp(url, "GET", null, token);
        } catch (Exception e) {
            return new ApiResponse(0, null, false, e.getMessage());
        }
    }

    // ----------------------------------------------------
    // HTTP EXECUTION & STREAM UTILITIES
    // ----------------------------------------------------
    private static ApiResponse executeHttp(URL url, String method, String jsonBody, String bearerToken) {
        ApiResponse resp = doExecuteHttp(url, method, jsonBody, bearerToken);
        // Automatic IP failover between 172.16.14.24 and 172.16.14.26 if connection failed
        if (!resp.isSuccess && (resp.statusCode == 0 || (resp.errorMessage != null && resp.errorMessage.contains("Failed to connect")))) {
            String urlStr = url.toString();
            String fallbackUrlStr = null;
            if (urlStr.contains("172.16.14.24")) {
                fallbackUrlStr = urlStr.replace("172.16.14.24", "172.16.14.26");
            } else if (urlStr.contains("172.16.14.26")) {
                fallbackUrlStr = urlStr.replace("172.16.14.26", "172.16.14.24");
            }
            if (fallbackUrlStr != null) {
                try {
                    URL fallbackUrl = new URL(fallbackUrlStr);
                    ApiResponse fallbackResp = doExecuteHttp(fallbackUrl, method, jsonBody, bearerToken);
                    if (fallbackResp.isSuccess) {
                        return fallbackResp;
                    }
                } catch (Exception ignored) {}
            }
        }
        return resp;
    }

    private static ApiResponse doExecuteHttp(URL url, String method, String jsonBody, String bearerToken) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod(method);
            conn.setConnectTimeout(9000);
            conn.setReadTimeout(14000);

            if (bearerToken != null && !bearerToken.isEmpty()) {
                conn.setRequestProperty("Authorization", "Bearer " + bearerToken);
            }

            if (jsonBody != null) {
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json");
                byte[] bytes = jsonBody.getBytes(StandardCharsets.UTF_8);
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(bytes);
                }
            }

            int code = conn.getResponseCode();
            InputStream is = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
            String body = readStream(is);

            boolean success = (code >= 200 && code < 300);
            String errorMsg = success ? null : ("HTTP " + code + ": " + body);
            return new ApiResponse(code, body, success, errorMsg);
        } catch (Exception e) {
            return new ApiResponse(0, null, false, e.getMessage());
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String readStream(InputStream is) {
        if (is == null) return "";
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append("\n");
            }
            return sb.toString().trim();
        } catch (Exception e) {
            return "";
        }
    }

    private static void postResponse(final ApiCallback cb, final ApiResponse resp) {
        MAIN_HANDLER.post(new Runnable() {
            @Override
            public void run() {
                if (cb != null) cb.onResponse(resp);
            }
        });
    }
}
