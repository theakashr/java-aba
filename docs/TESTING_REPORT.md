# Testing Report — Smart Home Appliance Controller Simulator

## 1. Test Environment & Build Verification

- **Project Directory**: `d:\java-project`
- **Target Bytecode Compatibility**: Java 8 (`--release 8`, UTF-8 encoding)
- **Compiler Used (`build.bat`)**: `C:\Program Files\Android\Android Studio\jbr\bin\javac.exe --release 8 -Xlint:-options -encoding UTF-8`
- **Runtime Environments Verified**:
  1. JetBrains Runtime (JBR 25.0.3)
  2. Java 8 JRE (`1.8.0_441` on Windows `PATH`)
- **Build Result**: Clean `cmd /c build.bat` wipes `out\` and compiles all `36` `.java` source files under `src\smarthome\` with exit code `0` (`Build succeeded! Output in out\`). Zero warnings or errors encountered.

---

## 2. Automated Test Suite Summary

All 6 test classes under `d:\java-project\test\smarthome\` were compiled with `--release 8` and executed end-to-end on **both JBR and Java 8 (`1.8.0_441`)** after all fixes were applied.

| Test Class | Scope | Assertions | JBR Result | Java 8 Result | Status |
|---|---|---:|---|---|---|
| `smarthome.SmartHomePhase2Test` | Core OOP logic, bounds validation, polymorphism, Swing sync | 67 | Passed (67/67) | Passed (67/67) | PASS |
| `smarthome.SmartHomePhase3Test` | Energy kWh formula, tariff/cost math, chart data, UI sync | 44 | Passed (44/44) | Passed (44/44) | PASS |
| `smarthome.SmartHomePhase4Test` | Smart Scheduler (ONCE/DAILY/WEEKDAYS), midnight, CRUD, EDT sync | 42 | Passed (42/42) | Passed (42/42) | PASS |
| `smarthome.SmartHomePhase5Test` | Local `.properties` persistence, `.bak`/corruption recovery, resets | 52 | Passed (52/52) | Passed (52/52) | PASS |
| `smarthome.SmartHomeFinalIntegrationTest` | End-to-end GUI, logic, energy, scheduler & persistence integration | 70 | Passed (70/70) | Passed (70/70) | PASS |
| `smarthome.SmartHomeSchedulerBugFixTest` | Light ON/OFF, Fan/AC, Live Clock, backwards reset, missing ID & Task 6 demo | 49 | Passed (49/49) | Passed (49/49) | PASS |
| **Total** | **6 Automated Suites** | **324** | **324 Passed** | **324 Passed** | **100% PASS** |

---

## 3. Detailed Test Cases

### 3.1 Phase 2 — Core OOP Appliance Logic (`SmartHomePhase2Test`)

| Method / Case | Purpose | Expected Result | Observed Actual Result | Status |
|---|---|---|---|---|
| `testLightLogic` | Verify `Light` ON/OFF state, power rating (`15 W`), and `2h` runtime accumulation | `0 W` when OFF, `15 W` when ON, `0.030 kWh` after `2h`, zero growth when OFF for `3h` | Matches expected values exactly (`67` total suite assertions passed) | PASS |
| `testFanLogicAndValidation` | Verify `Fan` default speed (`3`), speeds `1..5`, invalid speed rejection (`0, -2, 6, 99`), and `50 W * 1h` kWh | Invalid speeds throw `InvalidSettingException` retaining speed `5`; speed `3` draws `50 W` -> `0.050 kWh` | Rejected invalid speeds cleanly; retained prior value; `0.050 kWh` computed | PASS |
| `testACLogicAndValidation` | Verify `AirConditioner` defaults (`24°C COOL`), bounds `16..30°C`, all 4 `ACMode`s, and `1200 W * 0.5h` | Rejects `10, 15, 31, 45°C` keeping `24°C`; `0.600 kWh` for `0.5h` COOL | All bounds, modes, and kWh math passed | PASS |
| `testManagerAndPolymorphism` | Verify `SmartHomeManager` registration, duplicate ID check, and polymorphic active power sum | Rejects duplicate `l1`; active sum = `10 + 65 + 1200 = 1275 W` then `1210 W` when fan OFF | Polymorphic aggregation and lookup verified | PASS |
| `testEnergyCalculationsAndPersistence` | Verify `EnergyMonitor.calculateEnergyKwh(1200, 1.5)` and cumulative ON/OFF runtime (`1h + 0.5h`) | Formula equals `1.80 kWh`; cycling `100 W` light ON/OFF accumulates `0.150 kWh` without reset | Exact match (`9000s` total clock elapsed) | PASS |
| `testDashboardUISync` | Verify `SmartHomeDashboard`, `SmartHomeState` (`1.45 kWh` baseline), error propagation, and 5 `SecondaryViews` | All secondary panels build cleanly; invalid `35°C` throws; `tickSimulation(60)` grows kWh | UI and state model synchronized cleanly on EDT | PASS |

### 3.2 Phase 3 — Energy Monitoring & Cost Estimation (`SmartHomePhase3Test`)

| Method / Case | Purpose | Expected Result | Observed Actual Result | Status |
|---|---|---|---|---|
| `test1LightEnergy` | Test 1: `10 W` Light for `5` hours | `0.05 kWh` | `0.05 kWh` (`44` total suite assertions passed) | PASS |
| `test2FanEnergy` | Test 2: `75 W` Fan for `8` hours | `0.60 kWh` | `0.60 kWh` | PASS |
| `test3AirConditionerEnergy` | Test 3: `1200 W` AC (`24°C COOL`) for `2` hours | `2.40 kWh` | `2.40 kWh` | PASS |
| `test4TotalEnergyAndCostAndTariffChange` | Tests 4–6: Combined total, tariff ₹12 -> ₹10 update, and invalid tariff rejection | `3.05 kWh`; `₹36.60` at `₹12/kWh`, updated to `₹30.50` at `₹10/kWh`; rejects `-1, -50, 501, NaN, Infinity` | Exact `3.05 kWh`, `₹36.60` -> `₹30.50`; invalid tariffs rejected retaining `10.0` | PASS |
| `test7ApplianceOffStopsAccumulation` | Test 7: OFF appliance consumes `0 W` and stops energy growth | After `2h` ON (`0.10 kWh`) and `5h` OFF, stays `0.10 kWh` & `2.0h` | Zero drift while OFF | PASS |
| `test8MultipleStateChangesConsistent` | Test 8: Repeated ON/OFF toggling (`4` cycles of `0.5h` ON / `0.5h` OFF on `20 W` Light) | `2.0h` ON duration, `0.04 kWh` total | Exact `2.0h` and `0.04 kWh` | PASS |
| `test9ChartUsesCalculatedSimulationData` | Test 9: Verify `EnergyPoint` series reflects `0.000 kWh` zero-start and simulated snapshots | Zero-start chart has `0.000 kWh`; default home chart matches `getTotalEnergyKwh()` | Chart points driven strictly by simulated energy | PASS |
| `test10GuiSyncAndResponsivePanels` | Test 10: Verify Swing dashboard (`1086x606`), tariff update (`₹17.40` -> `₹14.50`), and Energy/Settings views | Applies valid tariff cleanly; rejects `-5.0` keeping `10.0`; renders views without error | Responsive UI layout & synchronization verified | PASS |

### 3.3 Phase 4 — Smart Scheduler & Automation (`SmartHomePhase4Test`)

| Method / Case | Purpose | Expected Result | Observed Actual Result | Status |
|---|---|---|---|---|
| `test1And2LightOnOffSchedules` | Tests 1–2: Scheduled Light ON at `07:00` and OFF at `07:30` | Light turns ON at `7:00 AM` and OFF at `7:30 AM` | Executed automatically (`42` total suite assertions passed) | PASS |
| `test3FanSchedulePreservesSpeed` | Test 3: Scheduled Fan ON/OFF retains custom speed (`4`) | Fan turns ON/OFF at `08:15`/`08:45` keeping speed `4` | Speed `4` preserved across schedule actions | PASS |
| `test4AcSchedulePreservesTempAndMode` | Test 4: Scheduled AC ON/OFF retains custom `21°C` and `HEAT` mode | AC turns ON/OFF at `21:30`/`22:00` preserving `21°C HEAT` | Settings preserved accurately | PASS |
| `test5DisabledScheduleDoesNotExecute` | Test 5: Disabled schedule must be skipped | Disabled schedule at `09:15` leaves Light OFF at `09:30` | Light stayed OFF | PASS |
| `test6DailyScheduleAcrossDays` | Test 6: `DAILY` schedule runs once per simulated day | Executes on Day 1 (`07:05`), skips early on Day 2 (`06:50`), runs on Day 2 (`07:05`) | Executed twice across 2 days (`count == 2`) | PASS |
| `test7WeekdayScheduleSelection` | Test 7: `WEEKDAYS` schedule runs only on selected days (`MONDAY`, `WEDNESDAY`) | Skips Sun & Tue; executes Mon & Wed | Exact weekday filtering verified | PASS |
| `test8OnceScheduleCompletesAndDoesNotRepeat` | Test 8: `ONCE` schedule becomes `Completed` and never repeats | Marks `completed=true`, label `Completed`, stays skipped after toggling and `+24h` | One-time execution enforced | PASS |
| `test9MidnightBoundaryDateProgression` | Test 9: Schedule at `00:05` after midnight rollover (`Apr 27` -> `Apr 28`) | Calendar rolls to `Apr 28, 2025` (Monday) and fires `00:05` schedule | Date rolled over and Monday schedule executed | PASS |
| `test10FastSimulationSpeedTriggersAccurately` | Test 10: `300s` (5-min) simulation step jumping `06:58` -> `07:03` catches `07:00` schedule | `07:00` minute scanned and Light turned ON | Minute-cursor iteration prevented skipped trigger | PASS |
| `test11EnergyAccumulationStartsAndStopsOnSchedule` | Test 11: Scheduled AC ON (`07:00`) -> OFF (`09:00`) at `1200 W` | Accumulates exactly `2.40 kWh` and `₹28.80` then stops AC | Exact `2.40 kWh` & `₹28.80` | PASS |
| `test12NoDuplicateExecutionWithinSameMinute` | Test 12: Multiple `15s` ticks within minute `10:54` | Executes once (`execCount == 1`) | Duplicate execution guard verified | PASS |
| `test13ScheduleEditingAndAtomicValidation` | Test 13: Failed edit keeps prior schedule; valid edit executes at new time | Empty name / `hour=25` throws keeping `"Orig"`; valid edit to `10:15` Fan ON executes | Atomic validation and execution passed | PASS |
| `test14ScheduleDeletionStopsExecution` | Test 14: Deleted schedule never runs | Removed from list; clock passing `10:10` leaves Light OFF | Deletion verified | PASS |
| `test15UiSynchronizationAndSchedulerView` | Test 15: Default `sch-1` (`Turn OFF Light 1` at `10:54 AM`) updates Dashboard & log | Light 1 turns OFF, power `0 W`, feedback message recorded | UI & log synced cleanly | PASS |
| `test16ValidationRejectsInvalidInputs` | Test 16: Reject empty name, bad hour (`-1`, `24`), bad min (`60`), empty weekdays, null action, duplicate ID | All 7 invalid configurations throw `InvalidSettingException` | All invalid inputs rejected cleanly | PASS |

### 3.4 Phase 5 — Persistence & Recovery (`SmartHomePhase5Test`)

| Method / Case | Purpose | Expected Result | Observed Actual Result | Status |
|---|---|---|---|---|
| `test1StorageInitializationAndPath` | Test 1: Verify `%LOCALAPPDATA%\SmartHomeSimulator\` path outside `src` & file creation | Creates all 4 `.properties` files cleanly | Path outside `src` and 4 files verified (`52` total suite assertions passed) | PASS |
| `test2And3And4AppliancesFanAndAcPersistence` | Tests 2–4: Persist Lights, Fan (`5`, `80 W`), AC (`OFF`, `19°C`, `HEAT`) without duplicates | Reloads 4 appliances with exact state, speed, temp, mode | Exact reload confirmed | PASS |
| `test5And6TariffAndSimulationSpeedPersistence` | Tests 5–6: Persist `₹14.50` tariff, `60s` step, paused & live-clock flags | Restores exact tariff, currency, and simulation toggles | Exact reload confirmed | PASS |
| `test7And8And9SchedulePersistenceStatusAndNoDuplicateRun` | Tests 7–9: Persist `ONCE` (Completed), `DAILY` (`2025-04-27`), disabled `WEEKDAYS` | Same-day restart does not re-run; next day runs `DAILY` only | Metadata and duplicate suppression survived restart | PASS |
| `test10EnergyHistoryPersistenceWithoutShutdownDrift` | Test 10: Preserve kWh, chart points, and clock with `0` phantom growth across closed time | Restores exact saved kWh, series size, and simulated time | Zero shutdown drift verified | PASS |
| `test11EnergyResetAndCompleteResetPersistence` | Test 11: Verify Energy Reset (`0.0 kWh`, keeps `₹15.0` & 3 schedules) vs Complete Reset (`1.45 kWh`, `₹12`, 2 schedules) | Both reset modes persist accurately across reloads | Both reset levels verified | PASS |
| `test12CorruptedAndInvalidFileRecovery` | Test 12: Recover from malformed `settings.properties` (`\uZZZZ`), invalid speed/temp (`99`), and mixed valid/invalid schedules | Preserves corrupt file on disk, logs warnings, repairs invalid fields, keeps `"Valid Morning"` | Graceful recovery without crash | PASS |
| `test13MissingFilesFallbackToDefaults` | Test 13: Recover when `settings.properties` / `schedules.properties` are missing | Restores `₹12.0` default tariff and 2 default schedules | Clean fallback verified | PASS |
| `test14AutomaticSavingOnStateChanges` | Test 14: Auto-save triggers automatically on toggles, settings, and schedule creation | Reload sees all changes without calling `saveNow()` | Auto-save verified | PASS |
| `test15DashboardStartupRestoration` | Test 15: Restore custom state straight into `SmartHomeDashboard` on Swing EDT | Restores Fan `4`, AC `26°C AUTO`, tariff `9.5`, and builds views | EDT startup restoration verified | PASS |

### 3.5 Final End-to-End Integration Suite (`SmartHomeFinalIntegrationTest`)

| Method / Case | Purpose | Expected Result | Observed Actual Result | Status |
|---|---|---|---|---|
| `testDashboardStartupAndShutdown` | Verify `JFrame` title, all 6 `NavSection` switches, 5 secondary views, and `WINDOW_CLOSING` timer stop & persistence flush | Window initializes at `1086x606`, all views populate, files written on close | Passed (`70` total suite assertions passed) | PASS |
| `testApplianceRegistrationAndControls` | Verify Light/Fan/AC registration, duplicate ID rejection, speed `5` (`80 W`), AC modes (`COOL/FAN/HEAT/AUTO`) | All watts and mode transitions match formulas; OFF = `0 W` | Passed | PASS |
| `testInvalidInputHandling` | Verify rejection of invalid fan speeds, AC temps, tariffs (`-0.01, -20, 500.5, NaN`), calendar date (`Feb 30, 2025`), and malformed schedule | Every invalid call throws `InvalidSettingException` and leaves previous state intact | Passed | PASS |
| `testEnergyCostTariffAndChartIntegration` | Verify combined simulation (`0.05 + 0.60 + 2.40 = 3.05 kWh`), `₹36.60` @ `₹12`, update to `₹30.50` @ `₹10`, and chart endpoint | Total kWh, cost, and latest `EnergyPoint` agree | Passed | PASS |
| `testSchedulerOnceDailyWeekdayMidnightAndEnergy` | Verify `ONCE`, Monday-only `WEEKDAYS` across midnight (`Apr 27` -> `Apr 28`), `DAILY` AC OFF (`1.20 kWh`), edit, delete, and same-minute dedupe | Exact `1.20 kWh` accumulated; Tuesday skips Mon-only AC while `DAILY` runs again | Passed | PASS |
| `testPersistenceSaveRestoreCorruptionAndReset` | Verify save/reload, energy-only reset vs full reset, `.bak` backup restoration on corrupt primary file, and clean default fallback without `.bak` | Restores `.bak` (`13.5`) with warning when `.bak` exists; restores factory default (`12.0`) when `.bak` absent | Passed | PASS |

---

## 4. Phase 6 Fixes Verified During Final Audit

1. **`build.bat` Clean Compilation**: Cleared stale `.class` artifacts from `out\` before each build so deleted Phase 1 helper classes never linger in the build output.
2. **Strict Calendar Date Validation (`EnergyMonitor.setSimulationDateTime`)**: Added range checks for year (`1970..2100`), month (`1..12`), and actual calendar day bounds (`Calendar.getActualMaximum(Calendar.DAY_OF_MONTH)`) so invalid dates such as Feb 30 throw `InvalidSettingException` instead of rolling into March.
3. **Currency Trimming on Load (`PersistenceManager`)**: Trimmed persisted currency values before whitelist matching (`₹`, `$`, `€`, `£`).
4. **Swing Timer Lifecycle Cleanup (`SmartHomeDashboard`)**: Stopped the `1000 ms` `simulationTimer` cleanly during `windowClosing` and overridden `dispose()`.
5. **Appliance Management Field Sync (`SecondaryViews`)**: Synchronized unfocused custom speed/temperature `JTextField`s when external dashboard controls update the shared model.

---

## 5. Known Limitations

1. **Software Simulation Only**: Energy readings and appliance switching represent deterministic mathematical models, not physical IoT/hardware sockets or utility meters.
2. **Single-Residential Instance**: Simulates one home instance per `%LOCALAPPDATA%\SmartHomeSimulator\` user profile without multi-user login or networked synchronization.
3. **Flat Tariff Model**: Electricity cost estimation multiplies cumulative kWh by a single user-configurable flat tariff (`ratePerKwh`), rather than slab-wise or time-of-use utility billing.
4. **Local `.properties` Storage**: Persistence relies on local atomic `.properties` files (`.tmp` + `.bak`) instead of a SQL database, keeping the application zero-dependency under Java 8.
