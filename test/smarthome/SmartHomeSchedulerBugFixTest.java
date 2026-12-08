package smarthome;

import smarthome.model.ACMode;
import smarthome.model.AirConditioner;
import smarthome.model.Appliance;
import smarthome.model.ApplianceState;
import smarthome.model.Fan;
import smarthome.model.Light;
import smarthome.model.PersistenceManager;
import smarthome.model.Schedule;
import smarthome.model.ScheduleAction;
import smarthome.model.ScheduleRepeat;
import smarthome.model.Scheduler;
import smarthome.model.SmartHomeManager;
import smarthome.model.SmartHomeState;
import smarthome.ui.SecondaryViews;
import smarthome.ui.SmartHomeDashboard;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.util.Calendar;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.stream.Stream;

/**
 * Regression test suite for the Phase 4 Smart Scheduler Light ON bug fix and diagnostics.
 * Covers all 18 scenarios requested in Task 4 plus Live Clock mode & Task 6 simulation walkthrough.
 */
public class SmartHomeSchedulerBugFixTest {

    private static int assertions = 0;

    public static void main(String[] args) {
        try {
            testLightOnAndOffAndNotBeforeTime();
            testFanOnAndAcOnPreservingSettings();
            testOnceDailyWeekdayAndDisabled();
            testMidnightRolloverAndFastStepAndBackwardsClock();
            testMultipleSchedulesAndInvalidApplianceSafety();
            testLiveClockModeAndPersistenceReload();
            testDashboardAndEnergySynchronization();
            testTask6LiveDemoWalkthroughSixAmToSixZeroOneAm();

            System.out.println("ALL SCHEDULER BUG FIX TESTS PASSED (" + assertions + " assertions)");
            System.exit(0);
        } catch (Throwable t) {
            t.printStackTrace();
            System.exit(1);
        }
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError("FAILED: " + msg);
        }
        assertions++;
    }

    private static void assertClose(double actual, double expected, double eps, String msg) {
        if (Math.abs(actual - expected) > eps) {
            throw new AssertionError("FAILED: " + msg + " | expected=" + expected + ", actual=" + actual);
        }
        assertions++;
    }

    private static void deleteDirQuiet(Path dir) {
        if (dir == null || !Files.exists(dir)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                }
            });
        } catch (IOException ignored) {
        }
    }

    private static SmartHomeState newCleanStateAt(int year, int month, int day, int hour24, int minute) throws Exception {
        SmartHomeManager mgr = new SmartHomeManager();
        mgr.registerAppliance(new Light(SmartHomeManager.LIGHT_1_ID, "Living Room Light 1", 10.0));
        mgr.registerAppliance(new Light(SmartHomeManager.LIGHT_2_ID, "Bedroom Light 2", 10.0));
        mgr.registerAppliance(new Fan(SmartHomeManager.FAN_ID, "Living Room Fan"));
        mgr.registerAppliance(new AirConditioner(SmartHomeManager.AC_ID, "Master Air Conditioner"));
        mgr.getEnergyMonitor().setSimulationDateTime(year, month, day, hour24, minute);

        SmartHomeState state = new SmartHomeState(mgr);
        state.getScheduler().setConsoleDiagnosticsEnabled(false);
        for (Schedule s : state.getSchedules()) {
            state.deleteSchedule(s.getId());
        }
        return state;
    }

    // Scenarios 1, 2, 5, 6, 7: Light ON & OFF execute at exact time (not before) and mutate actual Light object
    private static void testLightOnAndOffAndNotBeforeTime() throws Exception {
        SmartHomeState state = newCleanStateAt(2025, 4, 27, 6, 0);
        Light light1 = (Light) state.getManager().findById(SmartHomeManager.LIGHT_1_ID);
        assertTrue(!light1.isOn() && light1.getState() == ApplianceState.OFF, "Light 1 initially OFF");

        Schedule onSched = state.createSchedule("Turn ON Light 1", SmartHomeManager.LIGHT_1_ID,
                ScheduleAction.ON, 6, 1, ScheduleRepeat.ONCE, null, true);
        Schedule offSched = state.createSchedule("Turn OFF Light 1", SmartHomeManager.LIGHT_1_ID,
                ScheduleAction.OFF, 6, 5, ScheduleRepeat.ONCE, null, true);
        assertTrue(onSched.isEnabled() && offSched.isEnabled(), "Schedules saved enabled");

        // Advance to 6:00:45 AM -> must NOT execute early
        state.tickSimulation(45.0);
        assertTrue(!light1.isOn() && light1.getCurrentPowerWatts() == 0.0,
                "Scenario 6: Light does not turn ON before 6:01 AM");

        // Advance +15s -> 6:01:00 AM -> MUST turn Light 1 ON!
        state.tickSimulation(15.0);
        assertTrue(light1.isOn() && light1.getState() == ApplianceState.ON && light1.getCurrentPowerWatts() == 10.0,
                "Scenarios 1, 5, 7: Actual Light 1 object turned ON at 6:01 AM drawing 10 W");
        assertTrue(onSched.isCompleted(), "ONCE Light ON schedule marked completed");
        assertTrue(!state.getScheduler().getExecutionLog().isEmpty()
                && state.getLastScheduleExecutionMessage().contains("Turn ON Light 1"),
                "Execution log recorded Light ON event");

        // Advance 4 minutes -> 6:05:00 AM -> turns Light 1 OFF
        state.tickSimulation(4 * 60.0);
        assertTrue(!light1.isOn() && light1.getState() == ApplianceState.OFF && light1.getCurrentPowerWatts() == 0.0,
                "Scenario 2: Actual Light 1 object turned OFF at 6:05 AM");
    }

    // Scenarios 3, 4: Fan ON & AC ON schedules change actual appliance state & preserve configured speed/temp/mode
    private static void testFanOnAndAcOnPreservingSettings() throws Exception {
        SmartHomeState state = newCleanStateAt(2025, 4, 27, 8, 0);
        Fan fan = (Fan) state.getManager().findById(SmartHomeManager.FAN_ID);
        AirConditioner ac = (AirConditioner) state.getManager().findById(SmartHomeManager.AC_ID);
        fan.setSpeed(5); // 80 W
        ac.setTemperatureC(20);
        ac.setMode(ACMode.COOL); // 1100 + 6*50 = 1400 W

        state.createSchedule("Fan Start", SmartHomeManager.FAN_ID, ScheduleAction.ON, 8, 10, ScheduleRepeat.DAILY, null, true);
        state.createSchedule("AC Start", SmartHomeManager.AC_ID, ScheduleAction.ON, 8, 15, ScheduleRepeat.DAILY, null, true);

        state.tickSimulation(10 * 60.0); // 8:10 AM
        assertTrue(fan.isOn() && fan.getSpeed() == 5 && Math.abs(fan.getCurrentPowerWatts() - 80.0) < 1e-6,
                "Scenario 3: Fan turned ON at 8:10 AM preserving speed 5 (80 W)");
        assertTrue(!ac.isOn(), "AC remains OFF before 8:15 AM");

        state.tickSimulation(5 * 60.0); // 8:15 AM
        assertTrue(ac.isOn() && ac.getTemperatureC() == 20 && ac.getMode() == ACMode.COOL
                && Math.abs(ac.getCurrentPowerWatts() - 1400.0) < 1e-6,
                "Scenario 4: AC turned ON at 8:15 AM preserving 20C COOL (1400 W)");
    }

    // Scenarios 8, 9, 10, 11: Once, Daily next-day, Weekday selection, Disabled skip + diagnostics
    private static void testOnceDailyWeekdayAndDisabled() throws Exception {
        // 2025-04-27 = Sunday, 28 = Monday, 29 = Tuesday
        SmartHomeState state = newCleanStateAt(2025, 4, 27, 7, 50);
        Light light1 = (Light) state.getManager().findById(SmartHomeManager.LIGHT_1_ID);
        Light light2 = (Light) state.getManager().findById(SmartHomeManager.LIGHT_2_ID);
        Fan fan = (Fan) state.getManager().findById(SmartHomeManager.FAN_ID);
        AirConditioner ac = (AirConditioner) state.getManager().findById(SmartHomeManager.AC_ID);

        Schedule once = state.createSchedule("Once Light1", SmartHomeManager.LIGHT_1_ID, ScheduleAction.ON,
                8, 0, ScheduleRepeat.ONCE, null, true);
        Schedule daily = state.createSchedule("Daily Light2", SmartHomeManager.LIGHT_2_ID, ScheduleAction.ON,
                8, 5, ScheduleRepeat.DAILY, null, true);
        Schedule mondayOnly = state.createSchedule("Mon Fan", SmartHomeManager.FAN_ID, ScheduleAction.ON,
                8, 10, ScheduleRepeat.WEEKDAYS, EnumSet.of(DayOfWeek.MONDAY), true);
        Schedule disabled = state.createSchedule("Disabled AC", SmartHomeManager.AC_ID, ScheduleAction.ON,
                8, 0, ScheduleRepeat.DAILY, null, false);

        // Advance to Sun Apr 27 8:15 AM -> once & daily run; mondayOnly & disabled do NOT
        state.tickSimulation(25 * 60.0);
        assertTrue(light1.isOn() && once.isCompleted(), "Scenario 8: ONCE Light1 ran once and completed");
        assertTrue(light2.isOn(), "Scenario 9: DAILY Light2 ran Day 1");
        assertTrue(!fan.isOn(), "Scenario 10: Monday Fan skipped on Sunday");
        assertTrue(!ac.isOn() && !disabled.isCompleted(), "Scenario 11: Disabled AC skipped");

        // Verify diagnostic log recorded skip reasons for disabled / weekday mismatch
        boolean hasDisabledSkip = false;
        boolean hasWeekdaySkip = false;
        for (String line : state.getScheduler().getDiagnosticLog()) {
            if (line.contains("Schedule='Disabled AC'") && line.contains("Reason=Schedule is disabled")) {
                hasDisabledSkip = true;
            }
            if (line.contains("Schedule='Mon Fan'") && line.contains("Weekday mismatch")) {
                hasWeekdaySkip = true;
            }
        }
        assertTrue(hasDisabledSkip && hasWeekdaySkip, "Task 3 diagnostics record clear skip reasons");

        // Turn Light1 and Light2 off manually before Day 2 check
        state.setLight1On(false);
        state.setLight2On(false);

        // Advance to Mon Apr 28 8:15 AM -> daily runs again, mondayOnly runs, once stays skipped!
        state.tickSimulation(24 * 3600.0);
        assertTrue(!light1.isOn(), "Scenario 8: Completed ONCE Light1 did not run on Day 2");
        assertTrue(light2.isOn(), "Scenario 9: DAILY Light2 executed again on Day 2");
        assertTrue(fan.isOn(), "Scenario 10: Weekday Fan executed on Monday");
        assertTrue(!ac.isOn(), "Scenario 11: Disabled AC stayed OFF on Day 2");
    }

    // Scenarios 12, 13 & Backwards clock jump: Midnight rollover, 300s fast step, and clock reset to 6:00 AM -> 6:01 AM
    private static void testMidnightRolloverAndFastStepAndBackwardsClock() throws Exception {
        SmartHomeState state = newCleanStateAt(2025, 4, 27, 23, 55); // Sun 11:55 PM
        Light light1 = (Light) state.getManager().findById(SmartHomeManager.LIGHT_1_ID);

        state.createSchedule("Post-Midnight Light", SmartHomeManager.LIGHT_1_ID,
                ScheduleAction.ON, 0, 2, ScheduleRepeat.ONCE, null, true);

        // Jump in one 5-minute fast step (23:55 -> 00:00) -> not yet 00:02
        state.setSimulationStepSeconds(300.0);
        state.tickSimulation(state.getSimulationStepSeconds());
        assertTrue("Apr 28, 2025".equals(state.getSimulatedDate()), "Scenario 12: Midnight rolled to Apr 28, 2025");
        assertTrue(!light1.isOn(), "Light stays OFF before 12:02 AM");

        // Another 5-minute fast step (00:00 -> 00:05) -> MUST NOT miss 00:02!
        state.tickSimulation(state.getSimulationStepSeconds());
        assertTrue(light1.isOn(), "Scenarios 12 & 13: Fast 5m simulation caught 12:02 AM across midnight");

        // Even if caller sets clock directly backwards (10:24 -> 6:00 AM) via EnergyMonitor, 6:01 AM must trigger!
        SmartHomeState backwardsState = new SmartHomeState(); // starts 10:24 AM
        backwardsState.getScheduler().setConsoleDiagnosticsEnabled(false);
        for (Schedule s : backwardsState.getSchedules()) {
            backwardsState.deleteSchedule(s.getId());
        }
        backwardsState.setLight1On(false);
        backwardsState.getManager().getEnergyMonitor().setSimulationDateTime(2025, 4, 27, 6, 0);
        backwardsState.createSchedule("Early Light", SmartHomeManager.LIGHT_1_ID,
                ScheduleAction.ON, 6, 1, ScheduleRepeat.ONCE, null, true);
        backwardsState.tickSimulation(60.0); // reaches 6:01 AM cleanly!
        assertTrue(backwardsState.isLight1On(), "Backwards clock set to 6:00 AM executes 6:01 AM schedule on advance");
    }

    // Scenarios 14, 15: Multiple schedules execute & invalid appliance ID handled safely without crash
    private static void testMultipleSchedulesAndInvalidApplianceSafety() throws Exception {
        SmartHomeState state = newCleanStateAt(2025, 4, 27, 9, 0);
        Light light1 = (Light) state.getManager().findById(SmartHomeManager.LIGHT_1_ID);
        Light light2 = (Light) state.getManager().findById(SmartHomeManager.LIGHT_2_ID);
        Fan fan = (Fan) state.getManager().findById(SmartHomeManager.FAN_ID);

        state.createSchedule("L1 ON", SmartHomeManager.LIGHT_1_ID, ScheduleAction.ON, 9, 5, ScheduleRepeat.ONCE, null, true);
        state.getScheduler().addSchedule(new Schedule("sch-bad-ref", "Missing Device", "non-existent-99",
                ScheduleAction.ON, 9, 5, ScheduleRepeat.ONCE, null, true));
        state.createSchedule("L2 ON", SmartHomeManager.LIGHT_2_ID, ScheduleAction.ON, 9, 6, ScheduleRepeat.ONCE, null, true);
        state.createSchedule("Fan ON", SmartHomeManager.FAN_ID, ScheduleAction.ON, 9, 7, ScheduleRepeat.ONCE, null, true);

        state.tickSimulation(10 * 60.0); // -> 9:10 AM
        assertTrue(light1.isOn() && light2.isOn() && fan.isOn(),
                "Scenarios 14 & 15: All 3 valid schedules executed safely despite missing appliance ID");

        boolean foundMissingDiag = false;
        for (String d : state.getScheduler().getDiagnosticLog()) {
            if (d.contains("ApplianceId=non-existent-99") && d.contains("Found=false") && d.contains("Result=FAILED")) {
                foundMissingDiag = true;
                break;
            }
        }
        assertTrue(foundMissingDiag, "Scenario 15: Diagnostics logged Found=false & Result=FAILED for missing appliance");
    }

    // Live Clock regression test (root cause reported by user):
    // When "Use Live System Date & Time" (liveClockEnabled=true) is active, schedules targeting
    // the live system hour/minute/weekday execute when tickSimulation runs!
    private static void testLiveClockModeAndPersistenceReload() throws Exception {
        Path tempDir = Files.createTempDirectory("sh-live-sched-");
        try {
            PersistenceManager pm = new PersistenceManager(tempDir);
            SmartHomeState state = pm.loadApplicationState();
            state.getScheduler().setConsoleDiagnosticsEnabled(false);
            state.setLight1On(false);
            state.setLiveClockEnabled(true);

            Calendar now = Calendar.getInstance();
            int curH = now.get(Calendar.HOUR_OF_DAY);
            int curM = now.get(Calendar.MINUTE);
            DayOfWeek curDow = Scheduler.toDayOfWeek(now.get(Calendar.DAY_OF_WEEK));

            // Simulate user creating schedule for current live clock minute & today's DayOfWeek (just like saved sch-3!)
            Schedule liveLightOn = state.createSchedule("evening night", SmartHomeManager.LIGHT_1_ID,
                    ScheduleAction.ON, curH, curM, ScheduleRepeat.WEEKDAYS, EnumSet.of(curDow), true);
            assertTrue(liveLightOn.isEnabled(), "Live clock schedule created enabled");

            state.tickSimulation(15.0);
            assertTrue(state.isLight1On(), "ROOT CAUSE FIX: Live-clock schedule turned Light 1 ON at live time");
            assertTrue(liveLightOn.getLastExecutedDateKey() != null, "Live schedule recorded execution date");

            // Confirm repeated ticks inside the same live minute do NOT re-execute
            int logCountBefore = state.getScheduler().getExecutionLog().size();
            state.setLight1On(false);
            state.tickSimulation(15.0);
            assertTrue(!state.isLight1On() && state.getScheduler().getExecutionLog().size() == logCountBefore,
                    "No duplicate execution within same live clock minute");

            // Confirm persistence reload preserves liveClockEnabled & execution date without re-triggering
            state.saveNow();
            PersistenceManager pmReload = new PersistenceManager(tempDir);
            SmartHomeState reloaded = pmReload.loadApplicationState();
            reloaded.getScheduler().setConsoleDiagnosticsEnabled(false);
            assertTrue(reloaded.isLiveClockEnabled(), "Live clock mode persisted cleanly");
            Schedule reloadedSched = reloaded.getScheduler().findById(liveLightOn.getId());
            assertTrue(reloadedSched != null && reloadedSched.isEnabled() && reloadedSched.getLastExecutedDateKey() != null,
                    "Schedule state persisted across reload");
            reloaded.tickSimulation(15.0);
            assertTrue(!reloaded.isLight1On(), "Reloaded already-executed schedule does not duplicate run");
        } finally {
            deleteDirQuiet(tempDir);
        }
    }

    // Scenarios 16, 17: Dashboard UI & Energy Monitoring sync automatically after scheduled execution
    private static void testDashboardAndEnergySynchronization() throws Exception {
        final SmartHomeState state = newCleanStateAt(2025, 4, 27, 5, 55);
        state.setSimulationActive(true);
        state.createSchedule("Morning Glow", SmartHomeManager.LIGHT_1_ID,
                ScheduleAction.ON, 6, 0, ScheduleRepeat.ONCE, null, true);

        SwingUtilities.invokeAndWait(new Runnable() {
            @Override
            public void run() {
                SmartHomeDashboard dashboard = new SmartHomeDashboard(state);
                dashboard.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
                dashboard.setVisible(false);
                JPanel schedView = SecondaryViews.createSchedulerView(state);
                assertTrue(schedView.getComponentCount() > 0, "Scheduler view builds");

                assertTrue(!state.isAnyLightOn() && state.getLightsPowerWatts() == 0,
                        "Scenario 16: Dashboard initially shows Light OFF / 0 W");

                // Advance 65 minutes (5:55 -> 7:00 AM): turns Light 1 ON at 6:00 AM -> 1 hour runtime = 0.010 kWh
                state.tickSimulation(65 * 60.0);
                assertTrue(state.isLight1On() && state.isAnyLightOn(), "Scenario 16: Dashboard Light ON synchronized");
                assertTrue(state.getLightsPowerWatts() == 10 && state.getActiveLightsCount() == 1,
                        "Scenario 16: Summary metrics updated to 1/2 ON and 10 W");
                assertClose(state.getLightsEnergyKwh(), 0.010, 1e-6,
                        "Scenario 17: EnergyMonitor accumulated exact 0.010 kWh (10W * 1h / 1000)");
                assertClose(state.getEstimatedCost(), 0.12, 1e-4,
                        "Scenario 17: Estimated cost updated to ₹0.12 at ₹12/kWh");

                dashboard.dispose();
            }
        });
    }

    // Task 6 Walkthrough: 6:00 AM -> schedule Light ON at 6:01 AM -> advance clock -> verify ON, UI, log, energy
    private static void testTask6LiveDemoWalkthroughSixAmToSixZeroOneAm() throws Exception {
        SmartHomeState state = new SmartHomeState();
        state.getScheduler().setConsoleDiagnosticsEnabled(false);
        for (Schedule s : state.getSchedules()) {
            state.deleteSchedule(s.getId());
        }
        state.resetEnergySimulation();
        state.setAllLightsOn(false);
        state.setFanOn(false);
        state.setAcOn(false);
        state.setLiveClockEnabled(false);
        state.setSimulationDateTime(2025, 4, 27, 6, 0);

        Light light1 = (Light) state.getManager().findById(SmartHomeManager.LIGHT_1_ID);
        assertTrue(!light1.isOn(), "Task 6 Step 1: Light starts OFF at 6:00 AM");
        assertTrue("6:00 AM".equals(state.getSimulatedTime()), "Task 6 Step 1: Simulator clock set to 6:00 AM");

        Schedule demoSched = state.createSchedule("Dawn Light ON", SmartHomeManager.LIGHT_1_ID,
                ScheduleAction.ON, 6, 1, ScheduleRepeat.ONCE, null, true);
        assertTrue(demoSched.isEnabled() && state.isSimulationActive(),
                "Task 6 Steps 2-4: Schedule enabled and Simulation Active = true");

        // Advance in 15s ticks (like dashboard timer) from 6:00:00 -> 6:00:45 -> 6:01:00
        for (int i = 0; i < 3; i++) {
            state.tickSimulation(15.0);
            assertTrue(!light1.isOn(), "Task 6: Still OFF before 6:01 AM (" + state.getSimulatedTime() + ")");
        }
        state.tickSimulation(15.0); // 6:01:00 AM!

        assertTrue("6:01 AM".equals(state.getSimulatedTime()), "Task 6 Step 5: Simulator clock reached 6:01 AM");
        assertTrue(light1.isOn() && state.isLight1On() && state.getLightsPowerWatts() == 10,
                "Task 6 Step 6-7: Light turned ON at 6:01 AM and state shows 10 W");
        assertTrue(!state.getScheduler().getExecutionLog().isEmpty()
                && state.getLastScheduleExecutionMessage().contains("Dawn Light ON"),
                "Task 6 Step 8: Execution log recorded 'Dawn Light ON'");

        // Advance 1 simulated hour (6:01 -> 7:01 AM) to verify energy tracking on Task 6 walkthrough
        state.tickSimulation(3600.0);
        assertClose(state.getLightsEnergyKwh(), 0.010, 1e-6,
                "Task 6 Step 9: Energy monitoring tracked 0.010 kWh over 1 hour");
        assertClose(state.getTotalEnergyKwh(), 0.010, 1e-6,
                "Task 6 Step 9: Total energy equals 0.010 kWh");
    }
}
