# Stage 3: UI/UX Scorecard

## 1. Screen-by-Screen Detailed Evaluation

| Screen / Modal | Visual Quality | Usability | Navigation | Info Hierarchy | Interaction | Readability | Consistency | Accessibility | Driver Fit | Overall Score |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| **Overview Dashboard** | 9.0 | 9.0 | 9.0 | 9.0 | 8.5 | 9.0 | 9.0 | 7.5 | 9.0 | **8.8 / 10** |
| **Active Trip & Monitoring** | 9.2 | 9.2 | 9.0 | 9.2 | 9.0 | 9.5 | 9.0 | 8.0 | 9.5 | **9.1 / 10** |
| **Start a Trip** | 8.8 | 8.8 | 8.5 | 8.5 | 8.8 | 9.0 | 8.8 | 7.5 | 9.0 | **8.7 / 10** |
| **My Routes Management** | 9.0 | 9.0 | 8.5 | 9.0 | 9.0 | 9.0 | 9.0 | 7.5 | 9.0 | **8.9 / 10** |
| **Reports & Settlement** | 8.5 | 7.0 | 8.0 | 7.5 | 7.0 | 8.5 | 8.0 | 7.0 | 6.0 | **6.5 / 10** |
| **Driver Profile Modal** | 9.2 | 9.2 | 9.0 | 9.2 | 9.2 | 9.2 | 9.2 | 8.0 | 9.0 | **9.2 / 10** |
| **Edit Profile Modal** | 8.8 | 8.8 | 8.5 | 8.8 | 8.8 | 9.0 | 8.8 | 7.5 | 8.5 | **8.8 / 10** |
| **Add Route Dialog** | 8.9 | 8.9 | 8.5 | 8.9 | 8.9 | 9.0 | 8.9 | 7.5 | 9.0 | **8.9 / 10** |
| **Close Trip Modal** | 8.8 | 8.8 | 8.5 | 8.8 | 8.5 | 9.0 | 8.8 | 7.5 | 8.5 | **8.7 / 10** |

---

## 2. Overall UX Quality Score Calculation

$$\text{Overall UX Score} = \frac{8.8 + 9.1 + 8.7 + 8.9 + 6.5 + 9.2 + 8.8 + 8.9 + 8.7}{9} = \mathbf{8.62 / 10} \quad (86.2\%)$$

---

## 3. UX Dimension Analysis

### Strengths
1. **FinTech Visual Credibility:** Deep Navy (`#10243A`) and Emerald Green (`#0D9488` / `#10B981`) palettes communicate security and professionalism, moving away from amateur templates.
2. **Zero-Confirmation Driving Flow:** Automated incoming SMS capture removes the hazardous requirement for drivers to interact with their phone while driving.
3. **Trilingual Localization:** 1-tap switching between English, Amharic (`አማርኛ`), and Afaan Oromoo reflects the real linguistic context of Ethiopian taxi transport.
4. **Arm's-Length Visibility:** Big monetary typography (32sp–34sp) ensures figures are legible when mounted on a taxi dashboard under bright sunlight.

### Deficiencies
1. **Deceptive Historical Reporting:** The Reports screen employs static simulation constants for past dates, eroding driver trust once noticed.
2. **Missing Audio Feedback:** No audible chime on payment capture; in noisy traffic environments, sound confirmation is critical.
3. **No Dynamic Search on Corridors:** Route selection relies entirely on vertical scrolling, which degrades if a driver creates more than 8–10 routes.
