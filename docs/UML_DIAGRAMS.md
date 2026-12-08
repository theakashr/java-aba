# UML & Architecture Diagrams — Smart Home Appliance Controller Simulator

This document contains Mermaid diagrams accurately reflecting the Java 8, Swing, AWT, and Java 2D (`Graphics2D`) architecture implemented under `d:\java-project\src\smarthome\`.

---

## 1. Use Case Diagram

```mermaid
flowchart LR
    User(["End User"])
    SimClock(["Simulation Timer (1s Tick)"])
    Storage(["Local File Storage"])

    subgraph SHCS["Smart Home Appliance Controller Simulator"]
        UC1(("Control Lights ON/OFF"))
        UC2(("Adjust Fan Speed (1 to 5) & Power"))
        UC3(("Configure AC Temp (16-30 C) & Mode"))
        UC4(("Register & Rename Appliances"))
        UC5(("Monitor Real-Time Energy & Chart"))
        UC6(("Configure Tariff & Currency"))
        UC7(("Create, Edit, Toggle & Delete Schedules"))
        UC8(("Evaluate & Execute Due Schedules"))
        UC9(("Pause / Resume / Speed Up Simulation"))
        UC10(("Save & Restore Application State"))
        UC11(("Reset Energy or Restore Defaults"))
    end

    User --> UC1
    User --> UC2
    User --> UC3
    User --> UC4
    User --> UC5
    User --> UC6
    User --> UC7
    User --> UC9
    User --> UC11

    SimClock --> UC5
    SimClock --> UC8
    UC8 --> UC1
    UC8 --> UC2
    UC8 --> UC3

    UC1 -.-> UC10
    UC7 -.-> UC10
    UC10 --> Storage
```

---

## 2. Class Diagram

```mermaid
classDiagram
    class Switchable {
        <<interface>>
        +turnOn() void
        +turnOff() void
        +isOn() boolean
    }

    class Appliance {
        <<abstract>>
        -String id
        -String name
        -double powerRatingWatts
        -ApplianceState state
        -double operatingDurationSeconds
        -double energyConsumptionKwh
        -long lastTurnOnSimSeconds
        -long lastTurnOffSimSeconds
        +accumulateSimulationTime(double seconds) double
        +seedSimulatedHistory(...) void
        +restoreSimulatedUsage(...) void
        +getCurrentPowerWatts()* double
        +getApplianceType()* String
        +getStatusSummary()* String
    }

    class Light {
        +double DEFAULT_WATTS = 10.0
        +getCurrentPowerWatts() double
        +getApplianceType() String
        +getStatusSummary() String
    }

    class Fan {
        +int MIN_SPEED = 1
        +int MAX_SPEED = 5
        -int speed
        +getSpeed() int
        +setSpeed(int speed) void
        +getWattsForSpeed(int speed) int
        +getCurrentPowerWatts() double
        +getApplianceType() String
        +getStatusSummary() String
    }

    class AirConditioner {
        +int MIN_TEMPERATURE_C = 16
        +int MAX_TEMPERATURE_C = 30
        -int temperatureC
        -ACMode mode
        +getTemperatureC() int
        +setTemperatureC(int temp) void
        +getMode() ACMode
        +setMode(ACMode mode) void
        +computeSimulatedWatts(ACMode mode, int temp) double
        +getCurrentPowerWatts() double
        +getApplianceType() String
        +getStatusSummary() String
    }

    class ApplianceState {
        <<enumeration>>
        ON
        OFF
    }

    class ACMode {
        <<enumeration>>
        COOL
        HEAT
        FAN
        AUTO
    }

    class SmartHomeManager {
        +String LIGHT_1_ID
        +String LIGHT_2_ID
        +String FAN_ID
        +String AC_ID
        +createDefaultHome() SmartHomeManager
        +registerAppliance(Appliance a) void
        +findById(String id) Appliance
        +getAppliancesByType(String type) List
        +switchOn(String id) void
        +switchOff(String id) void
        +resetEnergyCounters() void
        +resetAllToDefaults() void
    }

    class EnergyMonitor {
        +double DEFAULT_TARIFF_INR = 12.0
        +double MAX_TARIFF_INR = 500.0
        -Calendar simulationClock
        +calculateEnergyKwh(double watts, double hours) double
        +advanceClockAndAccumulate(...) void
        +advanceSimulation(...) void
        +getEnergyBreakdownByType(...) Map
        +getEnergyForType(...) double
        +getContributionPercentage(...) double
        +getEstimatedCost(...) double
        +getFormattedEstimatedCost(...) String
        +setSimulationDateTime(...) void
        +restoreSeries(...) void
    }

    class Scheduler {
        -List~Schedule~ schedules
        -List~String~ executionLog
        -String lastExecutionBanner
        -int nextSequence
        -Calendar lastEvaluatedClock
        +createSchedule(...) Schedule
        +editSchedule(...) void
        +deleteSchedule(String id) void
        +toggleSchedule(String id) void
        +evaluate(Calendar clock, SmartHomeManager mgr) int
        +syncClockBaseline(Calendar clock) void
    }

    class Schedule {
        -String id
        -String name
        -String applianceId
        -ScheduleAction action
        -int hour24
        -int minute
        -boolean enabled
        -ScheduleRepeat repeat
        -EnumSet~DayOfWeek~ weekdays
        -boolean completed
        -String lastExecutedDateKey
        +update(...) void
        +shouldTriggerAt(...) boolean
        +markExecuted(String dateKey) void
        +resetCompletion() void
    }

    class SmartHomeState {
        +tickSimulation(double seconds) void
        +resetEnergySimulation() void
        +resetAllToDefaults() void
        +saveNow() void
    }

    class PersistenceManager {
        +createDefault() PersistenceManager
        +loadApplicationState() SmartHomeState
        +consumeRecoveryWarningSummary() String
    }

    class SmartHomeDashboard {
        -SmartHomeState state
        -CardLayout cardLayout
        -Timer simulationTimer
    }

    Switchable <|.. Appliance
    Appliance <|-- Light
    Appliance <|-- Fan
    Appliance <|-- AirConditioner
    Appliance --> ApplianceState
    AirConditioner --> ACMode
    SmartHomeManager o-- Appliance
    SmartHomeManager *-- EnergyMonitor
    SmartHomeState *-- SmartHomeManager
    SmartHomeState *-- Scheduler
    SmartHomeState --> PersistenceManager
    Scheduler o-- Schedule
    SmartHomeDashboard --> SmartHomeState
```

---

## 3. Component / Architecture Diagram

```mermaid
flowchart TD
    Main["smarthome.Main (Application Bootstrap & Recovery Warning Dialog)"]

    subgraph UI["Presentation Layer (smarthome.ui)"]
        Dash["SmartHomeDashboard (JFrame, CardLayout, 1s Simulation Timer)"]
        Side["SidebarPanel (Navigation & Eco Footer)"]
        Banner["WelcomeBanner & SummaryCard Row"]
        Cards["ApplianceControlCard: LightControlPanel, FanControlPanel, ACControlPanel"]
        Bottom["EnergyMonitoringPanel (EnergyChartPanel), ScheduledOperationsPanel, QuickActionsPanel"]
        Sec["SecondaryViews (Appliance Management, Energy Detail, Scheduler, Settings, About)"]
        Theme["Theme & VectorArt (Colors, Fonts, Graphics2D Artwork)"]
    end

    subgraph Comp["Reusable UI Components (smarthome.ui.components)"]
        RP["RoundedPanel"]
        CTB["CustomToggleButton"]
        GB["GradientButton"]
        SB["StatusBadge"]
    end

    subgraph Model["Domain & Application State Layer (smarthome.model)"]
        State["SmartHomeState (Observable State, Tick Loop, StateListener)"]
        Mgr["SmartHomeManager (Appliance Registry & Operations)"]
        App["Switchable / Appliance / Light / Fan / AirConditioner"]
        Eng["EnergyMonitor (Clock, kWh Math, Tariff & Series)"]
        Sched["Scheduler & Schedule (Time/Repeat Evaluation & Execution Log)"]
        Pers["PersistenceManager (.properties Files with .tmp/.bak Safe Writes)"]
        Ex["InvalidSettingException"]
    end

    Store[("Local Disk (%LOCALAPPDATA%/SmartHomeSimulator/*.properties)")]

    Main --> Pers
    Main --> Dash
    Dash --> Side
    Dash --> Banner
    Dash --> Cards
    Dash --> Bottom
    Dash --> Sec
    Cards --> Comp
    Bottom --> Comp
    Dash --> State
    Side --> State
    Cards --> State
    Bottom --> State
    Sec --> State
    State --> Mgr
    State --> Sched
    State --> Pers
    Mgr --> App
    Mgr --> Eng
    App --> Ex
    Sched --> Ex
    Eng --> Ex
    Pers <--> Store
```

---

## 4. Activity Diagram — Appliance Control Flow

```mermaid
flowchart TD
    Start(["Start: User Interacts With UI Control"])
    Action{"Control Action?"}
    Val["Validate Input Bounds (Fan 1..5, AC 16..30 C, Unique ID)"]
    Valid{"Valid Input?"}
    Err["Throw InvalidSettingException & Retain Previous Value"]
    ShowErr["Display Error Message in Dashboard UI"]
    Mutate["SmartHomeState -> SmartHomeManager Updates Light/Fan/AC & Power Rating"]
    Persist["PersistenceManager Saves Updated State to Local Files"]
    Notify["Notify Registered StateListeners via Swing EDT"]
    Redraw["Repaint Badges, Sliders/Buttons, Summary Cards & Status Labels"]
    Stop(["End"])

    Start --> Action
    Action -->|"Light / Fan / AC Toggle"| Mutate
    Action -->|"Fan Speed / AC Temp / AC Mode"| Val
    Val --> Valid
    Valid -->|"No"| Err --> ShowErr --> Stop
    Valid -->|"Yes"| Mutate
    Mutate --> Persist --> Notify --> Redraw --> Stop
```

---

## 5. Activity Diagram — Automated Scheduler Execution Flow

```mermaid
flowchart TD
    Tick(["Simulation Timer Fires (Every 1s -> 15s / Configured Sim Step)"])
    SimActive{"Simulation Active?"}
    Slice["Slice Elapsed Time (<= 60s Steps) in SmartHomeState.tickSimulation"]
    Energy["Advance Simulation Clock & Accumulate Active Appliance kWh"]
    Eval["Scheduler.evaluate(simulationClock, manager)"]
    Iterate["IterateMinute Cursor (lastEvaluatedClock .. targetMinute)"]
    Match{"Enabled & Match Time / Repeat (ONCE, DAILY, WEEKDAYS) & Not Executed Today?"}
    Exec["Execute ScheduleAction (turnOn / turnOff) on Target Appliance"]
    Mark["markExecuted(dateKey) & Mark ONCE Completed"]
    Log["Prepend Message to executionLog (Max 25) & Fire ExecutionListener"]
    AutoSave["Auto-Save Periodically or on Execution & Refresh UI"]
    Done(["End Tick"])

    Tick --> SimActive
    SimActive -->|"No"| Done
    SimActive -->|"Yes"| Slice --> Energy --> Eval --> Iterate --> Match
    Match -->|"No"| Done
    Match -->|"Yes"| Exec --> Mark --> Log --> AutoSave --> Done
```

---

## 6. Data Flow Diagram — Energy & Cost Calculation

```mermaid
flowchart LR
    Appliances["Active Appliances (Light / Fan / AirConditioner)"]
    Clock["Simulation Clock & Delta Time (seconds -> hours = sec / 3600)"]
    Power["getCurrentPowerWatts() (0 W if OFF; Rated W if ON)"]
    Formula["EnergyMonitor.calculateEnergyKwh = (Watts * Hours) / 1000"]
    ApplianceAccum["Per-Appliance kWh & Duration"]
    TypeBreakdown["Category Totals & Contribution % (Light, Fan, AC)"]
    TotalKwh["Total Energy (kWh)"]
    Tariff["User Tariff Setting (ratePerKwh & Currency Symbol)"]
    CostCalc["Estimated Cost = Total kWh * ratePerKwh"]
    History["Hourly EnergyPoint Series"]
    UIViews["SummaryCard, EnergyMonitoringPanel, EnergyChartPanel & SecondaryViews"]

    Appliances --> Power
    Power --> Formula
    Clock --> Formula
    Formula --> ApplianceAccum
    ApplianceAccum --> TypeBreakdown
    ApplianceAccum --> TotalKwh
    TotalKwh --> History
    TotalKwh --> CostCalc
    Tariff --> CostCalc
    TypeBreakdown --> UIViews
    TotalKwh --> UIViews
    CostCalc --> UIViews
    History --> UIViews
```
