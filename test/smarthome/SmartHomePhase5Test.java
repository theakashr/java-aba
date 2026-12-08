package smarthome;

import smarthome.model.ACMode;
import smarthome.model.AirConditioner;
import smarthome.model.Fan;
import smarthome.model.Light;
import smarthome.model.PersistenceManager;
import smarthome.model.Schedule;
import smarthome.model.ScheduleAction;
import smarthome.model.ScheduleRepeat;
import smarthome.model.SmartHomeManager;
import smarthome.model.SmartHomeState;
import smarthome.ui.SecondaryViews;
import smarthome.ui.SmartHomeDashboard;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.stream.Stream;

/**
 * Automated verification suite for Phase 5 Persistent Data Storage and Application Recovery.
 * Covers Tests 1 through 15 using isolated temporary storage directories.
 */
public class SmartHomePhase5Test {

    private static int assertions = 0;

    public static void main(String[] args) throws Exception {
        test1StorageInitializationAndPath();
        test2And3And4AppliancesFanAndAcPersistence();
        test5And6TariffAndSimulationSpeedPersistence();
        test7And8And9SchedulePersistenceStatusAndNoDuplicateRun();
        test10EnergyHistoryPersistenceWithoutShutdownDrift();
        test11EnergyResetAndCompleteResetPersistence();
        test12CorruptedAndInvalidFileRecovery();
        test13MissingFilesFallbackToDefaults();
        test14AutomaticSavingOnStateChanges();
        test15DashboardStartupRestoration();

        System.out.println("ALL PHASE 5 PERSISTENCE TESTS PASSED (" + assertions + " assertions)");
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

    private static Path newTempDir(String prefix) throws IOException {
        return Files.createTempDirectory(prefix);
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

    // Test 1 — Storage directory & file creation
    private static void test1StorageInitializationAndPath() throws Exception {
        Path defaultPath = PersistenceManager.resolveDefaultStorageDirectory();
        assertTrue(defaultPath.toString().contains("SmartHomeSimulator"),
                "Test 1: Default storage path uses SmartHomeSimulator directory");
        assertTrue(!defaultPath.toAbsolutePath().toString().contains("\\src"),
                "Test 1: Default storage path is outside src");

        Path temp = newTempDir("sh-t1-");
        try {
            PersistenceManager pm = new PersistenceManager(temp.resolve("nested"));
            assertTrue(pm.isStorageAvailable() && Files.isDirectory(pm.getStorageDirectory()),
                    "Test 1: Storage directory created automatically");
            pm.loadApplicationState();
            assertTrue(Files.exists(pm.getSettingsFile()), "Test 1: settings.properties created");
            assertTrue(Files.exists(pm.getAppliancesFile()), "Test 1: appliances.properties created");
            assertTrue(Files.exists(pm.getSchedulesFile()), "Test 1: schedules.properties created");
            assertTrue(Files.exists(pm.getEnergyHistoryFile()), "Test 1: energy-history.properties created");
        } finally {
            deleteDirQuiet(temp);
        }
    }

    // Tests 2, 3 & 4 — Appliance, Fan speed, and AC settings persistence
    private static void test2And3And4AppliancesFanAndAcPersistence() throws Exception {
        Path temp = newTempDir("sh-t234-");
        try {
            PersistenceManager pm1 = new PersistenceManager(temp);
            SmartHomeState s1 = pm1.loadApplicationState();
            s1.setLight1On(false);
            s1.setLight2On(true);
            s1.setFanOn(true);
            s1.setFanSpeed(5); // 80 W
            s1.setAcTemperature(19);
            s1.setAcMode(ACMode.HEAT);
            s1.setAcOn(false);
            s1.saveNow();

            PersistenceManager pm2 = new PersistenceManager(temp);
            SmartHomeState s2 = pm2.loadApplicationState();
            assertTrue(s2.getManager().getAppliances().size() == 4, "Test 2: No duplicate appliances on reload");
            assertTrue(!s2.isLight1On() && s2.isLight2On(), "Test 2: Light states restored");
            assertTrue(s2.isFanOn() && s2.getFanSpeed() == 5 && s2.getFanSummaryPowerWatts() == 80,
                    "Test 3: Fan ON + speed 5 (80 W) restored");
            assertTrue(!s2.isAcOn() && s2.getAcTemperature() == 19 && s2.getAcMode() == ACMode.HEAT,
                    "Test 4: AC OFF + 19C + HEAT restored");
        } finally {
            deleteDirQuiet(temp);
        }
    }

    // Tests 5 & 6 — Tariff, currency, and simulation speed persistence
    private static void test5And6TariffAndSimulationSpeedPersistence() throws Exception {
        Path temp = newTempDir("sh-t56-");
        try {
            PersistenceManager pm1 = new PersistenceManager(temp);
            SmartHomeState s1 = pm1.loadApplicationState();
            s1.setRatePerKwh(14.50);
            s1.setCurrencySymbol("₹");
            s1.setSimulationStepSeconds(60.0);
            s1.setSimulationActive(false);
            s1.setLiveClockEnabled(true);
            s1.saveNow();

            PersistenceManager pm2 = new PersistenceManager(temp);
            SmartHomeState s2 = pm2.loadApplicationState();
            assertClose(s2.getRatePerKwh(), 14.50, 1e-6, "Test 5: Tariff ₹14.50 restored");
            assertTrue("₹".equals(s2.getCurrencySymbol()), "Test 5: Currency ₹ restored");
            assertClose(s2.getSimulationStepSeconds(), 60.0, 1e-6, "Test 6: Simulation speed 60s/tick restored");
            assertTrue(!s2.isSimulationActive() && s2.isLiveClockEnabled(), "Test 6: Simulation flags restored");
        } finally {
            deleteDirQuiet(temp);
        }
    }

    // Tests 7, 8 & 9 — Schedule persistence, statuses, and duplicate execution prevention across restarts
    private static void test7And8And9SchedulePersistenceStatusAndNoDuplicateRun() throws Exception {
        Path temp = newTempDir("sh-t789-");
        try {
            PersistenceManager pm1 = new PersistenceManager(temp);
            SmartHomeState s1 = pm1.loadApplicationState();
            // Clear defaults and create custom ONCE, DAILY, and WEEKDAYS schedules
            for (Schedule sc : s1.getSchedules()) {
                s1.deleteSchedule(sc.getId());
            }
            Schedule onceDone = s1.createSchedule("Morning Once", SmartHomeManager.LIGHT_1_ID,
                    ScheduleAction.OFF, 10, 25, ScheduleRepeat.ONCE, null, true);
            Schedule dailyExec = s1.createSchedule("Daily Fan", SmartHomeManager.FAN_ID,
                    ScheduleAction.ON, 10, 26, ScheduleRepeat.DAILY, null, true);
            Schedule weekdayDisabled = s1.createSchedule("Weekday AC", SmartHomeManager.AC_ID,
                    ScheduleAction.OFF, 18, 0, ScheduleRepeat.WEEKDAYS,
                    EnumSet.of(DayOfWeek.MONDAY, DayOfWeek.FRIDAY), false);

            // Advance 10:24 -> 10:27 AM so onceDone and dailyExec execute on Apr 27, 2025
            s1.tickSimulation(3 * 60.0);
            assertTrue(onceDone.isCompleted() && !s1.isLight1On(), "Test 8: Once schedule completed");
            assertTrue(s1.isFanOn() && "2025-04-27".equals(dailyExec.getLastExecutedDateKey()),
                    "Test 8: Daily schedule recorded execution date");

            // Reset Light 1 and Fan manually before reload to verify neither re-triggers on restart
            s1.setLight1On(true);
            s1.setFanOn(false);
            s1.saveNow();

            // Reload in fresh session
            PersistenceManager pm2 = new PersistenceManager(temp);
            SmartHomeState s2 = pm2.loadApplicationState();
            assertTrue(s2.getSchedules().size() == 3, "Test 7: All 3 schedules restored without duplicates");

            Schedule rOnce = s2.getScheduler().findById(onceDone.getId());
            Schedule rDaily = s2.getScheduler().findById(dailyExec.getId());
            Schedule rWeek = s2.getScheduler().findById(weekdayDisabled.getId());
            assertTrue(rOnce != null && rOnce.isCompleted(), "Test 8: Completed ONCE status restored");
            assertTrue(rDaily != null && "2025-04-27".equals(rDaily.getLastExecutedDateKey()),
                    "Test 8: Daily execution date restored");
            assertTrue(rWeek != null && !rWeek.isEnabled()
                    && rWeek.getWeekdays().containsAll(EnumSet.of(DayOfWeek.MONDAY, DayOfWeek.FRIDAY)),
                    "Test 8: Disabled weekday schedule and selected days restored");

            // Advance within same day -> must NOT re-execute rOnce or rDaily!
            s2.tickSimulation(5 * 60.0);
            assertTrue(s2.isLight1On() && !s2.isFanOn(),
                    "Test 9: Restored executed schedules do not re-trigger on same day after restart");

            // Advance 24 hours across midnight -> Daily executes on Apr 28, Once STILL stays completed!
            s2.tickSimulation(24 * 3600.0);
            assertTrue(s2.isFanOn(), "Test 9: Daily schedule runs on next simulated day");
            assertTrue(s2.isLight1On(), "Test 9: Completed ONCE schedule never re-runs");
        } finally {
            deleteDirQuiet(temp);
        }
    }

    // Test 10 — Energy history persistence without shutdown time drift
    private static void test10EnergyHistoryPersistenceWithoutShutdownDrift() throws Exception {
        Path temp = newTempDir("sh-t10-");
        try {
            PersistenceManager pm1 = new PersistenceManager(temp);
            SmartHomeState s1 = pm1.loadApplicationState();
            s1.tickSimulation(3600.0); // Advance 1 simulated hour
            double expectedTotal = s1.getTotalEnergyKwh();
            double expectedLight = s1.getLightsEnergyKwh();
            double expectedAc = s1.getAcEnergyKwh();
            int expectedSeriesCount = s1.getHourlyEnergy().size();
            String expectedSimTime = s1.getSimulatedTime();
            s1.saveNow();

            Thread.sleep(50); // Simulate closed gap — must NOT accumulate energy!

            PersistenceManager pm2 = new PersistenceManager(temp);
            SmartHomeState s2 = pm2.loadApplicationState();
            assertClose(s2.getTotalEnergyKwh(), expectedTotal, 1e-6, "Test 10: Total kWh preserved");
            assertClose(s2.getLightsEnergyKwh(), expectedLight, 1e-6, "Test 10: Light kWh preserved");
            assertClose(s2.getAcEnergyKwh(), expectedAc, 1e-6, "Test 10: AC kWh preserved");
            assertTrue(s2.getHourlyEnergy().size() == expectedSeriesCount, "Test 10: Chart series restored");
            assertTrue(expectedSimTime.equals(s2.getSimulatedTime()), "Test 10: Simulation clock preserved");
        } finally {
            deleteDirQuiet(temp);
        }
    }

    // Test 11 — Energy reset vs Complete reset persistence
    private static void test11EnergyResetAndCompleteResetPersistence() throws Exception {
        Path temp = newTempDir("sh-t11-");
        try {
            PersistenceManager pm1 = new PersistenceManager(temp);
            SmartHomeState s1 = pm1.loadApplicationState();
            s1.setRatePerKwh(15.0);
            s1.createSchedule("Keep Me", SmartHomeManager.FAN_ID, ScheduleAction.ON, 14, 0, ScheduleRepeat.DAILY, null, true);

            // Reset energy only
            s1.resetEnergySimulation();
            PersistenceManager pm2 = new PersistenceManager(temp);
            SmartHomeState s2 = pm2.loadApplicationState();
            assertClose(s2.getTotalEnergyKwh(), 0.0, 1e-6, "Test 11: Energy reset persists as 0.0 kWh");
            assertClose(s2.getRatePerKwh(), 15.0, 1e-6, "Test 11: Tariff preserved after energy-only reset");
            assertTrue(s2.getSchedules().size() == 3, "Test 11: Schedules preserved after energy-only reset");

            // Complete factory reset
            s2.resetAllToDefaults();
            PersistenceManager pm3 = new PersistenceManager(temp);
            SmartHomeState s3 = pm3.loadApplicationState();
            assertClose(s3.getTotalEnergyKwh(), 1.45, 1e-3, "Test 11: Complete reset restores 1.45 kWh baseline");
            assertClose(s3.getRatePerKwh(), 12.0, 1e-6, "Test 11: Complete reset restores default ₹12 tariff");
            assertTrue(s3.getSchedules().size() == 2, "Test 11: Complete reset restores default 2 schedules");
        } finally {
            deleteDirQuiet(temp);
        }
    }

    // Test 12 — Corrupted files & invalid values recover safely without deleting corrupted data
    private static void test12CorruptedAndInvalidFileRecovery() throws Exception {
        Path temp = newTempDir("sh-t12-");
        try {
            PersistenceManager pm1 = new PersistenceManager(temp);
            SmartHomeState s1 = pm1.loadApplicationState();
            s1.setFanSpeed(4);
            s1.saveNow();

            // Corrupt settings.properties with malformed unicode escape (causes Properties.load IllegalArgumentException)
            Files.write(pm1.getSettingsFile(), "corrupt=\\uZZZZ\nbad_data".getBytes(StandardCharsets.UTF_8));
            // Inject invalid values into appliances.properties and schedules.properties
            String appText = new String(Files.readAllBytes(pm1.getAppliancesFile()), StandardCharsets.UTF_8)
                    .replace("appliance.fan-1.fanSpeed=4", "appliance.fan-1.fanSpeed=99")
                    .replace("appliance.ac-1.acTemperature=24", "appliance.ac-1.acTemperature=99");
            Files.write(pm1.getAppliancesFile(), appText.getBytes(StandardCharsets.UTF_8));
            Files.write(pm1.getSchedulesFile(),
                    ("schedule.ids=sch-bad,sch-good\n"
                            + "schedule.sch-bad.name=\nschedule.sch-bad.hour24=99\n"
                            + "schedule.sch-good.name=Valid Morning\nschedule.sch-good.applianceId=light-1\n"
                            + "schedule.sch-good.action=ON\nschedule.sch-good.hour24=7\n"
                            + "schedule.sch-good.minute=15\nschedule.sch-good.repeat=DAILY\n"
                            + "schedule.sch-good.enabled=true\n").getBytes(StandardCharsets.UTF_8));

            PersistenceManager pm2 = new PersistenceManager(temp);
            SmartHomeState recovered = pm2.loadApplicationState();
            assertTrue(Files.exists(pm2.getSettingsFile()), "Test 12: Corrupted settings file preserved on disk");
            assertTrue(!pm2.getRecoveryWarnings().isEmpty(), "Test 12: Recovery warnings recorded");
            assertTrue(recovered.getFanSpeed() >= 1 && recovered.getFanSpeed() <= 5,
                    "Test 12: Invalid fan speed recovered cleanly");
            assertTrue(recovered.getAcTemperature() >= 16 && recovered.getAcTemperature() <= 30,
                    "Test 12: Invalid AC temp recovered cleanly");
            assertTrue(recovered.getSchedules().size() == 1
                    && "Valid Morning".equals(recovered.getSchedules().get(0).getName()),
                    "Test 12: Valid sibling schedule recovered while invalid schedule skipped");
        } finally {
            deleteDirQuiet(temp);
        }
    }

    // Test 13 — Missing files fall back to defaults cleanly
    private static void test13MissingFilesFallbackToDefaults() throws Exception {
        Path temp = newTempDir("sh-t13-");
        try {
            PersistenceManager pm1 = new PersistenceManager(temp);
            SmartHomeState s1 = pm1.loadApplicationState();
            s1.saveNow();

            Files.deleteIfExists(pm1.getSettingsFile());
            Files.deleteIfExists(pm1.getSchedulesFile());

            PersistenceManager pm2 = new PersistenceManager(temp);
            SmartHomeState s2 = pm2.loadApplicationState();
            assertClose(s2.getRatePerKwh(), 12.0, 1e-6, "Test 13: Missing settings restores default ₹12 tariff");
            assertTrue(s2.getSchedules().size() == 2, "Test 13: Missing schedules restores 2 default schedules");
        } finally {
            deleteDirQuiet(temp);
        }
    }

    // Test 14 — Automatic saving on state/settings/schedule changes
    private static void test14AutomaticSavingOnStateChanges() throws Exception {
        Path temp = newTempDir("sh-t14-");
        try {
            PersistenceManager pm1 = new PersistenceManager(temp);
            SmartHomeState s1 = pm1.loadApplicationState();
            // Do NOT call saveNow() manually — rely strictly on automatic saving!
            s1.setFanOn(true);
            s1.setFanSpeed(2);
            s1.setAcTemperature(20);
            s1.setRatePerKwh(11.25);
            s1.setCurrencySymbol("€");
            s1.setSimulationStepSeconds(300.0);
            s1.createSchedule("AutoSaved", SmartHomeManager.AC_ID, ScheduleAction.OFF, 23, 0, ScheduleRepeat.DAILY, null, true);

            PersistenceManager pm2 = new PersistenceManager(temp);
            SmartHomeState s2 = pm2.loadApplicationState();
            assertTrue(s2.isFanOn() && s2.getFanSpeed() == 2, "Test 14: Auto-saved Fan ON & speed 2");
            assertTrue(s2.getAcTemperature() == 20, "Test 14: Auto-saved AC temp 20C");
            assertClose(s2.getRatePerKwh(), 11.25, 1e-6, "Test 14: Auto-saved tariff 11.25");
            assertTrue("€".equals(s2.getCurrencySymbol()), "Test 14: Auto-saved currency €");
            assertClose(s2.getSimulationStepSeconds(), 300.0, 1e-6, "Test 14: Auto-saved speed 300s");
            assertTrue(s2.getSchedules().size() == 3, "Test 14: Auto-saved newly created schedule");
        } finally {
            deleteDirQuiet(temp);
        }
    }

    // Test 15 — Startup restoration directly into SmartHomeDashboard on EDT
    private static void test15DashboardStartupRestoration() throws Exception {
        final Path temp = newTempDir("sh-t15-");
        try {
            PersistenceManager pm1 = new PersistenceManager(temp);
            SmartHomeState s1 = pm1.loadApplicationState();
            s1.setFanOn(true);
            s1.setFanSpeed(4);
            s1.setAcTemperature(26);
            s1.setAcMode(ACMode.AUTO);
            s1.setRatePerKwh(9.5);
            s1.saveNow();

            SwingUtilities.invokeAndWait(new Runnable() {
                @Override
                public void run() {
                    PersistenceManager pm2 = new PersistenceManager(temp);
                    SmartHomeState restored = pm2.loadApplicationState();
                    SmartHomeDashboard dashboard = new SmartHomeDashboard(restored);
                    dashboard.setVisible(false);

                    assertTrue(restored.isFanOn() && restored.getFanSpeed() == 4, "Test 15: Restored fan state in dashboard");
                    assertTrue(restored.getAcTemperature() == 26 && restored.getAcMode() == ACMode.AUTO,
                            "Test 15: Restored AC state in dashboard");
                    assertClose(restored.getRatePerKwh(), 9.5, 1e-6, "Test 15: Restored tariff in dashboard");

                    JPanel settingsView = SecondaryViews.createSettingsView(restored);
                    JPanel energyView = SecondaryViews.createEnergyDetailView(restored);
                    assertTrue(settingsView.getComponentCount() > 0 && energyView.getComponentCount() > 0,
                            "Test 15: Restored secondary views build cleanly");
                    dashboard.dispose();
                }
            });
        } finally {
            deleteDirQuiet(temp);
        }
    }
}
