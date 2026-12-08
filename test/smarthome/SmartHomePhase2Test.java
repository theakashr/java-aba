package smarthome;

import smarthome.model.ACMode;
import smarthome.model.AirConditioner;
import smarthome.model.Appliance;
import smarthome.model.ApplianceState;
import smarthome.model.EnergyMonitor;
import smarthome.model.Fan;
import smarthome.model.InvalidSettingException;
import smarthome.model.Light;
import smarthome.model.SmartHomeManager;
import smarthome.model.SmartHomeState;
import smarthome.model.SmartHomeState.NavSection;
import smarthome.ui.SecondaryViews;
import smarthome.ui.SmartHomeDashboard;

import javax.swing.SwingUtilities;
import java.util.List;

/**
 * Automated verification suite for Phase 2 OOP logic, EnergyMonitor math,
 * validation exceptions, SmartHomeManager polymorphism, and Swing UI integration.
 */
public class SmartHomePhase2Test {

    private static int passed = 0;

    public static void main(String[] args) throws Exception {
        testLightLogic();
        testFanLogicAndValidation();
        testACLogicAndValidation();
        testManagerAndPolymorphism();
        testEnergyCalculationsAndPersistence();
        testDashboardUISync();

        System.out.println("ALL PHASE 2 TESTS PASSED (" + passed + " assertions)");
        System.exit(0);
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError("FAILED: " + msg);
        }
        passed++;
    }

    private static void assertClose(double actual, double expected, double eps, String msg) {
        if (Math.abs(actual - expected) > eps) {
            throw new AssertionError("FAILED: " + msg + " | expected=" + expected + ", actual=" + actual);
        }
        passed++;
    }

    private static void testLightLogic() throws Exception {
        Light light = new Light("l-test", "Desk Light", 15.0);
        assertTrue(!light.isOn() && light.getState() == ApplianceState.OFF, "Light starts OFF");
        assertClose(light.getCurrentPowerWatts(), 0.0, 1e-6, "OFF light draws 0 W");

        light.turnOn(0L);
        assertTrue(light.isOn() && light.getState() == ApplianceState.ON, "Light turns ON");
        assertClose(light.getCurrentPowerWatts(), 15.0, 1e-6, "ON light draws rated 15 W");

        // 2 hours at 15 W = 0.030 kWh
        light.accumulateSimulationTime(2.0 * 3600.0);
        assertClose(light.getOperatingDurationHours(), 2.0, 1e-6, "Light operating duration 2h");
        assertClose(light.getEnergyConsumptionKwh(), 0.030, 1e-6, "Light energy 0.030 kWh");

        light.turnOff(7200L);
        assertTrue(!light.isOn(), "Light turns OFF");
        assertClose(light.getCurrentPowerWatts(), 0.0, 1e-6, "OFF light draws 0 W");
        light.accumulateSimulationTime(3.0 * 3600.0);
        assertClose(light.getEnergyConsumptionKwh(), 0.030, 1e-6, "OFF light accumulates zero extra energy");
    }

    private static void testFanLogicAndValidation() throws Exception {
        Fan fan = new Fan("f-test", "Ceiling Fan");
        assertTrue(!fan.isOn(), "Fan starts OFF");
        assertTrue(fan.getSpeed() == 3, "Fan default speed is 3");
        assertClose(fan.getCurrentPowerWatts(), 0.0, 1e-6, "OFF fan consumes 0 W");

        // Valid speeds 1..5
        for (int s = 1; s <= 5; s++) {
            fan.setSpeed(s);
            assertTrue(fan.getSpeed() == s, "Fan accepts valid speed " + s);
        }

        // Invalid speeds rejected cleanly while retaining previous valid speed (5)
        for (int invalid : new int[]{0, -2, 6, 99}) {
            boolean threw = false;
            try {
                fan.setSpeed(invalid);
            } catch (InvalidSettingException ex) {
                threw = true;
            }
            assertTrue(threw, "Fan rejects invalid speed " + invalid);
            assertTrue(fan.getSpeed() == 5, "Fan retains valid speed 5 after invalid speed " + invalid);
        }

        fan.setSpeed(3); // 50 W
        fan.turnOn(0L);
        assertTrue(fan.isOn(), "Fan turns ON");
        assertClose(fan.getCurrentPowerWatts(), 50.0, 1e-6, "ON fan at speed 3 draws 50 W");
        fan.accumulateSimulationTime(3600.0); // 1 hour
        assertClose(fan.getEnergyConsumptionKwh(), 0.050, 1e-6, "Fan 50W * 1h / 1000 = 0.050 kWh");

        fan.turnOff(3600L);
        assertClose(fan.getCurrentPowerWatts(), 0.0, 1e-6, "OFF fan drops back to 0 W");
    }

    private static void testACLogicAndValidation() throws Exception {
        AirConditioner ac = new AirConditioner("ac-test", "Bedroom AC");
        assertTrue(!ac.isOn(), "AC starts OFF");
        assertTrue(ac.getTemperatureC() == 24 && ac.getMode() == ACMode.COOL, "AC defaults 24C COOL");

        ac.setTemperatureC(16);
        assertTrue(ac.getTemperatureC() == 16, "AC accepts min temp 16C");
        ac.setTemperatureC(30);
        assertTrue(ac.getTemperatureC() == 30, "AC accepts max temp 30C");
        ac.setTemperatureC(24);

        for (int invalidTemp : new int[]{10, 15, 31, 45}) {
            boolean threw = false;
            try {
                ac.setTemperatureC(invalidTemp);
            } catch (InvalidSettingException ex) {
                threw = true;
            }
            assertTrue(threw, "AC rejects invalid temperature " + invalidTemp);
            assertTrue(ac.getTemperatureC() == 24, "AC retains valid 24C after error");
        }

        for (ACMode m : ACMode.values()) {
            ac.setMode(m);
            assertTrue(ac.getMode() == m, "AC supports mode " + m);
        }

        ac.setMode(ACMode.COOL);
        ac.setTemperatureC(24); // 1200 W
        ac.turnOn(0L);
        assertClose(ac.getCurrentPowerWatts(), 1200.0, 1e-6, "AC 24C COOL draws 1200 W");
        ac.accumulateSimulationTime(0.5 * 3600.0); // 30 mins
        assertClose(ac.getEnergyConsumptionKwh(), 0.600, 1e-6, "AC 1200W * 0.5h / 1000 = 0.600 kWh");
    }

    private static void testManagerAndPolymorphism() throws Exception {
        SmartHomeManager mgr = new SmartHomeManager();
        Light l1 = new Light("l1", "Light 1", 10.0);
        Fan f1 = new Fan("f1", "Fan 1");
        AirConditioner ac1 = new AirConditioner("ac1", "AC 1");

        mgr.registerAppliance(l1);
        mgr.registerAppliance(f1);
        mgr.registerAppliance(ac1);
        assertTrue(mgr.getAppliances().size() == 3, "Manager holds 3 registered appliances");

        // Reject duplicate registration
        boolean dupThrew = false;
        try {
            mgr.registerAppliance(new Light("l1", "Duplicate", 10.0));
        } catch (InvalidSettingException ex) {
            dupThrew = true;
        }
        assertTrue(dupThrew, "Manager rejects duplicate appliance ID");

        mgr.switchOn("l1");
        mgr.setFanSpeed("f1", 4); // 65 W
        mgr.switchOn("f1");
        mgr.switchOn("ac1"); // 1200 W
        assertClose(mgr.getTotalActivePowerWatts(), 10.0 + 65.0 + 1200.0, 1e-6, "Polymorphic active power sum");

        List<Appliance> list = mgr.getAppliances();
        assertTrue(list.size() == 3 && mgr.findById("f1") == f1, "Find appliance by ID");

        mgr.switchOff("f1");
        assertTrue(mgr.getApplianceState("f1") == ApplianceState.OFF, "Manager tracks OFF state");
        assertClose(mgr.getTotalActivePowerWatts(), 10.0 + 1200.0, 1e-6, "OFF fan excluded from active watts");
    }

    private static void testEnergyCalculationsAndPersistence() throws Exception {
        SmartHomeManager mgr = new SmartHomeManager();
        Light l1 = new Light("l1", "Light 1", 100.0);
        Fan f1 = new Fan("f1", "Fan 1"); // speed 3 = 50 W
        mgr.registerAppliance(l1);
        mgr.registerAppliance(f1);

        // Formula check
        assertClose(EnergyMonitor.calculateEnergyKwh(1200.0, 1.5), 1.80, 1e-6, "Energy formula 1200W*1.5h/1000=1.8");

        mgr.switchOn("l1");
        mgr.advanceSimulation(3600.0); // +1h -> 0.100 kWh
        mgr.switchOff("l1");
        mgr.advanceSimulation(3600.0); // OFF -> stays 0.100 kWh
        mgr.switchOn("l1");
        mgr.advanceSimulation(1800.0); // +0.5h -> 0.150 kWh (must accumulate, never reset!)

        assertClose(l1.getOperatingDurationHours(), 1.5, 1e-6, "Accumulated duration survives ON/OFF cycling");
        assertClose(l1.getEnergyConsumptionKwh(), 0.150, 1e-6, "Accumulated kWh never resets on ON/OFF");
        assertClose(mgr.getTotalEnergyKwh(), 0.150, 1e-6, "Total energy matches active appliance runtime");
        assertTrue(mgr.getEnergyMonitor().getElapsedSimulationSeconds() == 9000L, "Clock tracked 9000s");
    }

    private static void testDashboardUISync() throws Exception {
        SwingUtilities.invokeAndWait(new Runnable() {
            @Override
            public void run() {
                SmartHomeDashboard dashboard = new SmartHomeDashboard();
                dashboard.setVisible(false);

                SmartHomeState state = new SmartHomeState();
                assertClose(state.getTotalEnergyKwh(), 1.45, 1e-3, "Default home seeded baseline 1.45 kWh");
                assertTrue(state.getLightsPowerWatts() == 10, "Default lights 10 W");
                assertTrue(!state.isFanOn() && state.getFanSummaryPowerWatts() == 0, "Default fan OFF = 0 W");
                assertTrue(state.isAcOn() && state.getAcPowerWatts() == 1200, "Default AC ON = 1200 W");

                state.setFanOn(true);
                assertTrue(state.getFanSummaryPowerWatts() == 50, "Turning fan ON updates power to 50 W");

                boolean rejectedTemp = false;
                try {
                    state.setAcTemperature(35);
                } catch (InvalidSettingException ex) {
                    rejectedTemp = true;
                }
                assertTrue(rejectedTemp, "State propagates InvalidSettingException for 35C");
                assertTrue(state.getAcTemperature() == 24, "AC temperature unchanged after invalid attempt");

                double beforeTick = state.getTotalEnergyKwh();
                state.tickSimulation(60.0);
                assertTrue(state.getTotalEnergyKwh() > beforeTick, "Simulation tick increments simulated kWh");
                assertTrue(!state.getHourlyEnergy().isEmpty(), "Dynamic chart data generated by EnergyMonitor");

                state.setActiveSection(NavSection.APPLIANCES);
                SecondaryViews.createApplianceManagementView(state);
                SecondaryViews.createEnergyDetailView(state);
                SecondaryViews.createSchedulerView(state);
                SecondaryViews.createSettingsView(state);
                SecondaryViews.createAboutView(state);

                dashboard.dispose();
            }
        });
    }
}
