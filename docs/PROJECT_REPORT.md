# PROJECT REPORT

---

## 1. Title Page Details

- **Project Title**: Smart Home Appliance Controller Simulator
- **Domain**: Desktop Application Development / Object-Oriented Software Simulation
- **Technology Stack**: Core Java (Java 8 Compatible), Java Swing, Java AWT, Java 2D (`Graphics2D`), Standard Java Libraries (`java.nio.file`, `java.util`, `java.time`)
- **Project Type**: Academic Mini/Major Project (2nd Year Computer Science & Engineering)
- **Workspace Root**: `d:\java-project`
- **Build Target**: `--release 8` (Verified on JRE `1.8.0_441` and JetBrains Runtime 25)

---

## 2. Abstract

Electricity consumption in domestic households is rising steadily, yet users rarely have a visual, risk-free tool to understand how individual appliances affect hourly energy draw and monthly electricity costs. Hardware smart-home setups require physical microcontrollers, smart relays, and sensors that can be costly for academic learning and rapid software experimentation.

The **Smart Home Appliance Controller Simulator** is a native **Java 8 desktop application** built exclusively using **Java Swing, Java AWT, and Java 2D (`Graphics2D`)** with zero external third-party dependencies. It models household appliances—Smart Lights (`Light`), a multi-speed Fan (`Fan`), and a mode-aware Air Conditioner (`AirConditioner`)—using clean Object-Oriented Programming (OOP) principles under a `Switchable` and `Appliance` hierarchy managed by `SmartHomeManager`. A deterministic simulation engine (`EnergyMonitor`) computes energy consumption in kilowatt-hours (`kWh`), tracks operating durations, plots real-time usage trends (`EnergyChartPanel`), and estimates electricity bills from configurable tariff rates and currency symbols. An automated clock-driven scheduler (`Scheduler`) supports one-time (`ONCE`), `DAILY`, and `WEEKDAYS` triggers with midnight rollover handling and duplicate-execution suppression. Application state, schedules, energy history, and user preferences are automatically stored locally via `PersistenceManager` using atomic temporary writes and backup rotation (`settings.properties`, `appliances.properties`, `schedules.properties`, `energy-history.properties`) under `%LOCALAPPDATA%\SmartHomeSimulator\`, complete with safe recovery from missing or corrupted files. Automated verification across five test suites (`275` total assertions) confirms correctness on both modern JREs and Java 8 (`1.8.0_441`).

---

## 3. Introduction

Modern smart-home platforms give homeowners centralized control over lighting, ventilation, and climate appliances along with visibility into real-time power draw. From a software engineering standpoint, designing such a system exercises core undergraduate computer science concepts: class hierarchies, encapsulation, polymorphism, custom exception handling, graphical user interface design on an Event Dispatch Thread (EDT), discrete-time simulation, event-driven scheduling, and fault-tolerant file persistence.

Rather than relying on web wrappers or external UI toolkits, this project builds a responsive, custom-drawn native desktop control center entirely in Java. Custom `Graphics2D` components—such as frosted gradient panels (`RoundedPanel`), animated toggle switches (`CustomToggleButton`), gradient pill buttons (`GradientButton`), glowing pill badges (`StatusBadge`), vector illustrations (`VectorArt`), and a dynamically scaled cubic-style energy trend chart (`EnergyChartPanel`)—deliver a polished visual interface integrated cleanly with domain models and persistent storage.

---

## 4. Problem Statement

Conventional residential appliance usage suffers from three practical challenges:

1. **Lack of Immediate Energy Feedback**: Users turn Lights, Fans, and Air Conditioners ON and OFF without seeing in real time how wattage settings (such as Fan speeds 1–5 or AC temperature modes) translate into `kWh` and monetary cost.
2. **Manual Repetition**: Appliances are frequently left running unintentionally because manual control lacks automated time- and weekday-based schedules.
3. **High Barrier for Software Prototyping**: Studying smart-home control software traditionally requires IoT hardware, network brokers, or database servers, making offline desktop demonstration, automated testing, and classroom evaluation difficult.

There is a clear need for a self-contained, fault-tolerant desktop simulator that combines realistic OOP appliance modeling, accurate runtime energy/cost formulas, deterministic clock scheduling, and persistent state recovery using pure Java.

---

## 5. Objectives

- Design a structured Object-Oriented appliance hierarchy (`Switchable`, abstract `Appliance`, `Light`, `Fan`, `AirConditioner`) with strict input validation (`InvalidSettingException`).
- Build an intuitive, responsive native desktop UI using Java Swing, AWT, and custom `Graphics2D` artwork without external frameworks or unnecessary scrollbars.
- Implement a continuous simulation clock and energy engine (`EnergyMonitor`) computing `Energy (kWh) = Power (W) × Time (hours) / 1000` and live tariff-based cost estimation.
- Provide an automated `Scheduler` supporting `ONCE`, `DAILY`, and `WEEKDAYS` patterns, schedule editing, toggling, deletion, execution logs, and duplicate-run suppression.
- Implement resilient local file persistence (`PersistenceManager`) using atomic `.tmp` + `.bak` writes, state restoration on relaunch, corruption recovery, and two-tier reset controls (Energy-Only Reset vs. Complete Factory Reset).
- Validate every functional module and edge case through automated unit and integration tests compatible with Java 8.

---

## 6. Existing System vs. Proposed System

| Aspect | Existing / Typical Basic Approach | Proposed Simulator System |
|---|---|---|
| **Appliance Control** | Hardcoded UI labels or independent `boolean` flags without domain objects | OOP hierarchy (`Switchable` -> abstract `Appliance` -> `Light`, `Fan`, `AirConditioner`) registered in `SmartHomeManager` |
| **Energy Tracking** | Static placeholder numbers or disconnected chart mockups | Formula-based kWh accumulation synced to active wattage, duration, and live chart snapshots (`EnergyChartPanel`) |
| **Cost Estimation** | Fixed/dummy cost labels | Dynamic multiplication (`Total kWh × ratePerKwh`) supporting editable tariffs (`0.0–500.0`) and currencies (`₹`, `$`, `€`, `£`) |
| **Automation** | Unconnected schedule strings or toggle-only UI | `Scheduler` minute-cursor engine supporting `ONCE`, `DAILY`, `WEEKDAYS`, midnight rollover, and execution logs |
| **Validation** | Silent invalid states or unhandled runtime exceptions | Explicit `InvalidSettingException` bounds checks retaining previous valid values and alerting the user |
| **Data Persistence** | All state and counters lost when window closes | Local `.properties` storage in `%LOCALAPPDATA%\SmartHomeSimulator\` with atomic `.tmp`/`.bak` replacement & corruption recovery |
| **Dependencies** | Often depends on web views, external jars, or local DBs | Zero external libraries; pure Java 8 Standard Edition (`Swing` + `AWT` + `Graphics2D`) |

---

## 7. Scope of the Project

**In Scope:**
- Interactive desktop control center for residential Light, Fan, and Air Conditioner units (default home includes 2 Lights, 1 Fan, and 1 AC, plus dynamic custom appliance registration).
- Simulated real-time and accelerated clock progression (`15s` default step per `1000 ms` tick; configurable simulation step and simulation date/time).
- Live wattage calculation (`0 W` when OFF; rated load when ON), cumulative `kWh`, percentage breakdown by appliance category, and editable electricity tariff cost estimation.
- Automated schedule creation, editing, toggling, completion reset, deletion, and live execution feedback banners.
- Cross-session local file persistence, corruption backup recovery, and automated test suites.

**Out of Scope:**
- Real physical hardware actuation (Wi-Fi relays, Zigbee, GPIO, or physical smart meters).
- Multi-user authentication, cloud telemetry sync, or external SQL database servers.
- Slab-based or time-of-use utility billing formulas beyond flat per-kWh tariff rates.

---

## 8. Software & Hardware Requirements

### 8.1 Software Requirements

- **Operating System**: Microsoft Windows 10 / 11 (compatible with macOS/Linux fallback path `~/.smarthome-simulator` in standard Java)
- **JDK (Compilation)**: Java Development Kit 8 or higher supporting `--release 8` (verified with Android Studio JBR 25 `javac --release 8`)
- **JRE (Execution)**: Java Runtime Environment 8+ (verified on Oracle/Java SE `1.8.0_441` and JBR 25)
- **IDE / Build Tool**: Any text editor or Java IDE (IntelliJ IDEA, Eclipse, VS Code) plus Windows `build.bat` / `run.bat` scripts
- **External Libraries**: None required (100% pure `java.*` and `javax.swing.*`)

### 8.2 Hardware Requirements

- **Processor**: Any 64-bit x86/ARM processor (1.5 GHz or higher)
- **RAM**: Minimum 2 GB RAM (512 MB free memory is sufficient for JVM Swing execution)
- **Display**: Minimum resolution `1280 × 720` (dashboard window adapts down to `1040 × 585` minimum bounds)
- **Storage**: < 5 MB free disk space for source, compiled `.class` files, banner image (`assets/house-banner.png`), and local `.properties` data

---

## 9. System Architecture

The application follows a clean three-layer desktop architecture separating entry bootstrap, UI presentation, and domain logic:

1. **Bootstrap Layer (`smarthome`)**: `Main` sets high-DPI and system Look & Feel hints, invokes `PersistenceManager.createDefault().loadApplicationState()`, instantiates `SmartHomeDashboard`, and shows non-blocking recovery dialogs if any corrupted storage file was detected.
2. **Presentation Layer (`smarthome.ui` & `smarthome.ui.components`)**:
   - `SmartHomeDashboard` acts as the root `JFrame`, coordinating the left `SidebarPanel`, `CardLayout` switching across `NavSection` pages, an overlapping `JLayeredPane` (`BannerPlusSummaryPanel`), three primary appliance cards (`LightControlPanel`, `FanControlPanel`, `ACControlPanel`), three bottom analytics/automation widgets (`EnergyMonitoringPanel`, `ScheduledOperationsPanel`, `QuickActionsPanel`), and `SecondaryViews`.
   - Reusable `Graphics2D` widgets live under `smarthome.ui.components` (`RoundedPanel`, `CustomToggleButton`, `GradientButton`, `StatusBadge`).
3. **Domain, Scheduling & Persistence Layer (`smarthome.model`)**:
   - `SmartHomeState` wraps `SmartHomeManager`, `Scheduler`, and `PersistenceManager`, broadcasting changes to Swing listeners safely via the Event Dispatch Thread (`SwingUtilities.isEventDispatchThread()` / `invokeLater`).
   - `SmartHomeManager` holds polymorphic `Appliance` instances and delegates clock/energy math to `EnergyMonitor`.
   - `PersistenceManager` serializes and deserializes state safely to local `.properties` files.

---

## 10. UML Diagrams Overview

Complete Mermaid diagrams accurately mapped to every class in the codebase are maintained in [UML_DIAGRAMS.md](UML_DIAGRAMS.md):

1. **Use Case Diagram**: End User, Simulation Timer, and Local File Storage interactions across appliance control, energy monitoring, tariff settings, scheduling, and recovery.
2. **Class Diagram**: `Switchable`, abstract `Appliance`, `Light`, `Fan`, `AirConditioner`, `ApplianceState`, `ACMode`, `SmartHomeManager`, `EnergyMonitor`, `Scheduler`, `Schedule`, `SmartHomeState`, `PersistenceManager`, and `SmartHomeDashboard`.
3. **Component / Architecture Diagram**: Package boundaries (`smarthome`, `smarthome.ui`, `smarthome.ui.components`, `smarthome.model`) and `%LOCALAPPDATA%\SmartHomeSimulator\`.
4. **Activity Diagram — Appliance Control Flow**: User click -> validation (`InvalidSettingException`) -> model update -> auto-save -> EDT UI refresh.
5. **Activity Diagram — Automated Scheduler Execution Flow**: `1000 ms` Swing timer -> `tickSimulation` (`<= 60s` slicing) -> `EnergyMonitor` clock/kWh advance -> `Scheduler.evaluate` minute cursor -> appliance action & execution log.
6. **Data Flow Diagram — Energy & Cost Calculation**: Active appliance wattage + simulated duration -> `(Watts × Hours) / 1000` -> per-type breakdown & total kWh -> `Total kWh × ratePerKwh` -> chart points & dashboard cost labels.

---

## 11. Module & Class Descriptions

### 11.1 Bootstrap Package (`smarthome`)

- **`Main`**: Application entry point (`main(String[] args)`). Enables LCD text antialiasing and system Look & Feel, restores persisted `SmartHomeState`, opens `SmartHomeDashboard`, and alerts users if corruption recovery occurred.

### 11.2 Domain & Persistence Package (`smarthome.model`)

- **`Switchable`**: Interface declaring core ON/OFF capability (`turnOn()`, `turnOff()`, `isOn()`).
- **`Appliance`**: Abstract base class implementing `Switchable` and tracking `id`, `name`, `powerRatingWatts`, `state` (`ApplianceState`), `operatingDurationSeconds`, `energyConsumptionKwh`, `lastTurnOnSimSeconds`, and `lastTurnOffSimSeconds`.
- **`Light`**: Extends `Appliance` with `DEFAULT_WATTS = 10.0`.
- **`Fan`**: Extends `Appliance` with speeds `MIN_SPEED = 1` through `MAX_SPEED = 5`, mapping speed to simulated power (`20 W`–`80 W`) via `getWattsForSpeed(int)`.
- **`AirConditioner`**: Extends `Appliance` with bounds `MIN_TEMPERATURE_C = 16` to `MAX_TEMPERATURE_C = 30`, four modes (`ACMode`), and `computeSimulatedWatts(ACMode, int)`.
- **`ApplianceState` / `ACMode` / `ScheduleAction` / `ScheduleRepeat`**: Type-safe enumerations representing binary ON/OFF state, AC operating modes (`COOL`, `HEAT`, `FAN`, `AUTO`), schedule actions (`ON`, `OFF`), and schedule recurrence (`ONCE`, `DAILY`, `WEEKDAYS`).
- **`InvalidSettingException`**: Checked exception thrown when Fan speed, AC temperature, tariff rate, calendar date, appliance registration ID, or schedule definition fails validation.
- **`SmartHomeManager`**: Central appliance registry holding `Appliance` objects (`LIGHT_1_ID`, `LIGHT_2_ID`, `FAN_ID`, `AC_ID`), rejecting duplicate IDs, aggregating active watts/kWh polymorphically, and creating the default baseline via `createDefaultHome()`.
- **`EnergyMonitor`**: Manages the `Calendar` simulation clock, calculates `Energy (kWh)`, tracks per-type breakdowns (`Map<String, Double>`), formats tariff-based costs, and maintains the `EnergyPoint` time series.
- **`Schedule` & `Scheduler`**: `Schedule` validates and stores schedule fields, `DayOfWeek` selections, completion flag, and `lastExecutedDateKey`. `Scheduler` handles creation, editing, toggling, deletion, execution logs (capped at 25 entries), and minute-by-minute deterministic evaluation across `evaluate(Calendar, SmartHomeManager)`.
- **`SmartHomeState`**: Observable facade uniting `SmartHomeManager`, `Scheduler`, and `PersistenceManager`, slicing ticks (`<= 60s`), auto-saving changes, handling energy/full resets, and notifying `StateListener` observers on the Swing EDT.
- **`PersistenceManager`**: Reads/writes `settings.properties`, `appliances.properties`, `schedules.properties`, and `energy-history.properties` atomically using `.tmp` + `.bak` backups and logs `recoveryWarnings` when malformed data is encountered.

### 11.3 Presentation & Graphics Packages (`smarthome.ui`, `smarthome.ui.components`)

- **`SmartHomeDashboard`**: Main `JFrame` (`"Smart Home Appliance Controller Simulator"`), hosting the `SidebarPanel`, `CardLayout`, `BannerPlusSummaryPanel` (`JLayeredPane`), three control cards, bottom panels, footer bar, and `1000 ms` `simulationTimer` (cleanly stopped in `windowClosing` and `dispose()`).
- **`SidebarPanel`**: Navigation bar switching among `NavSection` values (`DASHBOARD`, `APPLIANCES`, `ENERGY`, `SCHEDULER`, `SETTINGS`, `ABOUT`) with bottom branding and eco footer.
- **`WelcomeBanner` & `SummaryCard`**: Top welcome banner loading `assets/house-banner.png` (with vector fallback), simulation active pill (`StatusBadge`), live date/time display, and 4 clickable KPI summary cards (`Lights`, `Fan`, `AC`, `Total Energy`).
- **`ApplianceControlCard` / `LightControlPanel` / `FanControlPanel` / `ACControlPanel`**: Unified glass-styled control cards for toggling appliances, choosing Fan speed (`1–5`), and adjusting AC temperature (`-`/`+`) and `ACMode`.
- **`EnergyMonitoringPanel` & `EnergyChartPanel`**: Left bottom analytics card showing smooth custom `Graphics2D` line/area trend plotting of `EnergyPoint` history alongside total `kWh` and formatted cost.
- **`ScheduledOperationsPanel` & `QuickActionsPanel`**: Bottom dashboard previews for enabling/disabling top schedules (`CustomToggleButton`) and quick-navigation buttons.
- **`SecondaryViews`**: Full interactive screens for **Appliance Management** (register, rename, inspect, toggle, custom speed/temp apply), **Energy Monitoring** (category contribution bars, tariff quick-edit), **Scheduler** (create/edit modal, weekday checkboxes, execution log), **Settings** (tariff, currency, simulation speed, manual clock adjust, energy/factory resets), and **About**.
- **`Theme` & `VectorArt`**: Centralized color tokens (`Color`), typography (`Segoe UI` fallback chain), `applyQualityHints(Graphics2D)`, and vector artwork (glowing bulb, fan rotor, AC airflow, house logo, eco leaf).
- **`smarthome.ui.components`**: `RoundedPanel`, `CustomToggleButton` (animated `16 ms` thumb slide), `GradientButton`, and `StatusBadge`.

---

## 12. Object-Oriented Programming (OOP) Concepts Used

| OOP Concept | How It Is Applied in This Project |
|---|---|
| **Abstraction** | `Switchable` defines the contract (`turnOn`, `turnOff`, `isOn`) without hardware specifics; abstract class `Appliance` defines abstract methods `getCurrentPowerWatts()`, `getApplianceType()`, and `getStatusSummary()` implemented by subclasses. |
| **Inheritance** | `Light`, `Fan`, and `AirConditioner` extend `Appliance`, reusing common state, ID, name, runtime duration, and `accumulateSimulationTime` logic. Similarly, `LightControlPanel`, `FanControlPanel`, and `ACControlPanel` extend `ApplianceControlCard` (which extends `RoundedPanel`). |
| **Polymorphism** | `SmartHomeManager` stores `List<Appliance>` and sums `appliance.getCurrentPowerWatts()` and `appliance.getEnergyConsumptionKwh()` dynamically at runtime regardless of whether each object is a `Light`, `Fan`, or `AirConditioner`. |
| **Encapsulation** | Internal fields (`state`, `speed`, `temperatureC`, `mode`, `energyConsumptionKwh`, `schedules`) are `private` with `synchronized` getters and validated mutators. `Scheduler.getSchedules()` returns unmodifiable snapshots. |
| **Custom Exception Handling** | `InvalidSettingException` enforces strict domain invariants (Fan speed `1..5`, AC temp `16..30°C`, tariff `0..500`, valid calendar dates, unique IDs, valid schedule fields), keeping prior state untouched when invalid input arrives. |
| **Observer Pattern** | `SmartHomeState.StateListener` decouples state mutations from Swing UI refreshes, and `Scheduler.ExecutionListener` decouples schedule firing from UI notifications and auto-saves. |

---

## 13. Java Swing, AWT & Graphics2D Usage

- **Layout Managers**: Uses `BorderLayout` (frame & cards), `CardLayout` (6-page view switching in `SmartHomeDashboard`), `JLayeredPane` (`BannerPlusSummaryPanel` overlapping `WelcomeBanner` and the 4 `SummaryCard`s), `GridBagLayout` (weighted bottom row & forms), `GridLayout` (button pairs & card rows), and `BoxLayout` (`SidebarPanel`).
- **Event Dispatch Thread (EDT) & Timers**: A `javax.swing.Timer` (`1000 ms` delay) triggers `state.tickSimulation(...)`; `CustomToggleButton` uses a `16 ms` Swing animation timer; UI updates triggered off-EDT automatically marshal via `SwingUtilities.invokeLater`.
- **Custom `Graphics2D` Painting**: Overrides `paintComponent(Graphics)` using `Graphics2D` copies (`g2 = (Graphics2D) g.create()`), enabling `KEY_ANTIALIASING`, `KEY_TEXT_ANTIALIASING` (`LCD_HRGB`), and `KEY_RENDERING` (`Theme.applyQualityHints`). Draws soft multi-layered card shadows, diagonal and vertical `GradientPaint` fills, `RoundRectangle2D`, `Ellipse2D`, and smooth cubic `Path2D` waveforms in `EnergyChartPanel` and `VectorArt`.

---

## 14. Appliance Control Module

1. **Lights (`Light`)**: Living Room Light 1 (`10 W`) and Bedroom Light 2 (`10 W`). Drawing `0 W` when OFF, `10 W` when ON. Dashboard `LightControlPanel` allows ON/OFF switching and reflects combined count (`1 / 2 ON`) in the Lights `SummaryCard`.
2. **Fan (`Fan`)**: Supports discrete speeds `1..5` mapped to `20 W`, `35 W`, `50 W`, `65 W`, `80 W` (default speed `3` = `50 W`). Setting an out-of-range speed throws `InvalidSettingException` while preserving the active speed.
3. **Air Conditioner (`AirConditioner`)**: Supports `16°C–30°C` (default `24°C`) and modes `COOL`, `HEAT`, `FAN`, `AUTO`. Simulated power adapts automatically via `computeSimulatedWatts(mode, temperatureC)` (e.g., `24°C COOL = 1200 W`, `FAN = 140 W`).
4. **Dynamic Appliance Management**: The Appliance Management screen (`SecondaryViews`) lets users register new `Light`, `Fan`, or `AirConditioner` appliances with custom IDs/names/wattages, rename devices, and adjust settings with real-time error feedback.

---

## 15. Energy Calculation Engine

Energy accumulation runs inside `Appliance.accumulateSimulationTime(double deltaSeconds)` and `EnergyMonitor`:

$$\text{Energy (kWh)} = \frac{\text{Power (W)} \times \text{Operating Time (hours)}}{1000}$$

Where `Operating Time (hours) = deltaSeconds / 3600.0`:

- Only appliances currently `ON` accumulate runtime duration and `kWh`; `OFF` appliances draw `0.0 W` and contribute `0.0 kWh`.
- Long time jumps inside `SmartHomeState.tickSimulation(double elapsedSimSeconds)` are subdivided into `<= 60s` slices so intermediate scheduled switches turn appliances ON/OFF accurately within the jump.
- Total energy equals the sum of all registered appliances' `getEnergyConsumptionKwh()`. Category breakdowns (`Light`, `Fan`, `Air Conditioner`) calculate percentage share (`Energy / Total * 100%`).
- Every simulated hour transition (and significant load change) updates the `EnergyPoint` time series rendered by `EnergyChartPanel`.
- Default factory baseline (`SmartHomeManager.createDefaultHome()`) seeds a realistic morning timeline from `6:00 AM` to `10:24 AM` totaling **`1.45 kWh`** (`Light 0.05 kWh` + `Fan 0.20 kWh` + `AC 1.20 kWh`).

---

## 16. Electricity Cost Estimation

Electricity cost is computed dynamically by `EnergyMonitor`:

$$\text{Estimated Cost} = \text{Total Energy (kWh)} \times \text{ratePerKwh}$$

- **Default Tariff**: `12.0` per kWh with currency symbol `₹` (default formatted string e.g. `₹17.40` on `1.45 kWh`).
- **Supported Tariff Range**: `0.0` to `500.0` (`MAX_TARIFF_INR`), rejecting `NaN`, infinite, negative, or out-of-range inputs with `InvalidSettingException`.
- **Supported Currency Symbols**: `₹`, `$`, `€`, `£` (selectable from Settings without altering energy `kWh`).
- **Instant Recalculation**: Updating the tariff recalculates Estimated Cost immediately (for example, changing `₹12.00` to `₹10.00` on `3.05 kWh` updates cost from `₹36.60` to `₹30.50` while total `kWh` remains `3.05`).

---

## 17. Smart Scheduler Module

The scheduling subsystem pairs `Schedule` records with the `Scheduler` engine:

- **Fields Validated**: Unique ID, non-empty Name, target `applianceId`, `ScheduleAction` (`ON`/`OFF`), `hour24` (`0..23`), `minute` (`0..59`), `ScheduleRepeat` (`ONCE`, `DAILY`, `WEEKDAYS`), non-empty `EnumSet<DayOfWeek>` when `WEEKDAYS`, `enabled` flag, and optional note.
- **Deterministic Minute Cursor**: `Scheduler.evaluate(Calendar, SmartHomeManager)` maintains `lastEvaluatedClock` truncated to the minute. On every tick, it iterates minute-by-minute (`cursor.add(Calendar.MINUTE, 1)`) up to `currentSimClock` (capped safely at `10080` minutes / 7 days per call). This guarantees that even fast simulation steps (e.g., `60s` or `300s` ticks) and `23:59 -> 00:00` midnight rollovers never miss a scheduled trigger.
- **Duplicate Execution Prevention**: Every executed schedule records `lastExecutedDateKey` (`yyyy-MM-dd`). Repeated ticks within the same simulated minute or same date cannot fire the schedule a second time. `ONCE` schedules automatically mark `completed = true` after execution.
- **Management & Logs**: Users can create, edit (resetting completion metadata), enable/disable, re-arm completed `ONCE` tasks, and delete schedules; the latest 25 triggers appear in the Scheduler execution log.

---

## 18. Data Persistence & Recovery Module

`PersistenceManager` stores application state locally without external database dependencies:

- **Storage Directory**: `%LOCALAPPDATA%\SmartHomeSimulator\` on Windows (`~/.smarthome-simulator` on other platforms), kept cleanly outside `src\`.
- **Managed Files**:
  1. `settings.properties`: Tariff rate, currency symbol, simulation active/live-clock flags, step seconds.
  2. `appliances.properties`: Appliance list, types, names, ON/OFF states, Fan speeds, AC temps/modes, operating seconds, and `energyKwh`.
  3. `schedules.properties`: Schedule IDs, sequence counter, timing, repeat rules, weekdays, `completed` status, and `lastExecutedDateKey`.
  4. `energy-history.properties`: Simulation clock (`Calendar` date/time), elapsed simulation seconds, and chart `EnergyPoint` list.
- **Crash-Safe Atomic Writes**: Writes serialize to `<file>.tmp` in UTF-8, copy the existing file to `<file>.bak`, and move `.tmp` over the target using `StandardCopyOption.ATOMIC_MOVE` (with standard `REPLACE_EXISTING` fallback).
- **Resilient Recovery**: On startup, malformed `.properties` files are preserved untouched on disk (never silently deleted), recovery warnings are recorded for user notification, healthy `.bak` files are consulted first, and missing/unreadable fields safely fall back to validated defaults.
- **Two Reset Modes**:
  - **Reset Energy & History**: Resets appliance energy/runtime counters and chart points to `0.00 kWh` while retaining custom appliances, schedules, and tariff preferences.
  - **Complete Factory Reset**: Restores default home appliances, default `1.45 kWh` baseline, `₹12.00` tariff, and default schedules, immediately persisting cleanly.

---

## 19. Testing & Results

After all Phase 6 code audits and fixes, clean compilation via `build.bat` succeeded with exit code `0` (`36` source files compiled cleanly with `--release 8`). Five automated suites were compiled and executed on **both JetBrains Runtime (JBR 25) and Java 8 (`1.8.0_441`)**:

| Suite | Focus | Assertions | Result (JBR & Java 8) |
|---|---|---:|---|
| `SmartHomePhase2Test` | OOP appliances, validation, polymorphism, UI sync | 67 | ALL PASSED |
| `SmartHomePhase3Test` | Energy kWh math, tariff cost updates, chart series, GUI | 44 | ALL PASSED |
| `SmartHomePhase4Test` | `ONCE`/`DAILY`/`WEEKDAYS`, midnight, dedupe, CRUD, EDT | 42 | ALL PASSED |
| `SmartHomePhase5Test` | Persistence, auto-save, no shutdown drift, corruption recovery | 52 | ALL PASSED |
| `SmartHomeFinalIntegrationTest` | End-to-end startup, close flush, full stack & `.bak`/default recovery | 70 | ALL PASSED |
| **Combined Total** | **All Functional Modules** | **275** | **275 / 275 PASSED (0 Failures)** |

Full test case tables and observed results are documented in [TESTING_REPORT.md](TESTING_REPORT.md).

---

## 20. Advantages

- **Zero External Dependencies**: Runs directly on standard Java 8 without third-party JARs, browsers, Node.js, or database servers.
- **Clean Modular OOP Design**: Clear separation between domain models (`smarthome.model`), reusable custom components (`smarthome.ui.components`), and dashboard views (`smarthome.ui`).
- **Accurate & Deterministic Simulation**: Strict `Energy (kWh)` calculations and minute-cursor schedule evaluation remain consistent regardless of simulation speed multiplier.
- **Fault-Tolerant Persistence**: Atomic `.tmp`/`.bak` writes and validation guards protect user data against partial writes or manual file corruption.
- **Responsive Native UI**: Custom `Graphics2D` cards, vector icons, smooth toggles, and automatic window-bounds sizing provide a polished user experience.

---

## 21. Limitations

- Simulated wattage, runtime, and cost reflect software calculations rather than real hardware IoT sockets or physical energy meters.
- Supports a single local home profile stored in `%LOCALAPPDATA%\SmartHomeSimulator\` without multi-user accounts or network sync.
- Uses a flat electricity tariff rate per kWh rather than multi-tier utility slab billing or peak/off-peak time-of-day tariffs.
- Local `.properties` storage is optimized for lightweight desktop persistence rather than large multi-year relational analytics queries.

---

## 22. Future Enhancements

- **Room-Wise Grouping**: Organize appliances into Living Room, Bedroom, Kitchen, and Workspace zones with per-room energy summaries.
- **Multi-Slab & Time-of-Use Tariffs**: Model tiered utility pricing slabs and peak/off-peak electricity rates.
- **Report Export**: Export daily energy summaries and execution logs to CSV or printable PDF reports.
- **Additional Appliance Models**: Add Heater, Refrigerator, Water Pump, and Smart EV Charger subclasses extending `Appliance`.
- **Optional Hardware Bridge**: Connect `Switchable` implementations to real MQTT or HTTP smart plugs when running on physical IoT setups.

---

## 23. Conclusion

The **Smart Home Appliance Controller Simulator** demonstrates how Object-Oriented Java, Event-Driven Swing programming, custom `Graphics2D` rendering, deterministic simulation modeling, and atomic local persistence can be integrated into a reliable, modern desktop application. Every core feature—from Light, Fan, and AC control to dynamic `kWh` calculation, tariff cost estimation, recurring schedules, and crash-safe storage recovery—has been implemented cleanly under Java 8 standards and verified end-to-end across `275` automated assertions with zero failures.

---

## 24. References

1. Oracle Java SE 8 API Documentation — `javax.swing`, `java.awt`, `java.awt.Graphics2D`, `java.nio.file`, `java.util.Properties`.
2. Oracle Java Tutorials — *Creating a GUI With Swing*, *2D Graphics*, and *Concurrency in Swing (Event Dispatch Thread)*.
3. Cay S. Horstmann — *Core Java Volume I: Fundamentals* (OOP, Exceptions, Collections, Swing Basics).
4. Project Design & Verification Artifacts — [README.md](../README.md), [UML_DIAGRAMS.md](UML_DIAGRAMS.md), [TESTING_REPORT.md](TESTING_REPORT.md).
