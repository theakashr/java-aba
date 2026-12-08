# Smart Home Appliance Controller Simulator

A native Java 8 desktop application built with **Java Swing**, **Java AWT**, and **Java 2D (`Graphics2D`)** that simulates smart home appliance control, dynamic energy consumption calculation, electricity cost estimation, automated clock-driven scheduling, and local file persistence with crash-safe recovery.

---

## Key Features

- **Modern Java Swing & Graphics2D Dashboard**:
  - Soft blue frosted-card theme with multi-layer drop shadows, custom vector artwork (`VectorArt`), animated toggle switches (`CustomToggleButton`), gradient buttons (`GradientButton`), pill status badges (`StatusBadge`), and responsive `CardLayout` navigation.
  - Overlapping Welcome Banner (`WelcomeBanner`) and 4 clickable KPI summary cards (`SummaryCard` for Lights, Fan, Air Conditioner, and Total Energy).
- **Object-Oriented Appliance Control (`Switchable` / `Appliance`)**:
  - **Lights (`Light`)**: `Living Room Light 1` & `Bedroom Light 2`, `10 W` default rated load, ON/OFF toggling drawing `0 W` when OFF.
  - **Fan (`Fan`)**: Multi-speed control (`1` to `5`) mapping to `20 W`, `35 W`, `50 W`, `65 W`, and `80 W`, plus bounds validation (`InvalidSettingException`).
  - **Air Conditioner (`AirConditioner`)**: Temperature control (`16°C` to `30°C`) and operating modes (`COOL`, `HEAT`, `FAN`, `AUTO`) dynamically computing wattage.
  - **Dynamic Appliance Management**: Register new custom appliances, rename existing units, validate duplicate IDs, and inspect individual runtime & wattage.
- **Real-Time Energy Monitoring & Tariff Cost Estimation (`EnergyMonitor`)**:
  - Calculates per-appliance and total energy continuously using simulated runtime (`Energy (kWh) = Power (W) × Time (hours) / 1000`).
  - Estimates electricity cost dynamically from configurable tariff (`default ₹12.00/kWh`, valid `0.0` to `500.0`) and currency (`₹`, `$`, `€`, `£`).
  - Displays interactive trend chart (`EnergyChartPanel`) driven strictly by calculated simulation snapshots.
- **Automated Smart Scheduler (`Scheduler` & `Schedule`)**:
  - Create, edit, toggle, complete/reset, and delete structured schedules targeting any appliance (`ON` / `OFF`).
  - Supports `ONCE`, `DAILY`, and `WEEKDAYS` (multi-day `DayOfWeek` selection) recurrence patterns.
  - Evaluates elapsed simulation minutes deterministically so fast simulation steps (`15s` default, configurable up to `60s` or `300s`) and midnight date rollovers trigger accurately without duplicate execution.
- **Local File Persistence & Recovery (`PersistenceManager`)**:
  - Automatically saves state on discrete user actions, periodic ticks, and window close into `%LOCALAPPDATA%\SmartHomeSimulator\`.
  - Uses atomic `.tmp` writes and `.bak` backups across 4 `.properties` files (`settings.properties`, `appliances.properties`, `schedules.properties`, `energy-history.properties`) with safe fallback recovery on missing or corrupted files.

---

## Technologies Used

- **Language**: Java (compiled cleanly with `--release 8` targeting **Java 8** compatibility)
- **GUI & Graphics**: Java Swing (`javax.swing.*`), Java AWT (`java.awt.*`), Java 2D (`Graphics2D`, `GradientPaint`, `RenderingHints`, `Path2D`, `RoundRectangle2D`)
- **Standard Libraries**: `java.util.*`, `java.time.DayOfWeek`, `java.nio.file.*`, `java.io.*`
- **Zero External Dependencies**: Pure standard Java desktop application (no HTML/CSS/JS, no JavaFX, no third-party jars, no database servers)

---

## Architecture Overview

The codebase is organized cleanly into layered packages following OOP and MVC-inspired state separation:

1. **`smarthome` (Entry Point)**: `Main` configures system Look & Feel, antialiasing properties, loads persisted state via `PersistenceManager`, launches `SmartHomeDashboard`, and surfaces any recovery warnings.
2. **`smarthome.model` (Domain, Scheduler & Persistence)**:
   - `Switchable` & abstract `Appliance` base hierarchy (`Light`, `Fan`, `AirConditioner`), enums (`ApplianceState`, `ACMode`, `ScheduleAction`, `ScheduleRepeat`), and `InvalidSettingException`.
   - `SmartHomeManager` manages appliance lookup, polymorphic power/energy aggregation, and default baseline seeding (`1.45 kWh` from 6:00 AM–10:24 AM).
   - `EnergyMonitor` advances the simulation clock, computes `kWh`, calculates tariff cost, and records `EnergyPoint` snapshots.
   - `Scheduler` & `Schedule` handle CRUD operations, repeat filtering, minute-cursor evaluation, duplicate-run suppression, and execution logs.
   - `SmartHomeState` acts as the observable state facade bridging backend mutations and `PersistenceManager` auto-saves to Swing `StateListener` callbacks on the Event Dispatch Thread (EDT).
3. **`smarthome.ui` & `smarthome.ui.components` (Presentation)**:
   - `SmartHomeDashboard` hosts the `SidebarPanel`, `CardLayout` switching across `NavSection` pages (`DASHBOARD`, `APPLIANCES`, `ENERGY`, `SCHEDULER`, `SETTINGS`, `ABOUT`), overlapping banner/summary cards, control panels, and the `1000 ms` Swing `Timer`.

---

## Project Structure

```text
d:\java-project\
├── assets\
│   └── house-banner.png
├── docs\
│   ├── DEMO_GUIDE.md
│   ├── PROJECT_REPORT.md
│   ├── README.md
│   ├── TESTING_REPORT.md
│   ├── UML_DIAGRAMS.md
│   └── VIVA_QUESTIONS.md
├── src\smarthome\
│   ├── Main.java
│   ├── model\
│   │   ├── ACMode.java
│   │   ├── AirConditioner.java
│   │   ├── Appliance.java
│   │   ├── ApplianceState.java
│   │   ├── EnergyMonitor.java
│   │   ├── Fan.java
│   │   ├── InvalidSettingException.java
│   │   ├── Light.java
│   │   ├── PersistenceManager.java
│   │   ├── Schedule.java
│   │   ├── ScheduleAction.java
│   │   ├── ScheduleRepeat.java
│   │   ├── Scheduler.java
│   │   ├── SmartHomeManager.java
│   │   ├── SmartHomeState.java
│   │   └── Switchable.java
│   └── ui\
│       ├── ACControlPanel.java
│       ├── ApplianceControlCard.java
│       ├── EnergyChartPanel.java
│       ├── EnergyMonitoringPanel.java
│       ├── FanControlPanel.java
│       ├── LightControlPanel.java
│       ├── QuickActionsPanel.java
│       ├── ScheduledOperationsPanel.java
│       ├── SecondaryViews.java
│       ├── SidebarPanel.java
│       ├── SmartHomeDashboard.java
│       ├── SummaryCard.java
│       ├── Theme.java
│       ├── VectorArt.java
│       ├── WelcomeBanner.java
│       └── components\
│           ├── CustomToggleButton.java
│           ├── GradientButton.java
│           ├── RoundedPanel.java
│           └── StatusBadge.java
├── test\smarthome\
│   ├── SmartHomeFinalIntegrationTest.java
│   ├── SmartHomePhase2Test.java
│   ├── SmartHomePhase3Test.java
│   ├── SmartHomePhase4Test.java
│   ├── SmartHomePhase5Test.java
│   └── SmartHomeSchedulerBugFixTest.java
├── build.bat
├── run.bat
└── README.md
```

---

## How to Compile & Run

### Option 1: Using Windows Batch Scripts (Recommended)

```bat
build.bat
run.bat
```

- `build.bat` cleans `out\` and compiles all `36` source files in `src\smarthome\` targeting Java 8 bytecode (`--release 8 -encoding UTF-8`).
- `run.bat` launches `smarthome.Main` silently (`javaw.exe -cp out smarthome.Main`).

### Option 2: Manual CLI Commands

```bat
javac --release 8 -encoding UTF-8 -d out src\smarthome\Main.java src\smarthome\model\*.java src\smarthome\ui\*.java src\smarthome\ui\components\*.java
java -cp out smarthome.Main
```

*(Ensure any JDK 8+ `javac` is available or run via `build.bat` which locates Android Studio JBR or system `javac`.)*

---

## Energy Calculation & Electricity Cost Estimation

- **Energy Formula**:

  $$\text{Energy (kWh)} = \frac{\text{Power (W)} \times \text{Operating Time (hours)}}{1000}$$

- **Cost Formula**:

  $$\text{Estimated Cost} = \text{Total Energy (kWh)} \times \text{Tariff Rate per kWh}$$

- Example calculation:
  - Light (`10 W` × `5 h` = `0.05 kWh`) + Fan (`75 W` × `8 h` = `0.60 kWh`) + AC (`1200 W` × `2 h` = `2.40 kWh`) = **`3.05 kWh`**
  - At default tariff `₹12.00/kWh`, Estimated Cost = **`₹36.60`**; changing tariff to `₹10.00/kWh` immediately updates Estimated Cost to **`₹30.50`** without modifying `3.05 kWh`.

---

## Smart Scheduling System

- Schedules target a specific appliance ID and action (`ON` / `OFF`) at an exact `hour24:minute`.
- Supports **Once** (auto-marks `Completed` after firing), **Every Day (`DAILY`)**, and **Weekdays (`WEEKDAYS`)** (`DayOfWeek` bitset).
- `Scheduler.evaluate(Calendar, SmartHomeManager)` walks every minute from `lastEvaluatedClock` to the current simulation minute so multi-minute fast-forward ticks and midnight transitions fire in chronological order without duplicate executions on the same day.

---

## Local Persistence & Recovery

- **Default Windows Location**: `%LOCALAPPDATA%\SmartHomeSimulator\` (falls back to `~/.smarthome-simulator` on non-Windows OS).
- **Files Managed**:
  - `settings.properties` (tariff rate, currency symbol, simulation flags & step size)
  - `appliances.properties` (appliance metadata, ON/OFF states, speeds, AC temp/mode, kWh & runtime counters)
  - `schedules.properties` (structured schedules, weekdays, completion flags, `lastExecutedDateKey`, execution sequence)
  - `energy-history.properties` (simulation clock date/time, elapsed seconds, `EnergyPoint` chart snapshots)
- Every write goes to `<file>.tmp`, rotates the previous file to `<file>.bak`, and atomically replaces the target. Corrupted primary files are preserved on disk and fall back to `.bak` backups or validated defaults while reporting recovery warnings cleanly.

---

## Running Automated Tests

After compiling the application via `build.bat`, compile and run the automated test suites under `test\smarthome\`:

```powershell
mkdir out-test
javac --release 8 -encoding UTF-8 -cp out -d out-test test\smarthome\*.java
java -cp "out;out-test" smarthome.SmartHomePhase2Test
java -cp "out;out-test" smarthome.SmartHomePhase3Test
java -cp "out;out-test" smarthome.SmartHomePhase4Test
java -cp "out;out-test" smarthome.SmartHomePhase5Test
java -cp "out;out-test" smarthome.SmartHomeFinalIntegrationTest
java -cp "out;out-test" smarthome.SmartHomeSchedulerBugFixTest
```

Verified test totals (`324` total assertions across `6` test suites, tested on both JBR 25 and Java `1.8.0_441`):
- `SmartHomePhase2Test`: `67` assertions
- `SmartHomePhase3Test`: `44` assertions
- `SmartHomePhase4Test`: `42` assertions
- `SmartHomePhase5Test`: `52` assertions
- `SmartHomeFinalIntegrationTest`: `70` assertions
- `SmartHomeSchedulerBugFixTest`: `49` assertions

See [TESTING_REPORT.md](docs/TESTING_REPORT.md) for detailed test cases.

---

## Documentation Index

- [Project Report](docs/PROJECT_REPORT.md)
- [UML & Architecture Diagrams](docs/UML_DIAGRAMS.md)
- [Testing Report](docs/TESTING_REPORT.md)
- [Live Demo Guide](docs/DEMO_GUIDE.md)
- [Viva Questions & Answers](docs/VIVA_QUESTIONS.md)

---

## Limitations & Future Improvements

- **Limitations**: Software-only desktop simulation (no physical IoT relays/meters), flat electricity tariff rather than slab/time-of-day billing, single-home local profile, and `.properties` text persistence instead of a relational database.
- **Future Scope**: Multi-room grouping, CSV/PDF energy report export, slab-based electricity tariffs, custom appliance presets (heater, EV charger, refrigerator), and MQTT/REST hardware bridge integration.
