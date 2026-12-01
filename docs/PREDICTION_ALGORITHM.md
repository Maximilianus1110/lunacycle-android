# LunaCycle Prediction & Cycle Calculation Algorithm (`docs/PREDICTION_ALGORITHM.md`)

All cycle construction and forecasting logic resides in `:core:domain` (`CycleCalculator`, `PredictionEngine`, `DateValidator`) using pure `java.time.LocalDate` calendar math (immune to DST 23h/25h transitions and timezone offsets).

---

## 1. Physiological Constants (`CycleDefaults`)

| Parameter | Default | Allowed Range |
|---|---|---|
| Cycle length | `28` days | `15 .. 60` days |
| Period duration | `5` days | `1 .. 14` days |
| Luteal phase | `14` days | `9 .. 18` days |
| Minimum separation gap between cycles | `10` days | `< 10` days grouped into same cycle |
| Long bleeding warning threshold | `8` days | Ongoing bleeding `> 8` days triggers warning |
| Rolling prediction window | `6` cycles | Up to last 6 non-outlier completed cycles |

---

## 2. Cycle Construction (`CycleCalculator`)

1. **Spotting Distinction (`F21`):** `FlowIntensity.SPOTTING` has `isMenstrualFlow == false`. Logging spotting never starts a new cycle or creates a `PeriodEpisode`. Logging `LIGHT`, `MEDIUM`, or `HEAVY` automatically synchronizes/extends a `PeriodEpisode`.
2. **Episode Normalization:** `normalizeEpisodes` filters future start dates, sorts chronologically, and merges overlapping or strictly adjacent episodes (`gap == 0` days) while preserving `>= 1` day gaps created by multi-day edit mode.
3. **10-Day Separation Rule (`MIN_CYCLE_SEPARATION_DAYS = 10`):** Episodes starting `< 10` days after the current cycle's Day 1 are grouped into the same `CycleRecord` (e.g., pause-and-resume bleeding). Episodes starting `>= 10` days later start a new `CycleRecord` and close the previous cycle.
4. **Cycle Length:** Computed strictly via `ChronoUnit.DAYS.between(cycleStart, nextCycleStart)`.

---

## 3. Outlier Detection & Weighted Rolling Average (`PredictionEngine`)

1. **Outlier Criteria (`CycleRecord.isOutlier`):**
   A completed cycle is flagged as an outlier if any of the following holds:
   - `cycleLengthDays < 18` (`OUTLIER_MIN_CYCLE_DAYS`)
   - `cycleLengthDays > 45` (`OUTLIER_MAX_CYCLE_DAYS`)
   - When at least `4` completed cycles exist (`OUTLIER_MEDIAN_MIN_CYCLES`), `|cycleLengthDays - median| > 10.0` (`OUTLIER_MEDIAN_DEVIATION_DAYS`).
   Outliers remain visible in `HistoryScreen` with an **Outlier / Ausreißer** badge, but are excluded from the rolling average unless all completed cycles are outliers (in which case the median is used, clamped to `[15..60]`).
2. **Linearly Weighted Rolling Average:**
   Up to the last `6` non-outlier completed cycles receive linear recency weights `1, 2, ..., k` (most recent cycle weighted highest), rounded and clamped to `[15..60]` days. Period duration uses the same weighted average over recent periods, clamped to `[1..14]` days.
3. **Overdue Handling:**
   If `today > nextPeriodStart`, `isOverdue = true` and `daysOverdue = ChronoUnit.DAYS.between(nextPeriodStart, today)` (never negative). `effectiveNextPeriodStart` shifts to `today.plusDays(1)` so projected cycles continue smoothly into the future.

---

## 4. Ovulation, Fertile Window & NFP Refinement

1. **Baseline Ovulation:** `nextCycleStart - lutealLength` (clamped so ovulation never falls inside active menstruation or on/after `nextCycleStart`).
2. **Fertile Window:** `[ovulationDate - 5 days, ovulationDate + 1 day]`, clamped within `[cycleStart + 1, nextCycleStart - 1]`.
3. **LH Test Confirmation:** The latest `LH_TEST == PEAK` (or `POSITIVE` fallback) in the current cycle shifts estimated ovulation to `testDate + 1` and sets `ovulationConfirmed = true`.
4. **3-over-6 BBT Thermal Shift:** Scans chronological undisturbed BBT readings (`!bbtDisturbed`) in the current cycle. When 3 consecutive undisturbed temperatures are each `>= baselineMax + 0.20 °C` above the preceding 6 undisturbed readings, `bbtCoverlineCelsius` is set to `baselineMax`, ovulation is refined to the day before the rise, and `ovulationConfirmed = true`.

---

## 5. Variability & Confidence (`CycleStatistics`)

- Sample standard deviation (`SD`) across completed cycle lengths determines `RegularityStatus`:
  - `< 2` completed cycles: `INSUFFICIENT_DATA` (`BASELINE` confidence, `±3` days)
  - `SD <= 3.0`: `REGULAR` (`HIGH` confidence when `>= 3` cycles, otherwise `MEDIUM`)
  - `3.0 < SD <= 7.0`: `SLIGHTLY_VARIABLE` (`MEDIUM` confidence)
  - `SD > 7.0`: `IRREGULAR` (`LOW` confidence)
- Uncertainty band `uncertaintyDays` is `ceil(SD)` clamped to `[1..14]` days.
