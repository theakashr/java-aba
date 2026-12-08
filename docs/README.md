# Smart Home Appliance Controller Simulator

> **Note**: This documentation copy mirrors the root [README.md](../README.md) inside `docs/` for submission packaging.

A native Java 8 desktop application built with **Java Swing**, **Java AWT**, and **Java 2D (`Graphics2D`)** that simulates smart home appliance control, dynamic energy consumption calculation, electricity cost estimation, automated clock-driven scheduling, and local file persistence with crash-safe recovery.

---

## Documentation Suite

| Document | Description |
|---|---|
| [PROJECT_REPORT.md](PROJECT_REPORT.md) | Complete academic/engineering project report covering abstract, architecture, OOP design, algorithms, formulas, testing, and conclusion |
| [UML_DIAGRAMS.md](UML_DIAGRAMS.md) | Mermaid Use Case, Class, Component, Appliance/Scheduler Activity, and Energy Data Flow diagrams |
| [TESTING_REPORT.md](TESTING_REPORT.md) | Detailed verification matrix covering all 6 automated test suites (`324` assertions across JBR and Java 8) |
| [DEMO_GUIDE.md](DEMO_GUIDE.md) | 5–7 minute 14-step live presentation walkthrough with speaking points |
| [VIVA_QUESTIONS.md](VIVA_QUESTIONS.md) | 40 concise, exam-ready viva questions and answers on Java, OOP, Swing, AWT, Graphics2D, scheduling, and persistence |

---

## Quick Build, Run & Test Commands

```bat
:: 1. Build clean Java 8 bytecode into out\
build.bat

:: 2. Launch the desktop application
run.bat
```

To run the full automated verification suite (`324` assertions across 6 suites):

```powershell
New-Item -ItemType Directory -Force out-test | Out-Null
javac --release 8 -encoding UTF-8 -cp out -d out-test (Get-ChildItem test\smarthome\*.java).FullName
java -cp "out;out-test" smarthome.SmartHomePhase2Test
java -cp "out;out-test" smarthome.SmartHomePhase3Test
java -cp "out;out-test" smarthome.SmartHomePhase4Test
java -cp "out;out-test" smarthome.SmartHomePhase5Test
java -cp "out;out-test" smarthome.SmartHomeFinalIntegrationTest
java -cp "out;out-test" smarthome.SmartHomeSchedulerBugFixTest
```

For full feature descriptions, file structure, energy/cost formulas, scheduling design, and storage details, see the main [README.md](../README.md).
