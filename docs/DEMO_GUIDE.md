# Live Project Demonstration Guide (5–7 Minutes)

This step-by-step script helps you present the **Smart Home Appliance Controller Simulator** smoothly during project reviews, lab evaluations, and viva demonstrations.

---

## Pre-Demo Checklist (30 Seconds Before Presenting)

1. Open Command Prompt or PowerShell inside `d:\java-project`.
2. Verify a clean Java 8-compatible build by running `build.bat` (`Build succeeded! Output in out\`).
3. Ensure `%LOCALAPPDATA%\SmartHomeSimulator\` is clean (or already in default baseline state) so your demo starts cleanly at `Apr 27, 2025`, `10:24 AM`, `1.45 kWh`.

---

## 14-Step Live Walkthrough (~6 Minutes)

### Step 1 — Launch Application (~20 sec)
- **Action**: Run `run.bat` (or `java -cp out smarthome.Main`).
- **Speaking Point**: *"This is the Smart Home Appliance Controller Simulator, built purely in Core Java (Java 8 compatible) using Swing, AWT, and custom Java 2D Graphics2D rendering with zero external libraries."*

### Step 2 — Dashboard Layout & Live Simulation Clock (~25 sec)
- **Action**: Point out the left sidebar (`SidebarPanel`), top `WelcomeBanner` (`Simulation Active` badge, `Apr 27, 2025`, `10:24 AM`), and the four clickable KPI summary cards (`Lights`, `Fan`, `AC`, `Total Energy`).
- **Speaking Point**: *"Notice the responsive frosted card layout drawn with Graphics2D shadows and gradients, plus the real-time simulation clock ticking forward automatically via a Swing Timer."*

### Step 3 — Light Control (`LightControlPanel`) (~20 sec)
- **Action**: Toggle Light 1 OFF and back ON using the pill button. Observe the `StatusBadge` and `Lights` summary card updating immediately (`0 W` vs `10 W`, active count `0 / 2 ON` vs `1 / 2 ON`).
- **Speaking Point**: *"All appliances implement a common `Switchable` interface and abstract `Appliance` hierarchy. When turned OFF, power draw drops to 0 W so zero energy accumulates."*

### Step 4 — Fan Speed & Power Control (`FanControlPanel`) (~25 sec)
- **Action**: Turn Fan ON, then click speeds `1`, `3`, and `5`. Point out how Fan power dynamically scales (`20 W` at speed 1, `50 W` at speed 3, `80 W` at speed 5).
- **Speaking Point**: *"Each `Fan` validates speed bounds 1 through 5 cleanly using `InvalidSettingException` and maps each speed to realistic simulated wattage."*

### Step 5 — Air Conditioner Temp & Mode Control (`ACControlPanel`) (~25 sec)
- **Action**: Adjust AC temperature down (`18°C`) and toggle modes (`COOL`, `HEAT`, `FAN`, `AUTO`). Point out wattage changes (e.g., `FAN` mode drops rated power to `140 W` vs `1200 W` at `24°C COOL`).
- **Speaking Point**: *"`AirConditioner` enforces 16°C–30°C limits and calculates active power from both mode and target temperature via `computeSimulatedWatts`."*

### Step 6 — Energy Chart & Live Consumption (`EnergyMonitoringPanel`) (~25 sec)
- **Action**: Hover/point to the bottom-left Energy Monitoring curve (`EnergyChartPanel`), total `kWh`, and estimated cost in `₹`, then click **View Details** (or **Energy Monitoring** in the sidebar).
- **Speaking Point**: *"Energy consumption uses the standard formula: `Energy (kWh) = Power (W) × Operating Time (hours) / 1000`. Nothing on this chart is static mock data—every point reflects simulated runtime."*

### Step 7 — Category Breakdown & Appliance Management (~30 sec)
- **Action**: Switch to **Energy Monitoring** to highlight per-category `kWh` and percentage contribution (`Light`, `Fan`, `Air Conditioner`), then click **Appliance Management** to demonstrate multi-appliance oversight, renaming, or adding a custom appliance.
- **Speaking Point**: *"`SmartHomeManager` aggregates energy polymorphically across all registered `Appliance` instances and prevents duplicate IDs."*

### Step 8 — Tariff & Cost Update (`Settings` / Quick Tariff Edit) (~30 sec)
- **Action**: Change the electricity tariff from default `₹12.00` per kWh to `₹10.00` (or `₹15.00`) and switch back to view the updated **Estimated Cost** while Total `kWh` stays unchanged. Try toggling currency (`₹`, `$`, `€`, `£`).
- **Speaking Point**: *"Cost is computed dynamically as `Total Energy × ratePerKwh`. Updating the tariff recalculates cost instantly without altering measured `kWh`."*

### Step 9 — Input Validation Error Handling (~20 sec)
- **Action**: In Settings or Appliance Management, enter an invalid value (such as negative tariff `-5` or out-of-range Fan speed `9` / AC temp `35`) and trigger Apply.
- **Speaking Point**: *"Out-of-range inputs throw `InvalidSettingException`, show a clear error message, and preserve the previous valid setting instead of corrupting simulation state."*

### Step 10 — Open Smart Scheduler (`Scheduler` Section) (~25 sec)
- **Action**: Click **Scheduler** in the sidebar. Highlight existing seeded schedules (`Turn OFF Light 1` at `10:54 AM` and `Turn ON Fan` at `11:24 AM`), status pills, repeat badges, and execution log section.
- **Speaking Point**: *"Unlike hardcoded text labels, `Scheduler` stores structured `Schedule` objects supporting `ONCE`, `DAILY`, and `WEEKDAYS` recurrence."*

### Step 11 — Create & Execute an Automated Schedule Live (~45 sec)
- **Action**: Click Create Schedule -> set a schedule 1–2 minutes ahead of the current simulation time (for example turning Fan ON or Light OFF, `ONCE` or `DAILY`), save it, then go to **Settings** -> increase simulation speed (e.g., `60s` per second tick) and watch the clock pass the scheduled minute. Point out the execution log banner and automatic switch update.
- **Speaking Point**: *"`Scheduler.evaluate()` walks a minute cursor (`lastEvaluatedClock` -> target minute) so even accelerated simulation ticks and midnight transitions fire every scheduled action once without duplicates."*

### Step 12 — Simulation Reset vs. Complete Reset (`Settings`) (~25 sec)
- **Action**: In Settings, briefly highlight the difference between **Reset Energy & History** (clears `kWh` & chart to `0.00 kWh` while preserving schedules/tariff) and **Complete Factory Reset** (restores `1.45 kWh` baseline, `₹12.00` tariff, and default schedules). Click one cleanly to leave neat demo state or save custom state for Step 13.
- **Speaking Point**: *"We separate resetting cumulative energy counters from resetting full user preferences and schedules."*

### Step 13 — Persistence Across Restart (~35 sec)
- **Action**: Leave a distinctive visible setting (e.g., Fan ON at Speed `4`, AC at `21°C`, or custom tariff `₹14.00`), close the application window cleanly (`X` button), wait 2 seconds, and relaunch `run.bat`.
- **Speaking Point**: *"On state changes and window closing, `PersistenceManager` performs atomic `.tmp` + `.bak` writes into `%LOCALAPPDATA%\SmartHomeSimulator\`. When relaunched, our exact appliances, clock, energy history, tariff, and schedules load back with zero phantom energy drift during downtime."*

### Step 14 — Show Automated Verification Summary & Wrap Up (~20 sec)
- **Action**: Optionally point to the terminal showing `275` passing assertions across all 5 suites (`SmartHomePhase2Test` through `SmartHomeFinalIntegrationTest`) compiled cleanly for Java 8.
- **Speaking Point**: *"Everything is compiled cleanly targeting Java 8 and verified end-to-end across 275 automated assertions covering OOP logic, energy math, scheduling, and crash-safe persistence. Thank you—I am happy to answer any questions."*
