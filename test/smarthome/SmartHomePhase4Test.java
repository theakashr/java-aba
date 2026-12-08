package smarthome;

import smarthome.model.ACMode;
import smarthome.model.AirConditioner;
import smarthome.model.Fan;
import smarthome.model.InvalidSettingException;
import smarthome.model.Light;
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
import java.time.DayOfWeek;
import java.util.EnumSet;

/**
 * Automated verification suite for Phase 4 Smart Scheduler and Automated Appliance Execution.
 * Covers Tests 1 through 16.
 */
public class SmartHomePhase4Test {

    private static int assertions = 0;

    public static void main(String[] args) throws Exception {
        test1And2LightOnOffSchedules();
        test3FanSchedulePreservesSpeed();
        test4AcSchedulePreservesTempAndMode();
        test5DisabledScheduleDoesNotExecute();
        test6DailyScheduleAcrossDays();
        test7WeekdayScheduleSelection();
        test8OnceScheduleCompletesAndDoesNotRepeat();
        test9MidnightBoundaryDateProgression();
        test10FastSimulationSpeedTriggersAccurately();
        test11EnergyAccumulationStartsAndStopsOnSchedule();
        test12NoDuplicateExecutionWithinSameMinute();
        test13ScheduleEditingAndAtomicValidation();
        test14ScheduleDeletionStopsExecution();
        test15UiSynchronizationAndSchedulerView();
        test16ValidationRejectsInvalidInputs();

        System.out.println("ALL PHASE 4 SCHEDULER TESTS PASSED (" + assertions + " assertions)");
        System.exit(0);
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

    private static SmartHomeState newCleanStateAt(int year, int month, int day, int hour24, int minute) throws Exception {
        SmartHomeManager mgr = new SmartHomeManager();
        mgr.registerAppliance(new Light(SmartHomeManager.LIGHT_1_ID, "Living Room Light 1", 10.0));
        mgr.registerAppliance(new Light(SmartHomeManager.LIGHT_2_ID, "Bedroom Light 2", 10.0));
        mgr.registerAppliance(new Fan(SmartHomeManager.FAN_ID, "Living Room Fan"));
        mgr.registerAppliance(new AirConditioner(SmartHomeManager.AC_ID, "Master Air Conditioner"));
        mgr.getEnergyMonitor().setSimulationDateTime(year, month, day, hour24, minute);

        SmartHomeState state = new SmartHomeState(mgr);
        // Remove seeded default schedules for isolated controlled testing
        for (Schedule s : state.getSchedules()) {
            state.deleteSchedule(s.getId());
        }
        return state;
    }

    // Tests 1 & 2 — Light ON and Light OFF
    private static void test1And2LightOnOffSchedules() throws Exception {
        SmartHomeState state = newCleanStateAt(2025, 4, 27, 6, 50);
        Light light = (Light) state.getManager().findById(SmartHomeManager.LIGHT_1_ID);
        assertTrue(!light.isOn(), "Test 1: Light starts OFF");

        state.createSchedule("Morning Light", SmartHomeManager.LIGHT_1_ID, ScheduleAction.ON, 7, 0, ScheduleRepeat.ONCE, null, true);
        state.createSchedule("Morning Light Off", SmartHomeManager.LIGHT_1_ID, ScheduleAction.OFF, 7, 30, ScheduleRepeat.ONCE, null, true);

        state.tickSimulation(10 * 60.0); // -> 7:00 AM
        assertTrue(light.isOn(), "Test 1: Light object turned ON at 7:00 AM");

        state.tickSimulation(30 * 60.0); // -> 7:30 AM
        assertTrue(!light.isOn(), "Test 2: Light object turned OFF at 7:30 AM");
    }

    // Test 3 — Fan ON & OFF preserving speed
    private static void test3FanSchedulePreservesSpeed() throws Exception {
        SmartHomeState state = newCleanStateAt(2025, 4, 27, 8, 0);
        Fan fan = (Fan) state.getManager().findById(SmartHomeManager.FAN_ID);
        fan.setSpeed(4); // 65 W

        state.createSchedule("Fan ON", SmartHomeManager.FAN_ID, ScheduleAction.ON, 8, 15, ScheduleRepeat.ONCE, null, true);
        state.createSchedule("Fan OFF", SmartHomeManager.FAN_ID, ScheduleAction.OFF, 8, 45, ScheduleRepeat.ONCE, null, true);

        state.tickSimulation(15 * 60.0); // 8:15 AM
        assertTrue(fan.isOn() && fan.getSpeed() == 4, "Test 3: Fan turned ON keeping speed 4");

        state.tickSimulation(30 * 60.0); // 8:45 AM
        assertTrue(!fan.isOn() && fan.getSpeed() == 4, "Test 3: Fan turned OFF keeping speed 4");
    }

    // Test 4 — AC ON & OFF preserving temperature and mode
    private static void test4AcSchedulePreservesTempAndMode() throws Exception {
        SmartHomeState state = newCleanStateAt(2025, 4, 27, 21, 0);
        AirConditioner ac = (AirConditioner) state.getManager().findById(SmartHomeManager.AC_ID);
        ac.setTemperatureC(21);
        ac.setMode(ACMode.HEAT);

        state.createSchedule("Night AC ON", SmartHomeManager.AC_ID, ScheduleAction.ON, 21, 30, ScheduleRepeat.ONCE, null, true);
        state.createSchedule("Night AC OFF", SmartHomeManager.AC_ID, ScheduleAction.OFF, 22, 0, ScheduleRepeat.ONCE, null, true);

        state.tickSimulation(30 * 60.0); // 9:30 PM
        assertTrue(ac.isOn() && ac.getTemperatureC() == 21 && ac.getMode() == ACMode.HEAT,
                "Test 4: AC turned ON preserving 21C & HEAT");

        state.tickSimulation(30 * 60.0); // 10:00 PM
        assertTrue(!ac.isOn() && ac.getTemperatureC() == 21 && ac.getMode() == ACMode.HEAT,
                "Test 4: AC turned OFF preserving 21C & HEAT");
    }

    // Test 5 — Disabled schedule does not execute
    private static void test5DisabledScheduleDoesNotExecute() throws Exception {
        SmartHomeState state = newCleanStateAt(2025, 4, 27, 9, 0);
        Light light = (Light) state.getManager().findById(SmartHomeManager.LIGHT_1_ID);

        state.createSchedule("Disabled Light", SmartHomeManager.LIGHT_1_ID, ScheduleAction.ON, 9, 15, ScheduleRepeat.ONCE, null, false);
        state.tickSimulation(30 * 60.0); // 9:30 AM
        assertTrue(!light.isOn(), "Test 5: Disabled schedule must not execute");
    }

    // Test 6 — Daily schedule executes once per day across multiple days
    private static void test6DailyScheduleAcrossDays() throws Exception {
        SmartHomeState state = newCleanStateAt(2025, 4, 27, 6, 55);
        final int[] count = {0};
        state.getScheduler().setExecutionListener(new Scheduler.ExecutionListener() {
            @Override
            public void onScheduleExecuted(Schedule schedule, smarthome.model.Appliance appliance, String message) {
                count[0]++;
            }
        });

        state.createSchedule("Daily Light ON", SmartHomeManager.LIGHT_1_ID, ScheduleAction.ON, 7, 0, ScheduleRepeat.DAILY, null, true);
        state.tickSimulation(10 * 60.0); // Day 1 -> 7:05 AM
        assertTrue(count[0] == 1, "Test 6: Daily schedule executes on Day 1");

        state.setLight1On(false);
        state.tickSimulation(23 * 3600.0 + 45 * 60.0); // Day 2 -> 6:50 AM (still before 7:00)
        assertTrue(count[0] == 1, "Test 6: Daily schedule does not execute early on Day 2");

        state.tickSimulation(15 * 60.0); // Day 2 -> 7:05 AM
        assertTrue(count[0] == 2 && state.isLight1On(), "Test 6: Daily schedule executes again on Day 2");
    }

    // Test 7 — Weekday schedule executes only on selected weekdays
    private static void test7WeekdayScheduleSelection() throws Exception {
        // 2025-04-27 is Sunday; 28=Monday, 29=Tuesday, 30=Wednesday
        SmartHomeState state = newCleanStateAt(2025, 4, 27, 8, 0);
        final int[] count = {0};
        state.getScheduler().setExecutionListener(new Scheduler.ExecutionListener() {
            @Override
            public void onScheduleExecuted(Schedule schedule, smarthome.model.Appliance appliance, String message) {
                count[0]++;
            }
        });

        EnumSet<DayOfWeek> monWed = EnumSet.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY);
        state.createSchedule("Mon/Wed Fan", SmartHomeManager.FAN_ID, ScheduleAction.ON, 9, 0, ScheduleRepeat.WEEKDAYS, monWed, true);

        state.tickSimulation(2 * 3600.0); // Sun 10:00 AM (unselected)
        assertTrue(count[0] == 0 && !state.isFanOn(), "Test 7: Skips Sunday");

        state.tickSimulation(24 * 3600.0); // Mon 10:00 AM (selected)
        assertTrue(count[0] == 1 && state.isFanOn(), "Test 7: Executes Monday");

        state.setFanOn(false);
        state.tickSimulation(24 * 3600.0); // Tue 10:00 AM (unselected)
        assertTrue(count[0] == 1 && !state.isFanOn(), "Test 7: Skips Tuesday");

        state.tickSimulation(24 * 3600.0); // Wed 10:00 AM (selected)
        assertTrue(count[0] == 2 && state.isFanOn(), "Test 7: Executes Wednesday");
    }

    // Test 8 — Once schedule executes only once and becomes Completed
    private static void test8OnceScheduleCompletesAndDoesNotRepeat() throws Exception {
        SmartHomeState state = newCleanStateAt(2025, 4, 27, 10, 0);
        Schedule once = state.createSchedule("One-Time Light", SmartHomeManager.LIGHT_1_ID, ScheduleAction.ON, 10, 10, ScheduleRepeat.ONCE, null, true);

        state.tickSimulation(15 * 60.0); // 10:15 AM
        assertTrue(state.isLight1On() && once.isCompleted(), "Test 8: Once schedule executes and marks completed");
        assertTrue("Completed".equals(once.getStatusLabel()), "Test 8: Status reads Completed");

        state.setLight1On(false);
        // Even toggling enable off/on or advancing 24 hours must not re-run a completed ONCE schedule
        state.toggleSchedule(once.getId());
        state.toggleSchedule(once.getId());
        state.tickSimulation(24 * 3600.0);
        assertTrue(!state.isLight1On(), "Test 8: Completed ONCE schedule does not re-execute next day or on toggle");
    }

    // Test 9 — Midnight date & day progression
    private static void test9MidnightBoundaryDateProgression() throws Exception {
        SmartHomeState state = newCleanStateAt(2025, 4, 27, 23, 55); // Sun Apr 27, 2025
        state.createSchedule("Midnight Light OFF", SmartHomeManager.LIGHT_1_ID, ScheduleAction.ON, 0, 5,
                ScheduleRepeat.WEEKDAYS, EnumSet.of(DayOfWeek.MONDAY), true);

        state.tickSimulation(15 * 60.0); // -> Mon Apr 28, 2025 12:10 AM
        assertTrue("Apr 28, 2025".equals(state.getSimulatedDate()), "Test 9: Date rolls across midnight to Apr 28, 2025");
        assertTrue(state.isLight1On(), "Test 9: Monday 12:05 AM schedule executed after midnight");
    }

    // Test 10 — Fast simulation speed (e.g. 5m = 300s step) still detects scheduled minute
    private static void test10FastSimulationSpeedTriggersAccurately() throws Exception {
        SmartHomeState state = newCleanStateAt(2025, 4, 27, 6, 58);
        state.setSimulationStepSeconds(300.0); // 5 min/tick
        state.createSchedule("Fast Step Schedule", SmartHomeManager.LIGHT_1_ID, ScheduleAction.ON, 7, 0, ScheduleRepeat.ONCE, null, true);

        state.tickSimulation(state.getSimulationStepSeconds()); // Jumps 6:58 -> 7:03 AM
        assertTrue(state.isLight1On(), "Test 10: Schedule at 7:00 AM triggered during 5-minute fast step");
    }

    // Test 11 — Energy integration starts and stops accurately with scheduled ON/OFF
    private static void test11EnergyAccumulationStartsAndStopsOnSchedule() throws Exception {
        SmartHomeState state = newCleanStateAt(2025, 4, 27, 6, 0);
        AirConditioner ac = (AirConditioner) state.getManager().findById(SmartHomeManager.AC_ID);
        ac.setTemperatureC(24);
        ac.setMode(ACMode.COOL); // 1200 W

        state.createSchedule("AC Start", SmartHomeManager.AC_ID, ScheduleAction.ON, 7, 0, ScheduleRepeat.ONCE, null, true);
        state.createSchedule("AC Stop", SmartHomeManager.AC_ID, ScheduleAction.OFF, 9, 0, ScheduleRepeat.ONCE, null, true);

        state.tickSimulation(4.0 * 3600.0); // 6:00 AM -> 10:00 AM (AC ran 7:00 -> 9:00 = 2.0h = 2.40 kWh)
        assertTrue(!ac.isOn(), "Test 11: AC stopped at 9:00 AM");
        assertClose(ac.getEnergyConsumptionKwh(), 2.40, 1e-4, "Test 11: AC accumulated exactly 2.40 kWh");
        assertClose(state.getTotalEnergyKwh(), 2.40, 1e-4, "Test 11: Total energy 2.40 kWh");
        assertClose(state.getEstimatedCost(), 2.40 * 12.0, 1e-3, "Test 11: Cost ₹28.80 preserved");
    }

    // Test 12 — Multiple ticks within the same scheduled minute do not duplicate execution
    private static void test12NoDuplicateExecutionWithinSameMinute() throws Exception {
        SmartHomeState state = newCleanStateAt(2025, 4, 27, 10, 53);
        final int[] execCount = {0};
        state.getScheduler().setExecutionListener(new Scheduler.ExecutionListener() {
            @Override
            public void onScheduleExecuted(Schedule schedule, smarthome.model.Appliance appliance, String message) {
                execCount[0]++;
            }
        });

        state.createSchedule("No Dup", SmartHomeManager.LIGHT_1_ID, ScheduleAction.ON, 10, 54, ScheduleRepeat.DAILY, null, true);
        for (int i = 0; i < 8; i++) {
            state.tickSimulation(15.0); // Advances 10:53:00 -> 10:55:00 in 15s ticks
        }
        assertTrue(execCount[0] == 1, "Test 12: Triggered exactly once despite 4 ticks inside 10:54 minute");
    }

    // Test 13 — Editing schedule updates structured settings and preserves old on failed edit
    private static void test13ScheduleEditingAndAtomicValidation() throws Exception {
        SmartHomeState state = newCleanStateAt(2025, 4, 27, 10, 0);
        Schedule s = state.createSchedule("Orig", SmartHomeManager.LIGHT_1_ID, ScheduleAction.ON, 10, 30, ScheduleRepeat.ONCE, null, true);

        boolean failed = false;
        try {
            state.editSchedule(s.getId(), "", SmartHomeManager.FAN_ID, ScheduleAction.OFF, 25, 0, ScheduleRepeat.DAILY, null, true);
        } catch (InvalidSettingException ex) {
            failed = true;
        }
        assertTrue(failed && "Orig".equals(s.getName()) && s.getHour24() == 10,
                "Test 13: Failed edit preserves previous valid schedule");

        state.editSchedule(s.getId(), "Updated Fan", SmartHomeManager.FAN_ID, ScheduleAction.ON, 10, 15, ScheduleRepeat.DAILY, null, true);
        state.tickSimulation(15 * 60.0); // 10:15 AM
        assertTrue(state.isFanOn() && "Updated Fan".equals(s.getName()), "Test 13: Edited schedule executes at updated time");
    }

    // Test 14 — Deletion stops future execution
    private static void test14ScheduleDeletionStopsExecution() throws Exception {
        SmartHomeState state = newCleanStateAt(2025, 4, 27, 10, 0);
        Schedule s = state.createSchedule("Temp", SmartHomeManager.LIGHT_1_ID, ScheduleAction.ON, 10, 10, ScheduleRepeat.ONCE, null, true);
        state.deleteSchedule(s.getId());
        assertTrue(state.getSchedules().isEmpty(), "Test 14: Schedule removed from list");

        state.tickSimulation(20 * 60.0); // 10:20 AM
        assertTrue(!state.isLight1On(), "Test 14: Deleted schedule does not execute");
    }

    // Test 15 — UI synchronization with Dashboard and SchedulerView on EDT
    private static void test15UiSynchronizationAndSchedulerView() throws Exception {
        SwingUtilities.invokeAndWait(new Runnable() {
            @Override
            public void run() {
                SmartHomeDashboard dashboard = new SmartHomeDashboard();
                dashboard.setVisible(false);

                SmartHomeState state = new SmartHomeState();
                assertTrue(state.isLight1On(), "Test 15: Light 1 initially ON");
                JPanel schedView = SecondaryViews.createSchedulerView(state);
                assertTrue(schedView.getComponentCount() > 0, "Test 15: SchedulerView builds cleanly");

                // Default sch-1 turns OFF Light 1 at 10:54 AM (clock starts 10:24 AM)
                state.tickSimulation(30 * 60.0); // 10:24 -> 10:54 AM
                assertTrue(!state.isLight1On(), "Test 15: Default 10:54 AM schedule turned OFF Light 1");
                assertTrue(state.getLightsPowerWatts() == 0, "Test 15: Lights summary power updated to 0 W");
                assertTrue(state.getLastScheduleExecutionMessage().contains("Turn OFF Light 1"),
                        "Test 15: Execution feedback message recorded");

                dashboard.dispose();
            }
        });
    }

    // Test 16 — Validation rejects invalid schedule configuration
    private static void test16ValidationRejectsInvalidInputs() throws Exception {
        Scheduler scheduler = new Scheduler();
        checkRejected(scheduler, "", "light-1", ScheduleAction.ON, 8, 0, ScheduleRepeat.ONCE, null, "empty name");
        checkRejected(scheduler, "Bad Hour", "light-1", ScheduleAction.ON, 24, 0, ScheduleRepeat.ONCE, null, "hour=24");
        checkRejected(scheduler, "Bad Hour Neg", "light-1", ScheduleAction.ON, -1, 0, ScheduleRepeat.ONCE, null, "hour=-1");
        checkRejected(scheduler, "Bad Min", "light-1", ScheduleAction.ON, 8, 60, ScheduleRepeat.ONCE, null, "minute=60");
        checkRejected(scheduler, "No Days", "light-1", ScheduleAction.ON, 8, 0, ScheduleRepeat.WEEKDAYS, EnumSet.noneOf(DayOfWeek.class), "empty weekdays");
        checkRejected(scheduler, "Null Action", "light-1", null, 8, 0, ScheduleRepeat.ONCE, null, "null action");

        // Duplicate ID check
        boolean dupRejected = false;
        try {
            scheduler.addSchedule(new Schedule("dup-1", "A", "light-1", ScheduleAction.ON, 8, 0, ScheduleRepeat.ONCE, null, true));
            scheduler.addSchedule(new Schedule("dup-1", "B", "light-1", ScheduleAction.OFF, 9, 0, ScheduleRepeat.ONCE, null, true));
        } catch (InvalidSettingException ex) {
            dupRejected = true;
        }
        assertTrue(dupRejected, "Test 16: Duplicate schedule ID rejected");
    }

    private static void checkRejected(Scheduler scheduler, String name, String appId, ScheduleAction act,
                                      int h, int m, ScheduleRepeat rep, EnumSet<DayOfWeek> days, String caseDesc) {
        boolean threw = false;
        try {
            scheduler.createSchedule(name, appId, act, h, m, rep, days, true);
        } catch (InvalidSettingException ex) {
            threw = true;
        }
        assertTrue(threw, "Test 16: Rejected invalid " + caseDesc);
    }
}
