# Stage 3: Popup, Dialog & Notification Audit

## 1. Dialog Sizing & Responsiveness Assessment

| Dialog Name | Trigger Action | Layout Structure | Width Enforcement | Scroll Behavior | Usability Verdict |
|---|---|---|---|---|---|
| **Driver & Minibus Profile Dialog** | Tapping `btnHeaderProfile` | Floating Card (`#FFFFFF`, 20dp radius) | 92% Display Width (`DisplayMetrics`) enforced post-`show()` | `ScrollView` with `fillViewport=true` | **PASS (Responsive & Centered)** |
| **Edit Profile Dialog** | "✏️ Edit Profile" button | Modal Card (`#FFFFFF`, 20dp radius) | 92% Display Width enforced post-`show()` | `ScrollView` with `fillViewport=true` | **PASS (Responsive & Centered)** |
| **Add Route Dialog** | "+ Add Route" button | Modal Card (`#FFFFFF`, 20dp radius) | 92% Display Width enforced post-`show()` | `ScrollView` with `fillViewport=true` | **PASS (Responsive & Centered)** |
| **Close Trip Dialog** | "🛑 Close Journey & Reconcile" | Standard `AlertDialog.Builder` | System Default Width | Embedded `LinearLayout` | **PASS (Standard Sizing)** |
| **Completed Trip Summary** | Trip Closure Confirmation | Standard `AlertDialog.Builder` | System Default Width | Embedded Text Layout | **PASS (Standard Sizing)** |

---

## 2. Notification System Review

1. **Android System Notifications:**
   - The application does not currently register a persistent `NotificationChannel` or post Foreground Service notifications (`NotificationCompat.Builder`) when monitoring active journeys in the background.
   - **Risk:** Without a Foreground Service notification with an ongoing notification icon, Android 12+ (API 31+) power management is more likely to pause background SMS listener execution when the screen is locked.
2. **In-App Toast Feedback:**
   - Toasts are used for all transient operational events (SMS capture, duplicates, route cloning, language toggling).
   - **Evaluation:** Adequate for non-driving moments, but Toast popups disappear too quickly (2–3.5s) for a busy driver glancing between traffic and the dashboard. A persistent top snackbar or banner with audio chime is recommended for driving scenarios.
