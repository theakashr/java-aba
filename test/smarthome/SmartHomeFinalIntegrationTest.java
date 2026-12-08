package smarthome;

import smarthome.model.ACMode;
import smarthome.model.AirConditioner;
import smarthome.model.Appliance;
import smarthome.model.ApplianceState;
import smarthome.model.EnergyMonitor;
import smarthome.model.EnergyMonitor.EnergyPoint;
import smarthome.model.Fan;
import smarthome.model.InvalidSettingException;
import smarthome.model.Light;
import smarthome.model.PersistenceManager;
import smarthome.model.Schedule;
import smarthome.model.ScheduleAction;
import smarthome.model.ScheduleRepeat;
import smarthome.model.Scheduler;
import smarthome.model.SmartHomeManager;
import smarthome.model.SmartHomeState;
import smarthome.model.SmartHomeState.NavSection;
import smarthome.ui.SecondaryViews;
import smarthome.ui.SmartHomeDashboard;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.stream.Stream;

/**
 * End-to-end final integration test suite validating Phases 1 through 5 together:
 * Swing dashboard startup/shutdown, OOP appliance controls, validation,
 * energy & cost math, automated scheduler execution across days/midnight,
 * and local persistence + corruption recovery + reset flows.
 */
public class SmartHomeFinalIntegrationTest {

    private static int assertions = 0;

    public static void main(String[] args) throws Exception {
        try {
            testDashboardStartupAndShutdown();
            testApplianceRegistrationAndControls();
            testInvalidInputHandling();
            testEnergyCostTariffAndChartIntegration();
            testSchedulerOnceDailyWeekdayMidnightAndEnergy();
            testPersistenceSaveRestoreCorruptionAndReset();

            System.out.println("FINAL INTEGRATION TEST PASSED (" + assertions + " assertions)");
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

    private static void testDashboardStartupAndShutdown() throws Exception {
        final Path tempDir = Files.createTempDirectory("sh-final-startup-");
        try {
            SwingUtilities.invokeAndWait(new Runnable() {
                @Override
                public void run() {
                    PersistenceManager pm = new PersistenceManager(tempDir);
                    SmartHomeState state = pm.loadApplicationState();
                    SmartHomeDashboard dashboard = new SmartHomeDashboard(state);
                    dashboard.setVisible(true);
                    dashboard.setSize(1086, 606);
                    dashboard.doLayout();

                    assertTrue("Smart Home Appliance Controller Simulator".equals(dashboard.getTitle()),
                            "Window title matches specification");
                    assertTrue(state.getActiveSection() == NavSection.DASHBOARD, "Dashboard initially active");

                    for (NavSection sec : NavSection.values()) {
                        state.setActiveSection(sec);
                        assertTrue(state.getActiveSection() == sec, "Navigation switches to " + sec);
                    }
                    state.setActiveSection(NavSection.DASHBOARD);

                    // Construct all secondary views on EDT cleanly
                    JPanel v1 = SecondaryViews.createApplianceManagementView(state);
                    JPanel v2 = SecondaryViews.createEnergyDetailView(state);
                    JPanel v3 = SecondaryViews.createSchedulerView(state);
                    JPanel v4 = SecondaryViews.createSettingsView(state);
                    JPanel v5 = SecondaryViews.createAboutView(state);
                    assertTrue(v1.getComponentCount() > 0 && v2.getComponentCount() > 0
                            && v3.getComponentCount() > 0 && v4.getComponentCount() > 0
                            && v5.getComponentCount() > 0, "All secondary views initialized");

                    // Simulate user change + window closing flush (override EXIT_ON_CLOSE in test harness)
                    state.setFanOn(true);
                    dashboard.setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
                    dashboard.dispatchEvent(new WindowEvent(dashboard, WindowEvent.WINDOW_CLOSING));
                    dashboard.dispose();
                }
            });
            assertTrue(Files.exists(tempDir.resolve(PersistenceManager.APPLIANCES_FILE)),
                    "Persistence files written on startup/shutdown");
        } finally {
            deleteDirQuiet(tempDir);
        }
    }

    private static void testApplianceRegistrationAndControls() throws Exception {
        SmartHomeManager mgr = new SmartHomeManager();
        Light l1 = new Light("l1", "Porch Light", 12.0);
        Fan f1 = new Fan("f1", "Dining Fan");
        AirConditioner ac1 = new AirConditioner("ac1", "Study AC");
        mgr.registerAppliance(l1);
        mgr.registerAppliance(f1);
        mgr.registerAppliance(ac1);

        boolean dupThrew = false;
        try {
            mgr.registerAppliance(new Light("l1", "Dup Light", 10.0));
        } catch (InvalidSettingException ex) {
            dupThrew = true;
        }
        assertTrue(dupThrew, "Duplicate appliance ID rejected");

        // Light ON/OFF
        mgr.switchOn("l1");
        assertTrue(l1.isOn() && l1.getState() == ApplianceState.ON, "Light ON");
        assertClose(l1.getCurrentPowerWatts(), 12.0, 1e-6, "Light power 12 W");
        mgr.switchOff("l1");
        assertTrue(!l1.isOn() && l1.getCurrentPowerWatts() == 0.0, "Light OFF draws 0 W");

        // Fan ON/OFF + Speed 1..5
        mgr.setFanSpeed("f1", 5);
        mgr.switchOn("f1");
        assertTrue(f1.isOn() && f1.getSpeed() == 5, "Fan ON at speed 5");
        assertClose(f1.getCurrentPowerWatts(), 80.0, 1e-6, "Fan speed 5 draws 80 W");
        mgr.switchOff("f1");
        assertClose(f1.getCurrentPowerWatts(), 0.0, 1e-6, "Fan OFF draws 0 W");

        // AC ON/OFF + Temperature + Modes
        mgr.setACTemperature("ac1", 18);
        mgr.setACMode("ac1", ACMode.COOL);
        mgr.switchOn("ac1");
        assertTrue(ac1.isOn() && ac1.getTemperatureC() == 18 && ac1.getMode() == ACMode.COOL,
                "AC ON 18C COOL");
        assertClose(ac1.getCurrentPowerWatts(), 1500.0, 1e-6, "AC 18C COOL draws 1500 W");
        mgr.setACMode("ac1", ACMode.FAN);
        assertClose(ac1.getCurrentPowerWatts(), 140.0, 1e-6, "AC FAN mode draws 140 W");
        mgr.setACMode("ac1", ACMode.HEAT);
        mgr.setACTemperature("ac1", 26);
        assertTrue(ac1.getMode() == ACMode.HEAT && ac1.getTemperatureC() == 26, "AC HEAT 26C");
        mgr.setACMode("ac1", ACMode.AUTO);
        assertTrue(ac1.getMode() == ACMode.AUTO, "AC AUTO mode");
        mgr.switchOff("ac1");
        assertClose(ac1.getCurrentPowerWatts(), 0.0, 1e-6, "AC OFF draws 0 W");
    }

    private static void testInvalidInputHandling() throws Exception {
        SmartHomeState state = new SmartHomeState();
        int origSpeed = state.getFanSpeed();
        int origTemp = state.getAcTemperature();
        double origTariff = state.getRatePerKwh();

        for (int badSpeed : new int[]{0, -1, 6, 42}) {
            boolean threw = false;
            try {
                state.setFanSpeed(badSpeed);
            } catch (InvalidSettingException ex) {
                threw = true;
            }
            assertTrue(threw && state.getFanSpeed() == origSpeed, "Rejected invalid fan speed " + badSpeed);
        }

        for (int badTemp : new int[]{10, 15, 31, 50}) {
            boolean threw = false;
            try {
                state.setAcTemperature(badTemp);
            } catch (InvalidSettingException ex) {
                threw = true;
            }
            assertTrue(threw && state.getAcTemperature() == origTemp, "Rejected invalid AC temp " + badTemp);
        }

        for (double badTariff : new double[]{-0.01, -20.0, 500.5, Double.NaN}) {
            boolean threw = false;
            try {
                state.setRatePerKwh(badTariff);
            } catch (InvalidSettingException ex) {
                threw = true;
            }
            assertTrue(threw && Math.abs(state.getRatePerKwh() - origTariff) < 1e-6,
                    "Rejected invalid tariff " + badTariff);
        }

        boolean badDateThrew = false;
        try {
            state.getManager().getEnergyMonitor().setSimulationDateTime(2025, 2, 30, 10, 0);
        } catch (InvalidSettingException ex) {
            badDateThrew = true;
        }
        assertTrue(badDateThrew, "Rejected invalid calendar date Feb 30");

        boolean badSchedThrew = false;
        try {
            state.createSchedule("", SmartHomeManager.LIGHT_1_ID, ScheduleAction.ON, 25, 99,
                    ScheduleRepeat.WEEKDAYS, EnumSet.noneOf(DayOfWeek.class), true);
        } catch (InvalidSettingException ex) {
            badSchedThrew = true;
        }
        assertTrue(badSchedThrew, "Rejected invalid schedule parameters");
    }

    private static void testEnergyCostTariffAndChartIntegration() throws Exception {
        SmartHomeManager mgr = new SmartHomeManager();
        Light light = new Light(SmartHomeManager.LIGHT_1_ID, "Light 1", 10.0);
        Fan fan = new Fan(SmartHomeManager.FAN_ID, "Fan 1", 75.0);
        AirConditioner ac = new AirConditioner(SmartHomeManager.AC_ID, "AC 1");
        ac.setTemperatureC(24);
        ac.setMode(ACMode.COOL); // 1200 W
        mgr.registerAppliance(light);
        mgr.registerAppliance(fan);
        mgr.registerAppliance(ac);

        SmartHomeState state = new SmartHomeState(mgr);
        // Remove seeded schedules so energy test is pure
        for (Schedule s : state.getSchedules()) {
            state.deleteSchedule(s.getId());
        }

        light.turnOn(0L);
        state.tickSimulation(5.0 * 3600.0); // 0.05 kWh
        light.turnOff(0L);

        fan.turnOn(0L);
        state.tickSimulation(8.0 * 3600.0); // 0.60 kWh
        fan.turnOff(0L);

        ac.turnOn(0L);
        state.tickSimulation(2.0 * 3600.0); // 2.40 kWh
        ac.turnOff(0L);

        assertClose(state.getLightsEnergyKwh(), 0.05, 1e-6, "Light energy 0.05 kWh");
        assertClose(state.getFanEnergyKwh(), 0.60, 1e-6, "Fan energy 0.60 kWh");
        assertClose(state.getAcEnergyKwh(), 2.40, 1e-6, "AC energy 2.40 kWh");
        assertClose(state.getTotalEnergyKwh(), 3.05, 1e-6, "Total energy 3.05 kWh");
        assertClose(state.getEstimatedCost(), 36.60, 1e-4, "Cost at ₹12/kWh = ₹36.60");

        state.setRatePerKwh(10.0);
        assertClose(state.getTotalEnergyKwh(), 3.05, 1e-6, "Energy unchanged on tariff update");
        assertClose(state.getEstimatedCost(), 30.50, 1e-4, "Cost updated to ₹30.50");

        List<EnergyPoint> series = state.getHourlyEnergy();
        assertTrue(!series.isEmpty(), "Chart series populated");
        assertClose(series.get(series.size() - 1).getKwh(), 3.05, 1e-3, "Chart reflects 3.05 kWh total");
    }

    private static void testSchedulerOnceDailyWeekdayMidnightAndEnergy() throws Exception {
        SmartHomeManager mgr = new SmartHomeManager();
        mgr.registerAppliance(new Light(SmartHomeManager.LIGHT_1_ID, "Light 1", 10.0));
        mgr.registerAppliance(new Fan(SmartHomeManager.FAN_ID, "Fan 1"));
        mgr.registerAppliance(new AirConditioner(SmartHomeManager.AC_ID, "AC 1"));
        // Start Sunday Apr 27, 2025 at 23:50
        mgr.getEnergyMonitor().setSimulationDateTime(2025, 4, 27, 23, 50);

        SmartHomeState state = new SmartHomeState(mgr);
        for (Schedule s : state.getSchedules()) {
            state.deleteSchedule(s.getId());
        }

        final int[] triggerCounts = {0};
        state.getScheduler().setExecutionListener(new Scheduler.ExecutionListener() {
            @Override
            public void onScheduleExecuted(Schedule schedule, Appliance appliance, String message) {
                triggerCounts[0]++;
            }
        });

        // Once schedule at 23:55 -> Light 1 ON
        Schedule once = state.createSchedule("Once Light", SmartHomeManager.LIGHT_1_ID, ScheduleAction.ON,
                23, 55, ScheduleRepeat.ONCE, null, true);
        // Weekday schedule on MONDAY at 00:05 -> AC ON (crosses midnight!)
        Schedule monAc = state.createSchedule("Mon AC ON", SmartHomeManager.AC_ID, ScheduleAction.ON,
                0, 5, ScheduleRepeat.WEEKDAYS, EnumSet.of(DayOfWeek.MONDAY), true);
        // Daily schedule at 01:05 -> AC OFF (AC runs 00:05 -> 01:05 = 1.0 hour = 1.20 kWh)
        Schedule dailyAcOff = state.createSchedule("Daily AC OFF", SmartHomeManager.AC_ID, ScheduleAction.OFF,
                1, 5, ScheduleRepeat.DAILY, null, true);
        // Edit test schedule then delete test schedule
        Schedule editable = state.createSchedule("Temp", SmartHomeManager.FAN_ID, ScheduleAction.ON,
                2, 0, ScheduleRepeat.ONCE, null, true);
        state.editSchedule(editable.getId(), "Edited Fan", SmartHomeManager.FAN_ID, ScheduleAction.ON,
                2, 30, ScheduleRepeat.ONCE, null, true);
        assertTrue("Edited Fan".equals(editable.getName()) && editable.getMinute() == 30, "Schedule edited");
        state.deleteSchedule(editable.getId());
        assertTrue(state.getScheduler().findById(editable.getId()) == null, "Schedule deleted");

        // Advance in 15s ticks across 23:55 to test duplicate prevention
        for (int i = 0; i < 24; i++) { // 6 minutes -> 23:56
            state.tickSimulation(15.0);
        }
        assertTrue(state.isLight1On() && once.isCompleted(), "Once schedule executed once and completed");
        assertTrue(triggerCounts[0] == 1, "No duplicate execution inside 23:55 minute");

        // Advance across midnight to Mon Apr 28, 2025 01:10 AM (74 minutes)
        state.tickSimulation(74 * 60.0);
        assertTrue("Apr 28, 2025".equals(state.getSimulatedDate()), "Midnight rollover to Apr 28, 2025");
        assertTrue(!state.isAcOn(), "AC turned ON at 00:05 and OFF at 01:05");
        assertClose(state.getAcEnergyKwh(), 1.20, 1e-4, "Scheduled AC ON->OFF accumulated exact 1.20 kWh");
        assertTrue(!state.isFanOn(), "Deleted schedule did not run");

        // Advance another 24 hours (Tue Apr 29, 2025): Mon-only AC ON skips, Once skips
        state.tickSimulation(24 * 3600.0);
        assertTrue(!state.isAcOn() && monAc.getLastExecutedDateKey().equals("2025-04-28"),
                "Weekday schedule did not trigger on Tuesday");
        assertTrue(dailyAcOff.getLastExecutedDateKey().equals("2025-04-29"),
                "Daily schedule executed again on Day 2");
    }

    private static void testPersistenceSaveRestoreCorruptionAndReset() throws Exception {
        Path tempDir = Files.createTempDirectory("sh-final-persist-");
        try {
            // Save custom state
            PersistenceManager pm1 = new PersistenceManager(tempDir);
            SmartHomeState s1 = pm1.loadApplicationState();
            s1.setFanOn(true);
            s1.setFanSpeed(4);
            s1.setAcTemperature(20);
            s1.setAcMode(ACMode.COOL);
            s1.setRatePerKwh(13.5);
            s1.setSimulationStepSeconds(60.0);
            s1.tickSimulation(600.0); // +10 sim minutes
            double savedEnergy = s1.getTotalEnergyKwh();
            String savedTime = s1.getSimulatedTime();
            s1.saveNow();

            // Reload cleanly
            PersistenceManager pm2 = new PersistenceManager(tempDir);
            SmartHomeState s2 = pm2.loadApplicationState();
            assertTrue(s2.isFanOn() && s2.getFanSpeed() == 4, "Restored Fan state & speed");
            assertTrue(s2.getAcTemperature() == 20 && s2.getAcMode() == ACMode.COOL, "Restored AC settings");
            assertClose(s2.getRatePerKwh(), 13.5, 1e-6, "Restored tariff");
            assertClose(s2.getSimulationStepSeconds(), 60.0, 1e-6, "Restored simulation speed");
            assertClose(s2.getTotalEnergyKwh(), savedEnergy, 1e-6, "Restored exact energy");
            assertTrue(savedTime.equals(s2.getSimulatedTime()), "Restored simulation clock");

            // Energy-only reset preserves tariff & schedules
            s2.resetEnergySimulation();
            PersistenceManager pm3 = new PersistenceManager(tempDir);
            SmartHomeState s3 = pm3.loadApplicationState();
            assertClose(s3.getTotalEnergyKwh(), 0.0, 1e-6, "Energy reset persisted");
            assertClose(s3.getRatePerKwh(), 13.5, 1e-6, "Tariff preserved after energy reset");

            // Complete reset restores factory defaults
            s3.resetAllToDefaults();
            PersistenceManager pm4 = new PersistenceManager(tempDir);
            SmartHomeState s4 = pm4.loadApplicationState();
            assertClose(s4.getTotalEnergyKwh(), 1.45, 1e-3, "Full reset restores 1.45 kWh");
            assertClose(s4.getRatePerKwh(), 12.0, 1e-6, "Full reset restores ₹12 tariff");

            // Corruption recovery: with healthy .bak backup (holds 13.5 from s2 before reset), restores backup cleanly
            Files.write(pm4.getSettingsFile(), "broken=\\uGGGG".getBytes(StandardCharsets.UTF_8));
            PersistenceManager pm5 = new PersistenceManager(tempDir);
            SmartHomeState recoveredFromBak = pm5.loadApplicationState();
            assertTrue(!pm5.getRecoveryWarnings().isEmpty(), "Corruption warning recorded on malformed primary file");
            assertClose(recoveredFromBak.getRatePerKwh(), 13.5, 1e-6, "Recovered safely from .bak backup");

            // Corruption recovery without valid .bak backup: falls back to safe factory defaults (₹12.00)
            Files.deleteIfExists(tempDir.resolve(PersistenceManager.SETTINGS_FILE + ".bak"));
            PersistenceManager pm6 = new PersistenceManager(tempDir);
            SmartHomeState recoveredDefault = pm6.loadApplicationState();
            assertTrue(!pm6.getRecoveryWarnings().isEmpty(), "Corruption warning recorded without backup");
            assertClose(recoveredDefault.getRatePerKwh(), 12.0, 1e-6, "Recovered safely to valid defaults without backup");
        } finally {
            deleteDirQuiet(tempDir);
        }
    }
}
