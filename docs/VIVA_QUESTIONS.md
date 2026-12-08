# Viva Questions & Answers — Smart Home Appliance Controller Simulator

Prepared specifically from the implemented Java 8, Swing, AWT, Graphics2D, Scheduling, Energy Monitoring, and Persistence architecture of this project.

---

## Section A: Core Java & OOP Design

**Q1. Why is `Switchable` designed as an interface while `Appliance` is an abstract class?**
`Switchable` defines only a pure behavioral capability contract (`turnOn()`, `turnOff()`, `isOn()`) without storing state. `Appliance` is an abstract base class because all appliances share state fields (`id`, `name`, `powerRatingWatts`, `state`, `operatingDurationSeconds`, `energyConsumptionKwh`) and shared accumulation code (`accumulateSimulationTime`), while forcing subclasses to override `getCurrentPowerWatts()`, `getApplianceType()`, and `getStatusSummary()`.

**Q2. How is polymorphism used in `SmartHomeManager`?**
`SmartHomeManager` stores all devices in a single collection of type `List<Appliance>`. When computing `getTotalActivePowerWatts()` or `getTotalEnergyKwh()`, it iterates over `Appliance` references and calls `getCurrentPowerWatts()`—at runtime JVM dynamic dispatch invokes the specific `Light`, `Fan`, or `AirConditioner` implementation.

**Q3. How do you enforce encapsulation in your model classes?**
Fields like `speed` in `Fan`, `temperatureC` and `mode` in `AirConditioner`, `energyConsumptionKwh` in `Appliance`, and `schedules` in `Scheduler` are `private`. External callers can only modify them through synchronized mutator methods that validate bounds before updating state, and getters like `Scheduler.getSchedules()` return unmodifiable list copies.

**Q4. Why did you use Java enums (`ApplianceState`, `ACMode`, `ScheduleAction`, `ScheduleRepeat`) instead of raw strings or integers?**
Enums guarantee compile-time type safety, eliminate invalid magic strings (like `"cooll"` or `"ON "` typos), support clean `switch` statements, and carry display labels (`getLabel()`).

**Q5. What is `InvalidSettingException` and why is it a checked exception?**
`InvalidSettingException` extends `Exception` (`serialVersionUID = 1L`). Making it a checked exception forces UI callers (`SecondaryViews`, `SmartHomeState`) to handle invalid Fan speeds (`<1` or `>5`), AC temperatures (`<16` or `>30`), tariffs (`<0` or `>500`), malformed calendar dates, or duplicate IDs explicitly instead of silently accepting bad data.

**Q6. When an invalid setting is passed (e.g., Fan speed `9`), what happens to the existing setting?**
Validation occurs *before* field mutation. `setSpeed(9)` throws `InvalidSettingException`, so `this.speed` retains its previous valid value without partial state corruption.

---

## Section B: Java Swing, AWT & Graphics2D

**Q7. What is the difference between Java AWT and Java Swing in this project?**
AWT (`java.awt.*`) provides foundational event classes, layouts (`BorderLayout`, `CardLayout`, `GridBagLayout`), colors, fonts, and the `Graphics2D` drawing pipeline. Swing (`javax.swing.*`) provides lightweight cross-platform components (`JFrame`, `JPanel`, `JButton`, `JToggleButton`, `JLayeredPane`, `Timer`) rendered on top of AWT.

**Q8. Why is `Graphics2D` used instead of basic `Graphics`?**
`Graphics2D` provides anti-aliasing (`RenderingHints.KEY_ANTIALIASING`), LCD subpixel text crispness (`KEY_TEXT_ANTIALIASING`), smooth gradient fills (`GradientPaint`), rounded rectangles (`RoundRectangle2D`), ellipses (`Ellipse2D`), and Bezier vector curves (`Path2D`) used in `RoundedPanel`, `EnergyChartPanel`, and `VectorArt`.

**Q9. Why do custom `paintComponent` methods call `(Graphics2D) g.create()` and `g2.dispose()`?**
Creating a copy isolates transforms, strokes, clips, and paint settings for that component so they do not bleed into sibling or child components, and `dispose()` releases the temporary graphics context immediately.

**Q10. How did you create the overlapping Welcome Banner and Summary Cards effect?**
`SmartHomeDashboard.BannerPlusSummaryPanel` uses a `JLayeredPane` where `WelcomeBanner` sits on the background layer and the 4-card `SummaryCard` row (`Lights`, `Fan`, `AC`, `Total Energy`) sits on a higher layer positioned to overlap the lower edge of the banner dynamically on resize.

**Q11. How does sidebar navigation switch screens without opening multiple popup windows?**
`SmartHomeDashboard` uses a `CardLayout` inside `cardsContainer` keyed by `NavSection.name()` (`DASHBOARD`, `APPLIANCES`, `ENERGY`, `SCHEDULER`, `SETTINGS`, `ABOUT`). Clicking a sidebar item updates `SmartHomeState.setActiveSection(...)`, which flips the visible card cleanly.

**Q12. What makes `CustomToggleButton` animate smoothly?**
`CustomToggleButton` tracks a float `thumbProgress` (`0.0f` to `1.0f`) and starts a `16 ms` Swing `Timer` (~60 FPS) whenever toggled, interpolating `thumbProgress += diff * 0.30f` until it reaches the target and stops itself.

---

## Section C: Event Handling, Collections & Thread Safety

**Q13. Which event listeners are used across the UI and model layers?**
The application uses `ActionListener` (buttons and timers), `MouseAdapter` (hover/click states on cards and sidebar items), `WindowAdapter` (`windowClosing` cleanup/flush), plus custom Observer interfaces: `SmartHomeState.StateListener` and `Scheduler.ExecutionListener`.

**Q14. Which Java Collections classes are used in the project and why?**
- `ArrayList` for dynamic lists of `Appliance`, `Schedule`, `EnergyPoint`, and `executionLog` (preserving insertion/chronological order).
- `EnumMap<NavSection, NavItemButton>` in `SidebarPanel` for fast enum-keyed sidebar lookup.
- `EnumSet<DayOfWeek>` in `Schedule` for compact, fast representation of selected weekdays.
- `LinkedHashMap` in `EnergyMonitor` for deterministic category ordering (`Light`, `Fan`, `Air Conditioner`).
- `Collections.unmodifiableList(...)` / `Collections.unmodifiableSet(...)` to protect internal lists from external mutation.

**Q15. What is the Event Dispatch Thread (EDT), and why must Swing UI updates run on it?**
Swing components are not thread-safe; all creation, layout, and mutation must occur on the single Event Dispatch Thread. `Main` launches `SmartHomeDashboard` inside `SwingUtilities.invokeLater`, and `SmartHomeState.notifyListeners()` checks `SwingUtilities.isEventDispatchThread()`, marshaling off-EDT notifications via `invokeLater`.

**Q16. How are domain model classes kept thread-safe if accessed by background tests or timers?**
Shared mutators and getters across `Appliance`, `Fan`, `AirConditioner`, `SmartHomeManager`, `EnergyMonitor`, `Schedule`, `Scheduler`, `SmartHomeState`, and `PersistenceManager` use `synchronized` methods, and iteration operates over defensive copies (e.g., `new ArrayList<Schedule>(schedules)`).

**Q17. How do you avoid leaking the simulation `Timer` when closing the window?**
`SmartHomeDashboard` stores `simulationTimer` as an instance field and calls `simulationTimer.stop()` inside both `windowClosing` and overridden `dispose()`, ensuring no Swing timer thread keeps running or fires after disposal.

---

## Section D: Simulation, Energy & Tariff Calculation

**Q18. How does the simulation clock advance in real time without freezing the UI?**
`SmartHomeDashboard` configures a non-blocking `javax.swing.Timer` firing every `1000 ms` (`1` real second) on the EDT. When `Simulation Active` is enabled, each tick advances simulated time by `state.getSimulationStepSeconds()` (`15.0s` default, configurable in Settings).

**Q19. What formula calculates energy consumption, and how is it coded?**
The standard electrical energy formula is:
`Energy (kWh) = Power (W) × Operating Time (hours) / 1000`
Implemented in `EnergyMonitor.calculateEnergyKwh(powerWatts, hours)` and called by `Appliance.accumulateSimulationTime(deltaSeconds)` using `hours = deltaSeconds / 3600.0`.

**Q20. What happens to energy consumption when an appliance is OFF?**
`getCurrentPowerWatts()` returns `0.0` whenever `isOn()` is `false` (and `accumulateSimulationTime` returns `0.0` early). Thus an OFF appliance draws `0 W`, stops increasing `operatingDurationSeconds`, and retains its previously accumulated `kWh`.

**Q21. Does toggling an appliance ON and OFF repeatedly reset its energy counter?**
No. Cumulative fields (`operatingDurationSeconds` and `energyConsumptionKwh`) only grow across active intervals. Toggling OFF then ON preserves prior usage unless the user explicitly resets energy counters.

**Q22. Why does the default dashboard start at `1.45 kWh` instead of `0.00 kWh`?**
`SmartHomeManager.createDefaultHome()` seeds a realistic morning baseline from `6:00 AM` to `10:24 AM` (`Light 1`: `0.05 kWh`, `Fan`: `0.20 kWh`, `AC`: `1.20 kWh`, totaling `1.45 kWh`), matching a residential mid-morning state while keeping all numbers 100% mathematically consistent (`1.45 kWh × ₹12 = ₹17.40`).

**Q23. How does `Fan` or `AirConditioner` power wattage change when settings change?**
`Fan.getWattsForSpeed(int)` maps speeds `1..5` to `20, 35, 50, 65, 80 W`. `AirConditioner.computeSimulatedWatts(mode, temperatureC)` computes mode-dependent load (e.g., `24°C COOL = 1200 W`, `FAN = 140 W`, `HEAT = 1250 W + delta*40`, `AUTO = 950 W + |24-T|*25`).

**Q24. How is electricity cost calculated, and why does tariff change leave `kWh` unchanged?**
`EnergyMonitor.getEstimatedCost()` multiplies total accumulated `kWh` by `ratePerKwh`. Because `ratePerKwh` is only a pricing multiplier, changing tariff (e.g., `₹12` to `₹10`) immediately recalculates cost (`₹36.60` -> `₹30.50` on `3.05 kWh`) without modifying physical/simulated energy usage.

---

## Section E: Smart Scheduler

**Q25. How does `SmartHomeState.tickSimulation` prevent long fast-forward steps from skipping a schedule or skewing energy?**
Long elapsed intervals are sliced into chunks of at most `60` simulated seconds (`MIN_SLICE = 60.0`), advancing energy, clock, and `Scheduler.evaluate` sequentially per slice so scheduled ON/OFF events take effect at the right simulated time.

**Q26. What if a single tick jumps across multiple minutes (e.g., `300s` step jumping `06:58` to `07:03`)?**
`Scheduler.evaluate(Calendar, SmartHomeManager)` advances a minute cursor (`cursor.add(Calendar.MINUTE, 1)`) from `lastEvaluatedClock` to `targetMin` (capped safely at `10080` minutes), evaluating every intermediate minute in chronological order so a `07:00` schedule still fires!

**Q27. How do you stop a schedule from firing 4 times if the timer ticks every 15 simulated seconds within the same minute?**
Each `Schedule` stores `lastExecutedDateKey` (`yyyy-MM-dd`). Wait — why does `lastExecutedDateKey` prevent duplicate execution across 4 ticks in one minute? Because `shouldTriggerAt(dateKey, ...)` checks `if (dateKey != null && dateKey.equals(lastExecutedDateKey)) return false;`. Once executed on that simulated date, it cannot execute again until a new date arrives (or for `ONCE`, never again since `completed = true`).

**Q28. How are `ONCE`, `DAILY`, and `WEEKDAYS` repeat patterns differentiated?**
- `ONCE`: Fires once at matching `hour24:minute` and calls `markExecuted`, setting `completed = true` so it stays inactive thereafter even if toggled or advanced to future days.
- `DAILY`: Fires once per distinct `dateKey` (`yyyy-MM-dd`) at matching `hour24:minute`.
- `WEEKDAYS`: Checks `weekdays.contains(dayOfWeek)` via `EnumSet<DayOfWeek>` in addition to time and date key checks.

**Q29. Why does `Scheduler` cap minute-cursor steps at `10080` minutes and synchronize baseline on initialization?**
Capping at `10080` (7 days) prevents an accidental huge clock jump or corrupted future timestamp from freezing the UI thread in an unbounded loop, while `syncClockBaseline` ensures schedules in the past before startup do not trigger unexpectedly at launch.

---

## Section F: Persistence, Recovery & Testing

**Q30. Where does the application save data on Windows, and why not inside `src\`?**
`PersistenceManager.resolveDefaultStorageDirectory()` resolves `%LOCALAPPDATA%\SmartHomeSimulator\` on Windows (and `~/.smarthome-simulator` on Unix-like OS). Storing user data outside `src\` keeps source code clean, avoids permission problems in read-only install directories, and preserves user state across rebuilds.

**Q31. Which four files are stored in the persistence directory?**
1. `settings.properties` (tariff, currency, simulation active/live-clock flags, step seconds)
2. `appliances.properties` (appliance specs, states, Fan speed, AC temp/mode, duration, kWh)
3. `schedules.properties` (schedules, sequence ID, weekdays, completion, `lastExecutedDateKey`)
4. `energy-history.properties` (simulation clock date/time, elapsed seconds, `EnergyPoint` history)

**Q32. How does `PersistenceManager` protect against corrupted writes if the program crashes mid-save?**
`writePropertiesSafely` writes first to `<file>.tmp`, copies the existing `<file>` to `<file>.bak`, and moves `.tmp` over the target using `Files.move(..., ATOMIC_MOVE, REPLACE_EXISTING)` (with non-atomic fallback). This ensures the target file is never left half-written.

**Q33. What happens on startup if someone manually corrupts `settings.properties`?**
`loadPropertiesSafely` catches the parse exception, leaves the corrupted file untouched on disk for diagnostics, records a user-facing warning (`recoveryWarnings`), checks `<file>.bak` for a valid backup, and falls back to validated defaults if no healthy backup exists—then `Main` displays a recovery summary dialog.

**Q34. What is the difference between "Reset Energy & History" and "Complete Factory Reset"?**
- **Reset Energy & History (`resetEnergySimulation`)**: Clears appliance operating seconds, `kWh`, and chart snapshots to `0.0`, but keeps user-added appliances, schedules, tariff rate, and currency.
- **Complete Factory Reset (`resetAllToDefaults`)**: Rebuilds the default home (`1.45 kWh`, `₹12.00` tariff, default 4 appliances, default 2 schedules) and persists it cleanly.

**Q35. How did you verify calendar date validation in Settings?**
`EnergyMonitor.setSimulationDateTime` checks year bounds (`1970..2100`), month bounds (`1..12`), and validates `day` against `Calendar.getActualMaximum(Calendar.DAY_OF_MONTH)` on a clean first-of-month calendar, throwing `InvalidSettingException` for impossible dates like February 30 instead of letting `Calendar` silently roll into March.

**Q36. Why did you compile with `--release 8`?**
Using `javac --release 8` compiles bytecode (`class version 52.0`) and verifies standard library API usage strictly against Java 8, ensuring our build runs identically on Java 8 JRE (`1.8.0_441`) as well as newer runtimes like JBR 25.

**Q37. What automated tests were written and how many assertions passed?**
Five self-contained Java test suites under `test\smarthome\` (`SmartHomePhase2Test` — 67, `SmartHomePhase3Test` — 44, `SmartHomePhase4Test` — 42, `SmartHomePhase5Test` — 52, and `SmartHomeFinalIntegrationTest` — 70) passed **`275` total assertions** with zero failures on both JBR 25 and Java `1.8.0_441`.

**Q38. Why does the test suite use temporary directories (`Files.createTempDirectory`) for persistence tests?**
Using isolated temporary directories per test guarantees automated tests never overwrite or depend on the user's real `%LOCALAPPDATA%\SmartHomeSimulator\` data, and `deleteDirQuiet` cleans them up in `finally` blocks.

**Q39. What happens when `WINDOW_CLOSING` occurs in `SmartHomeDashboard`?**
The attached `WindowAdapter` stops `simulationTimer` cleanly and calls `state.saveNow()` so any pending changes since the last periodic auto-save are flushed to disk before the JVM exits.

**Q40. What are the main limitations of the simulator and how could it be extended cleanly?**
Current limitations include software-only simulation (no physical smart plugs), single-home profile, flat per-kWh tariff rather than utility slabs, and `.properties` storage rather than SQL. Because `Switchable` and `Appliance` decouple behavior from UI, adding hardware MQTT/HTTP relays, new appliance subclasses (Heater/EV Charger), or CSV export requires minimal changes to the dashboard.
