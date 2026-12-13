# ChronoFit Design System — "Tactile Chrono-Instrument"

## 1. Aesthetic Direction
ChronoFit is a precision physical timer and digital-discipline instrument. It rejects generic "AI slop" mobile patterns (repetitive rounded cards-inside-cards, soft drop shadows, decorative gradients, and arbitrary pill buttons) in favor of **flat, high-contrast, hairline-separated bands** inspired by Braun hardware instruments, *Ironlog*, and *Strava*.

---

## 2. Core Principles
1. **Hairlines Over Cards**: Primary screens (`Home`, `Lock`, `Apps`, `Settings`, `Permissions`) use full-bleed flat bands separated by `1dp` hairline dividers (`outlineVariant`). Reserve filled containers only for active states, selected chips, or primary focal CTAs.
2. **90% Neutral, 10% Signal**: Color is used strictly as telemetry:
   - **Go / Credit (Primary)**: Forest Green (`#166534` light) / Electric Lime (`#A3E635` dark).
   - **Stop / Lock (Secondary)**: Blaze Vermilion (`#D9481E` light) / `#FF6B3D` dark.
   - **Setup / Caution (Tertiary)**: Ochre Amber (`#9A5B00` light) / `#F5B942` dark.
3. **Tabular Telemetry**: Every timer, countdown, and rep counter uses monospace/tabular numerals (`tnum`) paired with uppercase tracked micro-labels (`11sp`, `1.4sp` letter-spacing) so numbers never jitter.
4. **Thumb-Zone Ergonomics**: High-frequency impulse actions (**Lock App**, **Start Exercise**, **Save**) sit in the bottom third of the viewport, pinned above the navigation bar where one thumb can reach them effortlessly.
5. **Floor-Readable Camera HUD**: During push-ups, the user is ~1.5–2m away on the floor. Keep the camera unobstructed, show a thin edge-to-edge top progress bar, and display an oversized floating tabular rep counter.

---

## 3. Color Tokens

| Token | Light Mode | Dark Mode | Usage |
| :--- | :--- | :--- | :--- |
| `background` | `#F6F5F0` | `#0C0D0C` | App canvas |
| `surface` | `#FFFFFF` | `#141614` | Elevated sheets & modals |
| `surfaceVariant` | `#ECEAE2` | `#1D201D` | Subtle control fills & chips |
| `onBackground` / `onSurface` | `#111210` | `#F2F1EC` | Primary ink |
| `onSurfaceVariant` | `#5C5E58` | `#939790` | Secondary copy & micro-labels |
| `outline` / `outlineVariant` | `#E2E0D8` | `#252825` | `1dp` hairline dividers |
| `primary` | `#166534` | `#A3E635` | Earn Screen Time & active state |
| `onPrimary` | `#FFFFFF` | `#132600` | Text on primary CTA |
| `primaryContainer` | `#DCFCE7` | `#1E330A` | Earn badge / active status pill |
| `secondary` | `#D9481E` | `#FF6B3D` | Manual Push-up Lock & lock CTA |
| `onSecondary` | `#FFFFFF` | `#2E0B00` | Text on lock CTA |
| `secondaryContainer` | `#FFEDD5` | `#3D180C` | Lock badge |
| `tertiary` | `#9A5B00` | `#F5B942` | Setup needed / posture warning |

---

## 4. Typography Scale
- `displayLarge`: `64sp` Bold, `-2.0sp` tracking, `tnum` — Hero screen-time bank & floor-readable rep counter.
- `displayMedium`: `40sp` Bold, `-1.0sp` tracking, `tnum` — Blocking modal target rep numeral.
- `headlineMedium`: `24sp` SemiBold, `-0.4sp` tracking — Screen titles.
- `titleMedium`: `16sp` Medium — App names & setting rows.
- `bodyMedium`: `14sp` Regular — Supporting descriptions.
- `labelSmall`: `11sp` SemiBold `Monospace`, `1.4sp` tracking — Uppercase section micro-labels (`SCREEN TIME BANK · 2M/REP`) and policy tags (`EARN`, `LOCK · 20`).

---

## 5. Spacing & Radii
- **Grid**: Strict `4dp / 8dp` increments (`12dp`, `16dp`, `20dp`, `24dp`).
- **Screen Horizontal Padding**: `20dp`.
- **Corner Radii**:
  - Policy tags: `6dp` (crisp instrument tag).
  - Buttons & inputs: `12dp` (tactile, not bubbly pills).
  - Modals & bottom sheets: `16dp`–`20dp`.
  - Status pills: `50%` (capsule).
