package smarthome.model;

import smarthome.model.EnergyMonitor.EnergyPoint;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.text.SimpleDateFormat;
import java.time.DayOfWeek;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Central observable bridge connecting SmartHomeManager, EnergyMonitor,
 * Scheduler, and PersistenceManager to the Swing Dashboard UI on the EDT.
 */
public class SmartHomeState {

    public enum NavSection {
        DASHBOARD("Dashboard"),
        HOME_3D("3D Home"),
        APPLIANCES("Appliance Management"),
        ENERGY("Energy Monitoring"),
        SCHEDULER("Scheduler"),
        SETTINGS("Settings"),
        ABOUT("About");

        private final String label;

        NavSection(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    public interface StateListener {
        void onStateChanged();
    }

    private final SmartHomeManager manager;
    private final Scheduler scheduler;
    private PersistenceManager persistenceManager;
    private final List<StateListener> listeners = new CopyOnWriteArrayList<StateListener>();

    // UI navigation & simulation flags
    private NavSection activeSection = NavSection.DASHBOARD;
    private boolean simulationActive = true;
    private boolean liveClockEnabled = false;
    private double simulationStepSeconds = 15.0; // 15 simulated seconds per real 1s tick
    private int selectedChartIndex = -1; // -1 auto-tracks the latest simulated point
    private int ticksSinceLastEnergySave = 0;
    private String assistantName = "Nova";

    public SmartHomeState() {
        this(SmartHomeManager.createDefaultHome(), null, true);
    }

    public SmartHomeState(SmartHomeManager manager) {
        this(manager, null, true);
    }

    public SmartHomeState(SmartHomeManager manager, PersistenceManager persistenceManager) {
        this(manager, persistenceManager, true);
    }

    public SmartHomeState(SmartHomeManager manager, PersistenceManager persistenceManager, boolean seedDefaults) {
        this.manager = manager;
        this.persistenceManager = persistenceManager;
        this.scheduler = new Scheduler();
        this.scheduler.syncClockBaseline(manager.getEnergyMonitor().getSimulationClockCopy());
        if (seedDefaults) {
            seedDefaultSchedulesSilently();
        }
    }

    public void seedDefaultSchedulesSilently() {
        try {
            if (scheduler.findById("sch-1") == null) {
                scheduler.createSchedule(
                        "Turn OFF Light 1", SmartHomeManager.LIGHT_1_ID, ScheduleAction.OFF,
                        10, 54, ScheduleRepeat.ONCE, null, true, "in 30 minutes");
            }
            if (scheduler.findById("sch-2") == null) {
                scheduler.createSchedule(
                        "Turn ON Fan", SmartHomeManager.FAN_ID, ScheduleAction.ON,
                        11, 24, ScheduleRepeat.ONCE, null, false, "in 1 hour");
            }
        } catch (InvalidSettingException ex) {
            throw new IllegalStateException("Failed to initialize default schedules", ex);
        }
    }

    public void restoreUiSettingsSilently(boolean simulationActive, boolean liveClockEnabled, double simulationStepSeconds) {
        this.simulationActive = simulationActive;
        this.liveClockEnabled = liveClockEnabled;
        if (simulationStepSeconds > 0.0) {
            this.simulationStepSeconds = simulationStepSeconds;
        }
    }

    public void restoreAssistantNameSilently(String name) {
        if (name != null && !name.trim().isEmpty()) {
            this.assistantName = name.trim();
        }
    }

    public String getAssistantName() {
        return assistantName;
    }

    public void setAssistantName(String name) {
        String clean = (name == null || name.trim().isEmpty()) ? "Nova" : name.trim();
        if (!clean.equals(this.assistantName)) {
            this.assistantName = clean;
            persistSettings();
            notifyListeners();
        }
    }

    public SmartHomeManager getManager() {
        return manager;
    }

    public Scheduler getScheduler() {
        return scheduler;
    }

    public PersistenceManager getPersistenceManager() {
        return persistenceManager;
    }

    public void attachPersistenceManager(PersistenceManager persistenceManager) {
        this.persistenceManager = persistenceManager;
    }

    public String getStoragePathSummary() {
        return persistenceManager != null
                ? persistenceManager.getStorageDirectory().toString()
                : PersistenceManager.resolveDefaultStorageDirectory().toString();
    }

    public void saveNow() {
        if (persistenceManager != null) {
            persistenceManager.saveAll(this);
        }
    }

    private void persistAppliancesAndEnergy() {
        if (persistenceManager != null) {
            persistenceManager.saveAppliances(this);
            persistenceManager.saveEnergyHistory(this);
        }
    }

    private void persistSettings() {
        if (persistenceManager != null) {
            persistenceManager.saveSettings(this);
        }
    }

    private void persistSchedules() {
        if (persistenceManager != null) {
            persistenceManager.saveSchedules(this);
        }
    }

    public void addListener(StateListener listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    /**
     * Dispatches state notifications safely onto the Swing Event Dispatch Thread.
     */
    public void notifyListeners() {
        Runnable dispatch = new Runnable() {
            @Override
            public void run() {
                for (StateListener listener : listeners) {
                    listener.onStateChanged();
                }
            }
        };
        if (SwingUtilities.isEventDispatchThread()) {
            dispatch.run();
        } else {
            SwingUtilities.invokeLater(dispatch);
        }
    }

    // Navigation
    public NavSection getActiveSection() {
        return activeSection;
    }

    public void setActiveSection(NavSection activeSection) {
        if (activeSection != null && this.activeSection != activeSection) {
            this.activeSection = activeSection;
            notifyListeners();
        }
    }

    // Simulation status & time
    public boolean isSimulationActive() {
        return simulationActive;
    }

    public void setSimulationActive(boolean simulationActive) {
        this.simulationActive = simulationActive;
        persistSettings();
        notifyListeners();
    }

    public boolean isLiveClockEnabled() {
        return liveClockEnabled;
    }

    public void setLiveClockEnabled(boolean liveClockEnabled) {
        if (this.liveClockEnabled != liveClockEnabled) {
            this.liveClockEnabled = liveClockEnabled;
            scheduler.syncClockBaseline(getActiveClockCopy());
        } else {
            this.liveClockEnabled = liveClockEnabled;
        }
        persistSettings();
        notifyListeners();
    }

    /**
     * Returns a defensive copy of whichever clock drives the UI and Scheduler:
     * host system time when Live Clock is enabled, or simulated clock otherwise.
     */
    public Calendar getActiveClockCopy() {
        if (liveClockEnabled) {
            return Calendar.getInstance();
        }
        return manager.getEnergyMonitor().getSimulationClockCopy();
    }

    public void setSimulationDateTime(int year, int month1Based, int dayOfMonth, int hour24, int minute)
            throws InvalidSettingException {
        manager.getEnergyMonitor().setSimulationDateTime(year, month1Based, dayOfMonth, hour24, minute);
        if (!liveClockEnabled) {
            scheduler.syncClockBaseline(manager.getEnergyMonitor().getSimulationClockCopy());
        }
        persistSettings();
        persistAppliancesAndEnergy();
        notifyListeners();
    }

    public String getSimulatedDate() {
        if (liveClockEnabled) {
            return new SimpleDateFormat("MMM dd, yyyy", Locale.ENGLISH).format(getActiveClockCopy().getTime());
        }
        return manager.getEnergyMonitor().getSimulatedDateString();
    }

    public String getSimulatedTime() {
        if (liveClockEnabled) {
            return new SimpleDateFormat("h:mm a", Locale.ENGLISH).format(getActiveClockCopy().getTime());
        }
        return manager.getEnergyMonitor().getSimulatedTimeString();
    }

    public String getSimulatedDayAndDateTime() {
        Calendar cal = getActiveClockCopy();
        DayOfWeek dow = Scheduler.toDayOfWeek(cal.get(Calendar.DAY_OF_WEEK));
        String shortDay = dow.name().substring(0, 1) + dow.name().substring(1, 3).toLowerCase();
        return shortDay + ", " + getSimulatedDate() + " • " + getSimulatedTime();
    }

    public double getSimulationStepSeconds() {
        return simulationStepSeconds;
    }

    public void setSimulationStepSeconds(double simulationStepSeconds) {
        if (simulationStepSeconds > 0.0) {
            this.simulationStepSeconds = simulationStepSeconds;
            persistSettings();
            notifyListeners();
        }
    }

    /**
     * Advances simulation clock in <= 60s steps so scheduled actions trigger
     * deterministically on their exact minute boundaries and EnergyMonitor
     * starts/stops accumulation accurately. Evaluates against the active clock
     * (live host OS clock when Live Clock mode is enabled, otherwise simulated clock).
     */
    public void tickSimulation(double deltaSeconds) {
        if (!simulationActive || deltaSeconds <= 0.0) {
            return;
        }
        int totalExecuted = 0;
        double remaining = deltaSeconds;
        while (remaining > 0.0) {
            double step = Math.min(60.0, remaining);
            manager.advanceSimulation(step);
            if (!liveClockEnabled) {
                totalExecuted += scheduler.evaluate(manager.getEnergyMonitor().getSimulationClockCopy(), manager);
            }
            remaining -= step;
        }
        if (liveClockEnabled) {
            totalExecuted += scheduler.evaluate(Calendar.getInstance(), manager);
        }

        if (totalExecuted > 0) {
            ticksSinceLastEnergySave = 0;
            saveNow();
        } else {
            ticksSinceLastEnergySave++;
            if (ticksSinceLastEnergySave >= 15) {
                ticksSinceLastEnergySave = 0;
                persistSettings();
                persistAppliancesAndEnergy();
            }
        }
        notifyListeners();
    }

    /**
     * Resets accumulated energy counters and chart history while preserving
     * appliance configuration, tariff, currency, simulation speed, and schedules.
     */
    public void resetEnergySimulation() {
        manager.resetEnergyCounters();
        scheduler.syncClockBaseline(getActiveClockCopy());
        selectedChartIndex = -1;
        ticksSinceLastEnergySave = 0;
        persistSettings();
        persistAppliancesAndEnergy();
        notifyListeners();
    }

    /**
     * Performs a complete application reset restoring default appliances, energy baseline,
     * default tariff/settings, and initial schedules, then persists immediately.
     */
    public void resetAllToDefaults() {
        manager.resetAllToDefaults();
        for (Schedule existing : scheduler.getSchedules()) {
            try {
                scheduler.deleteSchedule(existing.getId());
            } catch (InvalidSettingException ignored) {
            }
        }
        scheduler.setNextSequence(1);
        seedDefaultSchedulesSilently();

        this.simulationActive = true;
        this.liveClockEnabled = false;
        this.simulationStepSeconds = 15.0;
        this.selectedChartIndex = -1;
        this.ticksSinceLastEnergySave = 0;
        this.assistantName = "Nova";
        scheduler.syncClockBaseline(getActiveClockCopy());

        saveNow();
        notifyListeners();
    }

    // Lights (delegated directly to Light instances in SmartHomeManager)
    private Light getLight1() {
        return (Light) manager.findById(SmartHomeManager.LIGHT_1_ID);
    }

    private Light getLight2() {
        return (Light) manager.findById(SmartHomeManager.LIGHT_2_ID);
    }

    public boolean isLight1On() {
        Light l = getLight1();
        return l != null && l.isOn();
    }

    public void setLight1On(boolean on) {
        try {
            if (on) {
                manager.switchOn(SmartHomeManager.LIGHT_1_ID);
            } else {
                manager.switchOff(SmartHomeManager.LIGHT_1_ID);
            }
            persistAppliancesAndEnergy();
            notifyListeners();
        } catch (InvalidSettingException ignored) {
        }
    }

    public boolean isLight2On() {
        Light l = getLight2();
        return l != null && l.isOn();
    }

    public void setLight2On(boolean on) {
        try {
            if (on) {
                manager.switchOn(SmartHomeManager.LIGHT_2_ID);
            } else {
                manager.switchOff(SmartHomeManager.LIGHT_2_ID);
            }
            persistAppliancesAndEnergy();
            notifyListeners();
        } catch (InvalidSettingException ignored) {
        }
    }

    public boolean isAnyLightOn() {
        return manager.getActiveLightsCount() > 0;
    }

    public void setAllLightsOn(boolean on) {
        manager.switchAllLights(on);
        persistAppliancesAndEnergy();
        notifyListeners();
    }

    public int getActiveLightsCount() {
        return manager.getActiveLightsCount();
    }

    public int getTotalLightsCount() {
        return manager.getTotalLightsCount();
    }

    public int getLightsPowerWatts() {
        return (int) Math.round(manager.getLightsPowerWatts());
    }

    // Fan (delegated directly to Fan instance in SmartHomeManager)
    private Fan getFan() {
        return (Fan) manager.findById(SmartHomeManager.FAN_ID);
    }

    public boolean isFanOn() {
        Fan f = getFan();
        return f != null && f.isOn();
    }

    public void setFanOn(boolean on) {
        try {
            if (on) {
                manager.switchOn(SmartHomeManager.FAN_ID);
            } else {
                manager.switchOff(SmartHomeManager.FAN_ID);
            }
            persistAppliancesAndEnergy();
            notifyListeners();
        } catch (InvalidSettingException ignored) {
        }
    }

    public int getFanSpeed() {
        Fan f = getFan();
        return f != null ? f.getSpeed() : 3;
    }

    public void setFanSpeed(int speed) throws InvalidSettingException {
        manager.setFanSpeed(SmartHomeManager.FAN_ID, speed);
        persistAppliancesAndEnergy();
        notifyListeners();
    }

    public boolean trySetFanSpeed(Component parent, int speed) {
        try {
            setFanSpeed(speed);
            return true;
        } catch (InvalidSettingException ex) {
            showValidationWarning(parent, ex.getMessage());
            return false;
        }
    }

    public int getFanPowerForSpeed(int speed) {
        return Fan.getWattsForSpeed(speed);
    }

    public int getFanSummaryPowerWatts() {
        Fan f = getFan();
        return f != null ? (int) Math.round(f.getCurrentPowerWatts()) : 0;
    }

    // AC (delegated directly to AirConditioner instance in SmartHomeManager)
    private AirConditioner getAC() {
        return (AirConditioner) manager.findById(SmartHomeManager.AC_ID);
    }

    public boolean isAcOn() {
        AirConditioner ac = getAC();
        return ac != null && ac.isOn();
    }

    public void setAcOn(boolean on) {
        try {
            if (on) {
                manager.switchOn(SmartHomeManager.AC_ID);
            } else {
                manager.switchOff(SmartHomeManager.AC_ID);
            }
            persistAppliancesAndEnergy();
            notifyListeners();
        } catch (InvalidSettingException ignored) {
        }
    }

    public int getAcTemperature() {
        AirConditioner ac = getAC();
        return ac != null ? ac.getTemperatureC() : 24;
    }

    public void setAcTemperature(int tempC) throws InvalidSettingException {
        manager.setACTemperature(SmartHomeManager.AC_ID, tempC);
        persistAppliancesAndEnergy();
        notifyListeners();
    }

    public boolean trySetAcTemperature(Component parent, int tempC) {
        try {
            setAcTemperature(tempC);
            return true;
        } catch (InvalidSettingException ex) {
            showValidationWarning(parent, ex.getMessage());
            return false;
        }
    }

    public ACMode getAcMode() {
        AirConditioner ac = getAC();
        return ac != null ? ac.getMode() : ACMode.COOL;
    }

    public void setAcMode(ACMode mode) throws InvalidSettingException {
        manager.setACMode(SmartHomeManager.AC_ID, mode);
        persistAppliancesAndEnergy();
        notifyListeners();
    }

    /**
     * Toggles any registered appliance (built-in or custom) by ID and persists state.
     */
    public boolean setApplianceOn(String id, boolean on) {
        try {
            if (on) {
                manager.switchOn(id);
            } else {
                manager.switchOff(id);
            }
            persistAppliancesAndEnergy();
            notifyListeners();
            return true;
        } catch (InvalidSettingException ex) {
            return false;
        }
    }

    public boolean trySetAcMode(Component parent, ACMode mode) {
        try {
            setAcMode(mode);
            return true;
        } catch (InvalidSettingException ex) {
            showValidationWarning(parent, ex.getMessage());
            return false;
        }
    }

    public int getAcPowerWatts() {
        AirConditioner ac = getAC();
        return ac != null ? (int) Math.round(ac.getCurrentPowerWatts()) : 0;
    }

    // Energy & cost (delegated to EnergyMonitor)
    public double getTotalEnergyKwh() {
        return manager.getTotalEnergyKwh();
    }

    public double getLightsEnergyKwh() {
        return manager.getLightsEnergyKwh();
    }

    public double getFanEnergyKwh() {
        return manager.getFanEnergyKwh();
    }

    public double getAcEnergyKwh() {
        return manager.getACEnergyKwh();
    }

    public double getLightsSharePercent() {
        return manager.getCategorySharePercent(Light.class);
    }

    public double getFanSharePercent() {
        return manager.getCategorySharePercent(Fan.class);
    }

    public double getAcSharePercent() {
        return manager.getCategorySharePercent(AirConditioner.class);
    }

    public int getActiveAppliancesCount() {
        return manager.getActiveAppliancesCount();
    }

    public int getTotalAppliancesCount() {
        return manager.getAppliances().size();
    }

    public double getEstimatedCost() {
        return manager.getEnergyMonitor().getEstimatedCost(manager.getAppliances());
    }

    public String getFormattedCost() {
        return manager.getEnergyMonitor().getFormattedEstimatedCost(manager.getAppliances());
    }

    public String getFormattedTariff() {
        return manager.getEnergyMonitor().getFormattedTariff();
    }

    public String getCurrencySymbol() {
        return manager.getEnergyMonitor().getCurrencySymbol();
    }

    public void setCurrencySymbol(String currencySymbol) {
        manager.getEnergyMonitor().setCurrencySymbol(currencySymbol);
        persistSettings();
        notifyListeners();
    }

    public double getRatePerKwh() {
        return manager.getEnergyMonitor().getRatePerKwh();
    }

    public void setRatePerKwh(double ratePerKwh) throws InvalidSettingException {
        manager.getEnergyMonitor().setRatePerKwh(ratePerKwh);
        persistSettings();
        notifyListeners();
    }

    public boolean trySetRatePerKwh(Component parent, double ratePerKwh) {
        try {
            setRatePerKwh(ratePerKwh);
            return true;
        } catch (InvalidSettingException ex) {
            showValidationWarning(parent, ex.getMessage());
            return false;
        }
    }

    public int getTotalCurrentWatts() {
        return (int) Math.round(manager.getTotalActivePowerWatts());
    }

    public List<EnergyPoint> getHourlyEnergy() {
        return manager.getEnergyMonitor().getSimulationSeries();
    }

    public int getSelectedChartIndex() {
        List<EnergyPoint> pts = getHourlyEnergy();
        if (pts.isEmpty()) {
            return -1;
        }
        if (selectedChartIndex < 0 || selectedChartIndex >= pts.size()) {
            return pts.size() - 1;
        }
        return selectedChartIndex;
    }

    public void setSelectedChartIndex(int selectedChartIndex) {
        List<EnergyPoint> pts = getHourlyEnergy();
        if (selectedChartIndex >= 0 && selectedChartIndex < pts.size()) {
            if (selectedChartIndex == pts.size() - 1) {
                this.selectedChartIndex = -1;
            } else {
                this.selectedChartIndex = selectedChartIndex;
            }
            notifyListeners();
        }
    }

    // Structured Schedule CRUD operations delegated to Scheduler
    public List<Schedule> getSchedules() {
        return scheduler.getSchedules();
    }

    public Schedule createSchedule(String name, String applianceId, ScheduleAction action,
                                   int hour24, int minute, ScheduleRepeat repeat,
                                   Set<DayOfWeek> weekdays, boolean enabled) throws InvalidSettingException {
        Schedule created = scheduler.createSchedule(name, applianceId, action, hour24, minute, repeat, weekdays, enabled);
        persistSchedules();
        notifyListeners();
        return created;
    }

    public boolean tryCreateSchedule(Component parent, String name, String applianceId, ScheduleAction action,
                                     int hour24, int minute, ScheduleRepeat repeat,
                                     Set<DayOfWeek> weekdays, boolean enabled) {
        try {
            createSchedule(name, applianceId, action, hour24, minute, repeat, weekdays, enabled);
            return true;
        } catch (InvalidSettingException ex) {
            showValidationWarning(parent, ex.getMessage());
            return false;
        }
    }

    public void editSchedule(String id, String name, String applianceId, ScheduleAction action,
                             int hour24, int minute, ScheduleRepeat repeat,
                             Set<DayOfWeek> weekdays, boolean enabled) throws InvalidSettingException {
        scheduler.editSchedule(id, name, applianceId, action, hour24, minute, repeat, weekdays, enabled);
        persistSchedules();
        notifyListeners();
    }

    public boolean tryEditSchedule(Component parent, String id, String name, String applianceId, ScheduleAction action,
                                   int hour24, int minute, ScheduleRepeat repeat,
                                   Set<DayOfWeek> weekdays, boolean enabled) {
        try {
            editSchedule(id, name, applianceId, action, hour24, minute, repeat, weekdays, enabled);
            return true;
        } catch (InvalidSettingException ex) {
            showValidationWarning(parent, ex.getMessage());
            return false;
        }
    }

    public void deleteSchedule(String id) {
        try {
            scheduler.deleteSchedule(id);
            persistSchedules();
            notifyListeners();
        } catch (InvalidSettingException ignored) {
        }
    }

    public void toggleSchedule(String id) {
        try {
            scheduler.toggleSchedule(id);
            persistSchedules();
            notifyListeners();
        } catch (InvalidSettingException ignored) {
        }
    }

    public void resetCompletedSchedule(String id) {
        try {
            scheduler.resetCompletedSchedule(id);
            persistSchedules();
            notifyListeners();
        } catch (InvalidSettingException ignored) {
        }
    }

    public String getLastScheduleExecutionMessage() {
        return scheduler.getLastExecutionBanner();
    }

    public static void showValidationWarning(Component parent, String message) {
        final Component owner = parent;
        final String msg = message;
        Runnable show = new Runnable() {
            @Override
            public void run() {
                JOptionPane.showMessageDialog(owner, msg, "Invalid Setting", JOptionPane.WARNING_MESSAGE);
            }
        };
        if (SwingUtilities.isEventDispatchThread()) {
            show.run();
        } else {
            SwingUtilities.invokeLater(show);
        }
    }
}
