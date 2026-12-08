package smarthome.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Central Smart Home Manager coordinating registered Appliance objects,
 * polymorphic power/state queries, simulation time tracking, and energy monitoring.
 */
public class SmartHomeManager {

    public static final String LIGHT_1_ID = "light-1";
    public static final String LIGHT_2_ID = "light-2";
    public static final String FAN_ID = "fan-1";
    public static final String AC_ID = "ac-1";

    private final List<Appliance> appliances = new ArrayList<Appliance>();
    private final EnergyMonitor energyMonitor = new EnergyMonitor();

    public SmartHomeManager() {
    }

    /**
     * Creates a manager pre-populated with the standard simulated Smart Home appliances
     * and simulates the morning session (6:00 AM -> 10:24 AM) through EnergyMonitor
     * so every appliance's energy, duration, and chart point is mathematically derived.
     */
    public static SmartHomeManager createDefaultHome() {
        SmartHomeManager manager = new SmartHomeManager();
        try {
            Light light1 = new Light(LIGHT_1_ID, "Living Room Light 1", 10.0);
            Light light2 = new Light(LIGHT_2_ID, "Bedroom Light 2", 10.0);
            Fan fan = new Fan(FAN_ID, "Living Room Fan");
            AirConditioner ac = new AirConditioner(AC_ID, "Master Air Conditioner");

            manager.registerAppliance(light1);
            manager.registerAppliance(light2);
            manager.registerAppliance(fan);
            manager.registerAppliance(ac);

            // Simulate morning progression from 6:00 AM to 10:24 AM step-by-step:
            // Total simulated energy at 10:24 AM = 0.05 (Lights) + 0.20 (Fan) + 1.20 (AC) = 1.45 kWh.
            manager.energyMonitor.resetClockToMorningStart();
            fan.setSpeed(3); // 50 W
            ac.setTemperatureC(24);
            ac.setMode(ACMode.COOL); // 1200 W

            // 6:00 AM -> 6:24 AM (0.4h): Light 2 + Fan ON
            light2.turnOn(0L);
            fan.turnOn(0L);
            manager.energyMonitor.advanceClockAndAccumulate(manager.getAppliances(), 0.4 * 3600.0);

            // 6:24 AM -> 7:00 AM (0.6h): Light 1 ON as well
            light1.turnOn(manager.energyMonitor.getElapsedSimulationSeconds());
            manager.energyMonitor.advanceClockAndAccumulate(manager.getAppliances(), 0.6 * 3600.0);
            manager.energyMonitor.recordTimelineSnapshot(manager.getAppliances(), false); // 7AM

            // 7:00 AM -> 8:00 AM (1.0h): Light 2 OFF, Light 1 + Fan ON
            light2.turnOff(manager.energyMonitor.getElapsedSimulationSeconds());
            manager.energyMonitor.advanceClockAndAccumulate(manager.getAppliances(), 1.0 * 3600.0);
            manager.energyMonitor.recordTimelineSnapshot(manager.getAppliances(), true); // 8AM

            // 8:00 AM -> 9:00 AM (1.0h): Light 1 + Fan ON
            manager.energyMonitor.advanceClockAndAccumulate(manager.getAppliances(), 1.0 * 3600.0);
            manager.energyMonitor.recordTimelineSnapshot(manager.getAppliances(), true); // 9AM

            // 9:00 AM -> 9:24 AM (0.4h): Light 1 + Fan ON
            manager.energyMonitor.advanceClockAndAccumulate(manager.getAppliances(), 0.4 * 3600.0);

            // 9:24 AM -> 10:00 AM (0.6h): AC ON (Light 1 + Fan + AC)
            ac.turnOn(manager.energyMonitor.getElapsedSimulationSeconds());
            manager.energyMonitor.advanceClockAndAccumulate(manager.getAppliances(), 0.6 * 3600.0);
            manager.energyMonitor.recordTimelineSnapshot(manager.getAppliances(), false); // 10AM

            // 10:00 AM -> 10:24 AM (0.4h): Fan OFF, Light 1 + AC ON
            fan.turnOff(manager.energyMonitor.getElapsedSimulationSeconds());
            manager.energyMonitor.advanceClockAndAccumulate(manager.getAppliances(), 0.4 * 3600.0);
            manager.energyMonitor.recordTimelineSnapshot(manager.getAppliances(), true); // 10:24AM
        } catch (InvalidSettingException ex) {
            throw new IllegalStateException("Failed to initialize default appliances: " + ex.getMessage(), ex);
        }
        return manager;
    }

    public synchronized void registerAppliance(Appliance appliance) throws InvalidSettingException {
        if (appliance == null) {
            throw new InvalidSettingException("Cannot register a null appliance.");
        }
        if (findById(appliance.getId()) != null) {
            throw new InvalidSettingException("Appliance with ID '" + appliance.getId() + "' is already registered.");
        }
        appliances.add(appliance);
    }

    public synchronized List<Appliance> getAppliances() {
        return Collections.unmodifiableList(new ArrayList<Appliance>(appliances));
    }

    public synchronized Appliance findById(String id) {
        if (id == null) {
            return null;
        }
        for (Appliance appliance : appliances) {
            if (appliance.getId().equals(id)) {
                return appliance;
            }
        }
        return null;
    }

    public synchronized Appliance requireById(String id) throws InvalidSettingException {
        Appliance found = findById(id);
        if (found == null) {
            throw new InvalidSettingException("No appliance found with ID: " + id);
        }
        return found;
    }

    public synchronized <T extends Appliance> List<T> getAppliancesByType(Class<T> type) {
        List<T> result = new ArrayList<T>();
        for (Appliance appliance : appliances) {
            if (type.isInstance(appliance)) {
                result.add(type.cast(appliance));
            }
        }
        return result;
    }

    public synchronized void switchOn(String id) throws InvalidSettingException {
        Appliance appliance = requireById(id);
        appliance.turnOn(energyMonitor.getElapsedSimulationSeconds());
    }

    public synchronized void switchOff(String id) throws InvalidSettingException {
        Appliance appliance = requireById(id);
        appliance.turnOff(energyMonitor.getElapsedSimulationSeconds());
    }

    public synchronized ApplianceState getApplianceState(String id) throws InvalidSettingException {
        return requireById(id).getState();
    }

    public synchronized int getActiveAppliancesCount() {
        int active = 0;
        for (Appliance appliance : appliances) {
            if (appliance.isOn()) {
                active++;
            }
        }
        return active;
    }

    public synchronized void switchAllLights(boolean on) {
        long simSec = energyMonitor.getElapsedSimulationSeconds();
        List<Light> lights = getAppliancesByType(Light.class);
        if (on) {
            if (!lights.isEmpty() && getActiveLightsCount() == 0) {
                lights.get(0).turnOn(simSec);
            }
        } else {
            for (Light light : lights) {
                light.turnOff(simSec);
            }
        }
    }

    public synchronized int getActiveLightsCount() {
        int active = 0;
        for (Light light : getAppliancesByType(Light.class)) {
            if (light.isOn()) {
                active++;
            }
        }
        return active;
    }

    public synchronized int getTotalLightsCount() {
        return getAppliancesByType(Light.class).size();
    }

    public synchronized double getLightsPowerWatts() {
        double sum = 0.0;
        for (Light light : getAppliancesByType(Light.class)) {
            sum += light.getCurrentPowerWatts();
        }
        return sum;
    }

    public synchronized void setFanSpeed(String id, int speed) throws InvalidSettingException {
        Appliance appliance = requireById(id);
        if (!(appliance instanceof Fan)) {
            throw new InvalidSettingException("Appliance '" + id + "' is not a Fan.");
        }
        ((Fan) appliance).setSpeed(speed);
    }

    public synchronized void setACTemperature(String id, int tempC) throws InvalidSettingException {
        Appliance appliance = requireById(id);
        if (!(appliance instanceof AirConditioner)) {
            throw new InvalidSettingException("Appliance '" + id + "' is not an Air Conditioner.");
        }
        ((AirConditioner) appliance).setTemperatureC(tempC);
    }

    public synchronized void setACMode(String id, ACMode mode) throws InvalidSettingException {
        Appliance appliance = requireById(id);
        if (!(appliance instanceof AirConditioner)) {
            throw new InvalidSettingException("Appliance '" + id + "' is not an Air Conditioner.");
        }
        ((AirConditioner) appliance).setMode(mode);
    }

    public synchronized double getTotalActivePowerWatts() {
        return energyMonitor.getTotalActiveWatts(appliances);
    }

    public synchronized double getTotalEnergyKwh() {
        return energyMonitor.getTotalEnergyKwh(appliances);
    }

    public synchronized double getLightsEnergyKwh() {
        return energyMonitor.getEnergyForType(appliances, Light.class);
    }

    public synchronized double getFanEnergyKwh() {
        return energyMonitor.getEnergyForType(appliances, Fan.class);
    }

    public synchronized double getACEnergyKwh() {
        return energyMonitor.getEnergyForType(appliances, AirConditioner.class);
    }

    public synchronized double getCategorySharePercent(Class<? extends Appliance> type) {
        return energyMonitor.getContributionPercentage(appliances, type);
    }

    public synchronized EnergyMonitor getEnergyMonitor() {
        return energyMonitor;
    }

    public synchronized void advanceSimulation(double deltaSeconds) {
        energyMonitor.advanceSimulation(appliances, deltaSeconds);
    }

    /**
     * Resets all accumulated simulated durations, energy counters, and chart history to zero
     * while keeping registered appliances and their current ON/OFF/tariff configuration intact.
     */
    public synchronized void resetEnergyCounters() {
        for (int i = 0; i < appliances.size(); i++) {
            Appliance old = appliances.get(i);
            try {
                if (old instanceof Light) {
                    Light replacement = new Light(old.getId(), old.getName(), old.getPowerRatingWatts());
                    if (old.isOn()) {
                        replacement.turnOn(0L);
                    }
                    appliances.set(i, replacement);
                } else if (old instanceof Fan) {
                    Fan oldFan = (Fan) old;
                    Fan replacement = new Fan(old.getId(), old.getName(), old.getPowerRatingWatts());
                    replacement.setSpeed(oldFan.getSpeed());
                    if (old.isOn()) {
                        replacement.turnOn(0L);
                    }
                    appliances.set(i, replacement);
                } else if (old instanceof AirConditioner) {
                    AirConditioner oldAc = (AirConditioner) old;
                    AirConditioner replacement = new AirConditioner(old.getId(), old.getName());
                    replacement.setTemperatureC(oldAc.getTemperatureC());
                    replacement.setMode(oldAc.getMode());
                    if (old.isOn()) {
                        replacement.turnOn(0L);
                    }
                    appliances.set(i, replacement);
                }
            } catch (InvalidSettingException ignored) {
            }
        }
        energyMonitor.resetClockToCurrentDefault();
    }

    /**
     * Resets all appliances, energy counters, tariff, currency, and simulation clock
     * back to the default Smart Home baseline.
     */
    public synchronized void resetAllToDefaults() {
        SmartHomeManager defaults = createDefaultHome();
        appliances.clear();
        appliances.addAll(defaults.getAppliances());
        try {
            energyMonitor.setRatePerKwh(EnergyMonitor.DEFAULT_TARIFF_INR);
        } catch (InvalidSettingException ignored) {
        }
        energyMonitor.setCurrencySymbol("₹");
        energyMonitor.resetClockToMorningStart();
        energyMonitor.setElapsedSimulationSeconds(defaults.getEnergyMonitor().getElapsedSimulationSeconds());
        try {
            java.util.Calendar defCal = defaults.getEnergyMonitor().getSimulationClockCopy();
            energyMonitor.setSimulationDateTime(
                    defCal.get(java.util.Calendar.YEAR),
                    defCal.get(java.util.Calendar.MONTH) + 1,
                    defCal.get(java.util.Calendar.DAY_OF_MONTH),
                    defCal.get(java.util.Calendar.HOUR_OF_DAY),
                    defCal.get(java.util.Calendar.MINUTE));
        } catch (InvalidSettingException ignored) {
        }
        energyMonitor.restoreSeries(defaults.getEnergyMonitor().getSimulationSeries(), appliances);
    }
}
