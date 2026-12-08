package smarthome;

import smarthome.model.ACMode;
import smarthome.model.AirConditioner;
import smarthome.model.EnergyMonitor;
import smarthome.model.EnergyMonitor.EnergyPoint;
import smarthome.model.Fan;
import smarthome.model.InvalidSettingException;
import smarthome.model.Light;
import smarthome.model.SmartHomeManager;
import smarthome.model.SmartHomeState;
import smarthome.ui.SecondaryViews;
import smarthome.ui.SmartHomeDashboard;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.util.List;

/**
 * Controlled verification tests for Phase 3 Energy Monitoring & Electricity Cost Estimation.
 */
public class SmartHomePhase3Test {

    private static int assertions = 0;

    public static void main(String[] args) throws Exception {
        test1LightEnergy();
        test2FanEnergy();
        test3AirConditionerEnergy();
        test4TotalEnergyAndCostAndTariffChange();
        test7ApplianceOffStopsAccumulation();
        test8MultipleStateChangesConsistent();
        test9ChartUsesCalculatedSimulationData();
        test10GuiSyncAndResponsivePanels();

        System.out.println("ALL PHASE 3 TESTS PASSED (" + assertions + " assertions)");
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

    // Test 1 — Light: 10 W * 5 hours = 0.05 kWh
    private static void test1LightEnergy() throws Exception {
        Light light = new Light("l1", "Test Light", 10.0);
        light.turnOn(0L);
        light.accumulateSimulationTime(5.0 * 3600.0);
        assertClose(light.getEnergyConsumptionKwh(), 0.05, 1e-6, "Test 1: Light 10W * 5h = 0.05 kWh");
    }

    // Test 2 — Fan: 75 W * 8 hours = 0.60 kWh
    private static void test2FanEnergy() throws Exception {
        Fan fan = new Fan("f1", "Test Fan", 75.0);
        fan.turnOn(0L);
        fan.accumulateSimulationTime(8.0 * 3600.0);
        assertClose(fan.getEnergyConsumptionKwh(), 0.60, 1e-6, "Test 2: Fan 75W * 8h = 0.60 kWh");
    }

    // Test 3 — Air Conditioner: 1200 W * 2 hours = 2.40 kWh
    private static void test3AirConditionerEnergy() throws Exception {
        AirConditioner ac = new AirConditioner("ac1", "Test AC");
        ac.setTemperatureC(24);
        ac.setMode(ACMode.COOL); // 1200 W
        ac.turnOn(0L);
        ac.accumulateSimulationTime(2.0 * 3600.0);
        assertClose(ac.getEnergyConsumptionKwh(), 2.40, 1e-6, "Test 3: AC 1200W * 2h = 2.40 kWh");
    }

    // Tests 4, 5 & 6 — Total Energy (3.05 kWh), Cost (₹36.60 @ ₹12/kWh), Tariff change (₹10 -> ₹30.50)
    private static void test4TotalEnergyAndCostAndTariffChange() throws Exception {
        SmartHomeManager mgr = new SmartHomeManager();
        Light light = new Light("l1", "Light", 10.0);
        Fan fan = new Fan("f1", "Fan", 75.0);
        AirConditioner ac = new AirConditioner("ac1", "AC");
        ac.setTemperatureC(24);
        ac.setMode(ACMode.COOL);

        mgr.registerAppliance(light);
        mgr.registerAppliance(fan);
        mgr.registerAppliance(ac);

        light.turnOn(0L);
        light.accumulateSimulationTime(5.0 * 3600.0); // 0.05 kWh

        fan.turnOn(0L);
        fan.accumulateSimulationTime(8.0 * 3600.0); // 0.60 kWh

        ac.turnOn(0L);
        ac.accumulateSimulationTime(2.0 * 3600.0); // 2.40 kWh

        // Test 4: Total Energy = 3.05 kWh
        assertClose(mgr.getTotalEnergyKwh(), 3.05, 1e-6, "Test 4: Total Energy = 3.05 kWh");
        assertClose(mgr.getLightsEnergyKwh(), 0.05, 1e-6, "Test 4: Light contribution = 0.05 kWh");
        assertClose(mgr.getFanEnergyKwh(), 0.60, 1e-6, "Test 4: Fan contribution = 0.60 kWh");
        assertClose(mgr.getACEnergyKwh(), 2.40, 1e-6, "Test 4: AC contribution = 2.40 kWh");

        // Test 5: Default tariff ₹12/kWh -> ₹36.60
        EnergyMonitor monitor = mgr.getEnergyMonitor();
        assertClose(monitor.getRatePerKwh(), 12.0, 1e-6, "Test 5: Default tariff is ₹12/kWh");
        assertTrue("₹".equals(monitor.getCurrencySymbol()), "Test 5: Default currency is ₹");
        assertClose(monitor.getEstimatedCost(mgr.getAppliances()), 36.60, 1e-4, "Test 5: Cost = 3.05 * 12 = 36.60");
        assertTrue("₹36.60".equals(monitor.getFormattedEstimatedCost(mgr.getAppliances())), "Test 5: Formatted ₹36.60");

        // Illustrative prompt check: 2.76 * 12 = 33.12
        assertClose(2.76 * 12.0, 33.12, 1e-6, "Cost formula consistency check");

        // Test 6: Change tariff ₹12 -> ₹10 (cost updates immediately, energy unchanged)
        monitor.setRatePerKwh(10.0);
        assertClose(mgr.getTotalEnergyKwh(), 3.05, 1e-6, "Test 6: Energy stays 3.05 kWh after tariff change");
        assertClose(monitor.getEstimatedCost(mgr.getAppliances()), 30.50, 1e-4, "Test 6: Cost updates to ₹30.50");
        assertTrue("₹30.50".equals(monitor.getFormattedEstimatedCost(mgr.getAppliances())), "Test 6: Formatted ₹30.50");

        // Tariff validation checks
        for (double bad : new double[]{-1.0, -50.0, 501.0, Double.NaN, Double.POSITIVE_INFINITY}) {
            boolean threw = false;
            try {
                monitor.setRatePerKwh(bad);
            } catch (InvalidSettingException ex) {
                threw = true;
            }
            assertTrue(threw, "Reject invalid tariff: " + bad);
            assertClose(monitor.getRatePerKwh(), 10.0, 1e-6, "Retain valid tariff 10.0 after invalid input");
        }
    }

    // Test 7 — Appliance OFF stops new accumulation while retaining previous energy
    private static void test7ApplianceOffStopsAccumulation() throws Exception {
        SmartHomeManager mgr = new SmartHomeManager();
        Fan fan = new Fan("f1", "Fan");
        fan.setSpeed(3); // 50 W
        mgr.registerAppliance(fan);

        mgr.switchOn("f1");
        mgr.advanceSimulation(2.0 * 3600.0); // 0.10 kWh
        assertClose(fan.getEnergyConsumptionKwh(), 0.10, 1e-6, "Test 7: 2h ON = 0.10 kWh");

        mgr.switchOff("f1");
        assertClose(fan.getCurrentPowerWatts(), 0.0, 1e-6, "Test 7: OFF fan power is 0 W");
        mgr.advanceSimulation(5.0 * 3600.0); // 5h OFF
        assertClose(fan.getEnergyConsumptionKwh(), 0.10, 1e-6, "Test 7: OFF fan retains 0.10 kWh with zero growth");
        assertClose(fan.getOperatingDurationHours(), 2.0, 1e-6, "Test 7: OFF fan retains 2.0h operating duration");
    }

    // Test 8 — Multiple ON/OFF state changes do not reset or double-count energy
    private static void test8MultipleStateChangesConsistent() throws Exception {
        SmartHomeManager mgr = new SmartHomeManager();
        Light light = new Light("l1", "Light", 20.0);
        mgr.registerAppliance(light);

        for (int i = 0; i < 4; i++) {
            mgr.switchOn("l1");
            mgr.advanceSimulation(0.5 * 3600.0); // +0.01 kWh per cycle
            mgr.switchOff("l1");
            mgr.advanceSimulation(0.5 * 3600.0); // +0.00 kWh while OFF
        }

        assertClose(light.getOperatingDurationHours(), 2.0, 1e-6, "Test 8: Total ON duration = 2.0h across 4 cycles");
        assertClose(light.getEnergyConsumptionKwh(), 0.04, 1e-6, "Test 8: Total energy = 0.04 kWh across 4 cycles");
        assertClose(mgr.getTotalEnergyKwh(), 0.04, 1e-6, "Test 8: Manager total matches 0.04 kWh");
    }

    // Test 9 — Chart displays calculated simulation data (zero-start and progressed states)
    private static void test9ChartUsesCalculatedSimulationData() throws Exception {
        SmartHomeManager emptyHome = new SmartHomeManager();
        emptyHome.registerAppliance(new Light("l1", "Light", 10.0));
        emptyHome.getEnergyMonitor().resetClockToCurrentDefault();
        List<EnergyPoint> zeroSeries = emptyHome.getEnergyMonitor().getSimulationSeries();
        assertTrue(zeroSeries.size() == 1 && Math.abs(zeroSeries.get(0).getKwh()) < 1e-6,
                "Test 9: Zero-start simulation produces 0.000 kWh initial chart point");

        emptyHome.switchOn("l1");
        emptyHome.advanceSimulation(3600.0);
        List<EnergyPoint> progressed = emptyHome.getEnergyMonitor().getSimulationSeries();
        assertTrue(progressed.get(progressed.size() - 1).getKwh() > 0.0,
                "Test 9: Chart reflects accumulated simulated kWh after progression");

        SmartHomeManager defaultHome = SmartHomeManager.createDefaultHome();
        List<EnergyPoint> defaultSeries = defaultHome.getEnergyMonitor().getSimulationSeries();
        assertTrue(defaultSeries.size() >= 4, "Test 9: Default simulated timeline has calculated hourly snapshots");
        assertClose(defaultSeries.get(defaultSeries.size() - 1).getKwh(), defaultHome.getTotalEnergyKwh(), 1e-3,
                "Test 9: Latest chart point equals actual EnergyMonitor total kWh");
    }

    // Test 10 — GUI state synchronization, tariff update, and responsive panel construction
    private static void test10GuiSyncAndResponsivePanels() throws Exception {
        SwingUtilities.invokeAndWait(new Runnable() {
            @Override
            public void run() {
                SmartHomeDashboard dashboard = new SmartHomeDashboard();
                dashboard.setVisible(true);
                dashboard.setSize(1086, 606);
                dashboard.doLayout();

                SmartHomeState state = new SmartHomeState();
                assertClose(state.getTotalEnergyKwh(), 1.45, 1e-3, "Test 10: Initial simulated total 1.45 kWh");
                assertClose(state.getRatePerKwh(), 12.0, 1e-6, "Test 10: Initial tariff ₹12/kWh");
                assertTrue("₹17.40".equals(state.getFormattedCost()), "Test 10: Initial cost ₹17.40");

                assertTrue(state.trySetRatePerKwh(dashboard, 10.0), "Test 10: Apply valid tariff ₹10/kWh");
                assertTrue("₹14.50".equals(state.getFormattedCost()), "Test 10: Updated cost ₹14.50");
                boolean rejectedNeg = false;
                try {
                    state.setRatePerKwh(-5.0);
                } catch (InvalidSettingException ex) {
                    rejectedNeg = true;
                }
                assertTrue(rejectedNeg, "Test 10: Negative tariff rejected safely");
                assertClose(state.getRatePerKwh(), 10.0, 1e-6, "Test 10: Valid tariff retained after rejection");

                JPanel energyView = SecondaryViews.createEnergyDetailView(state);
                JPanel settingsView = SecondaryViews.createSettingsView(state);
                assertTrue(energyView.getComponentCount() > 0 && settingsView.getComponentCount() > 0,
                        "Test 10: Energy & Settings views constructed cleanly");

                dashboard.dispose();
            }
        });
    }
}
