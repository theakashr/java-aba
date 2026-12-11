package smarthome.model;

import smarthome.model.EnergyMonitor.EnergyPoint;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;

/**
 * Local file persistence manager using structured Java Properties files stored in
 * the user-local application data directory (e.g. %LOCALAPPDATA%\SmartHomeSimulator\).
 * Performs atomic temporary-file writes with backup retention and resilient
 * recovery from missing, empty, or corrupted persistence files.
 */
public class PersistenceManager {

    public static final String APP_DIR_NAME = "SmartHomeSimulator";
    public static final String SETTINGS_FILE = "settings.properties";
    public static final String APPLIANCES_FILE = "appliances.properties";
    public static final String SCHEDULES_FILE = "schedules.properties";
    public static final String ENERGY_FILE = "energy-history.properties";

    private final Path storageDirectory;
    private final List<String> recoveryWarnings = new ArrayList<String>();
    private boolean storageAvailable = true;

    public PersistenceManager() {
        this(resolveDefaultStorageDirectory());
    }

    public PersistenceManager(Path storageDirectory) {
        this.storageDirectory = storageDirectory;
        initializeStorage();
    }

    public static PersistenceManager createDefault() {
        return new PersistenceManager();
    }

    /**
     * Resolves a user-specific local application data folder without hardcoding paths
     * or writing into the source tree.
     */
    public static Path resolveDefaultStorageDirectory() {
        String localAppData = System.getenv("LOCALAPPDATA");
        if (localAppData != null && !localAppData.trim().isEmpty()) {
            return Paths.get(localAppData.trim(), APP_DIR_NAME);
        }
        String userHome = System.getProperty("user.home", ".");
        String os = System.getProperty("os.name", "").toLowerCase();
        if (os.contains("win")) {
            return Paths.get(userHome, "AppData", "Local", APP_DIR_NAME);
        }
        return Paths.get(userHome, ".smarthome-simulator");
    }

    public Path getStorageDirectory() {
        return storageDirectory;
    }

    public Path getSettingsFile() {
        return storageDirectory.resolve(SETTINGS_FILE);
    }

    public Path getAppliancesFile() {
        return storageDirectory.resolve(APPLIANCES_FILE);
    }

    public Path getSchedulesFile() {
        return storageDirectory.resolve(SCHEDULES_FILE);
    }

    public Path getEnergyHistoryFile() {
        return storageDirectory.resolve(ENERGY_FILE);
    }

    public synchronized boolean isStorageAvailable() {
        return storageAvailable;
    }

    public synchronized List<String> getRecoveryWarnings() {
        return Collections.unmodifiableList(new ArrayList<String>(recoveryWarnings));
    }

    public synchronized String consumeRecoveryWarningSummary() {
        if (recoveryWarnings.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (String w : recoveryWarnings) {
            if (sb.length() > 0) {
                sb.append("\n");
            }
            sb.append("• ").append(w);
        }
        recoveryWarnings.clear();
        return sb.toString();
    }

    public synchronized boolean initializeStorage() {
        try {
            Files.createDirectories(storageDirectory);
            storageAvailable = Files.isDirectory(storageDirectory) && Files.isWritable(storageDirectory);
            return storageAvailable;
        } catch (Exception ex) {
            storageAvailable = false;
            addWarning("Could not initialize local storage directory (" + storageDirectory + "): " + ex.getMessage());
            return false;
        }
    }

    private void addWarning(String message) {
        if (!recoveryWarnings.contains(message)) {
            recoveryWarnings.add(message);
        }
    }

    /**
     * Loads saved state from disk, or initializes defaults on first run / missing files,
     * recovering cleanly from any invalid or corrupted data without triggering schedules
     * or accumulating elapsed real-world shutdown time.
     */
    public synchronized SmartHomeState loadApplicationState() {
        recoveryWarnings.clear();

        boolean hasAppliances = isNonEmptyFile(getAppliancesFile());
        boolean hasSettings = isNonEmptyFile(getSettingsFile());
        boolean hasSchedules = isNonEmptyFile(getSchedulesFile());
        boolean hasEnergy = isNonEmptyFile(getEnergyHistoryFile());

        if (!hasAppliances && !hasSettings && !hasSchedules && !hasEnergy) {
            // Fresh launch (no saved state yet): start with default home + baseline and persist it
            SmartHomeState fresh = new SmartHomeState(SmartHomeManager.createDefaultHome(), this);
            saveAll(fresh);
            return fresh;
        }

        // Load into a clean manager baseline
        SmartHomeManager defaultRef = SmartHomeManager.createDefaultHome();
        SmartHomeManager manager = new SmartHomeManager();

        Properties appProps = hasAppliances ? loadPropertiesSafely(getAppliancesFile(), "appliances") : new Properties();
        restoreAppliances(appProps, manager, defaultRef);

        Properties settingsProps = hasSettings ? loadPropertiesSafely(getSettingsFile(), "settings") : new Properties();
        boolean simActive = parseBoolean(settingsProps.getProperty("simulation.active"), true);
        boolean liveClock = parseBoolean(settingsProps.getProperty("simulation.liveClock"), false);
        double stepSec = parsePositiveDouble(settingsProps.getProperty("simulation.stepSeconds"), 15.0, 1.0, 3600.0, "simulation speed");
        double tariff = parseNonNegativeDouble(settingsProps.getProperty("energy.tariffPerKwh"),
                EnergyMonitor.DEFAULT_TARIFF_INR, EnergyMonitor.MAX_TARIFF_INR, "electricity tariff");
        String currency = settingsProps.getProperty("energy.currencySymbol");
        if (currency != null) {
            currency = currency.trim();
        }
        if (currency == null || currency.isEmpty()
                || (!"₹".equals(currency) && !"$".equals(currency) && !"€".equals(currency) && !"£".equals(currency))) {
            if (currency != null && !currency.trim().isEmpty()) {
                addWarning("Invalid currency '" + currency + "' in settings; reverted to ₹.");
            }
            currency = "₹";
        }
        String assistantName = settingsProps.getProperty("voice.assistantName", "Nova").trim();
        if (assistantName.isEmpty()) {
            assistantName = "Nova";
        }

        EnergyMonitor monitor = manager.getEnergyMonitor();
        try {
            monitor.setRatePerKwh(tariff);
        } catch (InvalidSettingException ignored) {
        }
        monitor.setCurrencySymbol(currency);

        // Restore simulated date/time cleanly (without advancing appliance energy during shutdown)
        int year = parseIntInRange(settingsProps.getProperty("simClock.year"), 2025, 2000, 2100, null);
        int month = parseIntInRange(settingsProps.getProperty("simClock.month"), 4, 1, 12, null);
        int day = parseIntInRange(settingsProps.getProperty("simClock.day"), 27, 1, 31, null);
        int hour = parseIntInRange(settingsProps.getProperty("simClock.hour24"), 10, 0, 23, null);
        int minute = parseIntInRange(settingsProps.getProperty("simClock.minute"), 24, 0, 59, null);
        long elapsedSec = parseNonNegativeLong(settingsProps.getProperty("simClock.elapsedSeconds"), 0L);

        try {
            monitor.setSimulationDateTime(year, month, day, hour, minute);
            monitor.setElapsedSimulationSeconds(elapsedSec);
        } catch (InvalidSettingException ex) {
            addWarning("Corrupted simulation clock in settings; reverted to Apr 27, 2025 10:24 AM.");
            monitor.resetClockToCurrentDefault();
        }

        // Restore energy series chart data
        Properties energyProps = hasEnergy ? loadPropertiesSafely(getEnergyHistoryFile(), "energy history") : new Properties();
        List<EnergyPoint> restoredSeries = restoreEnergySeries(energyProps, manager);
        monitor.restoreSeries(restoredSeries, manager.getAppliances());

        // Construct state wired to this PersistenceManager WITHOUT auto-triggering schedules during load
        SmartHomeState state = new SmartHomeState(manager, this, false);
        state.restoreUiSettingsSilently(simActive, liveClock, stepSec);
        state.restoreAssistantNameSilently(assistantName);

        // Load schedules (or default schedules if schedules.properties doesn't exist yet)
        if (hasSchedules) {
            Properties schedProps = loadPropertiesSafely(getSchedulesFile(), "schedules");
            restoreSchedules(schedProps, state.getScheduler(), manager);
        } else {
            state.seedDefaultSchedulesSilently();
        }

        // Sync scheduler clock cursor AFTER restoring settings, clock & schedules so past occurrences never re-trigger on startup
        state.getScheduler().syncClockBaseline(state.getActiveClockCopy());

        // If any files were newly missing/recovered, save clean consistent snapshot without touching corrupted files silently
        if (!hasSettings || !hasAppliances || !hasSchedules || !hasEnergy) {
            if (!hasSettings) {
                saveSettings(state);
            }
            if (!hasAppliances) {
                saveAppliances(state);
            }
            if (!hasSchedules) {
                saveSchedules(state);
            }
            if (!hasEnergy) {
                saveEnergyHistory(state);
            }
        }
        return state;
    }

    private void restoreAppliances(Properties props, SmartHomeManager targetMgr, SmartHomeManager defaultRef) {
        String idsRaw = props.getProperty("appliance.ids");
        if (idsRaw == null || idsRaw.trim().isEmpty()) {
            // Fall back to default appliances if appliances file was missing/empty/corrupt
            for (Appliance def : defaultRef.getAppliances()) {
                try {
                    targetMgr.registerAppliance(cloneFromDefault(def));
                } catch (InvalidSettingException ignored) {
                }
            }
            return;
        }

        String[] tokens = idsRaw.split(",");
        for (String token : tokens) {
            String id = token.trim();
            if (id.isEmpty() || targetMgr.findById(id) != null) {
                continue;
            }
            String prefix = "appliance." + id + ".";
            String type = props.getProperty(prefix + "type", "");
            String name = props.getProperty(prefix + "name");
            Appliance defMatch = defaultRef.findById(id);
            if (name == null || name.trim().isEmpty()) {
                name = defMatch != null ? defMatch.getName() : id;
            }

            try {
                Appliance restored = null;
                if ("LIGHT".equalsIgnoreCase(type)) {
                    double watts = parsePositiveDouble(props.getProperty(prefix + "powerWatts"),
                            Light.DEFAULT_WATTS, 1.0, 5000.0, "light wattage (" + id + ")");
                    restored = new Light(id, name, watts);
                } else if ("FAN".equalsIgnoreCase(type)) {
                    double defWatts = Fan.getWattsForSpeed(3);
                    double watts = parsePositiveDouble(props.getProperty(prefix + "powerWatts"),
                            defWatts, 1.0, 5000.0, "fan wattage (" + id + ")");
                    Fan fan = new Fan(id, name, watts);
                    int speed = parseIntInRange(props.getProperty(prefix + "fanSpeed"), 3,
                            Fan.MIN_SPEED, Fan.MAX_SPEED, "fan speed (" + id + ")");
                    fan.setSpeed(speed);
                    if (Math.abs(watts - Fan.getWattsForSpeed(speed)) > 0.01 && props.getProperty(prefix + "powerWatts") != null) {
                        // Preserve custom rated power if valid
                        fan.setPowerRatingWatts(watts);
                    }
                    restored = fan;
                } else if ("AC".equalsIgnoreCase(type)) {
                    AirConditioner ac = new AirConditioner(id, name);
                    int temp = parseIntInRange(props.getProperty(prefix + "acTemperature"), 24,
                            AirConditioner.MIN_TEMPERATURE_C, AirConditioner.MAX_TEMPERATURE_C, "AC temperature (" + id + ")");
                    ACMode mode = parseEnum(ACMode.class, props.getProperty(prefix + "acMode"), ACMode.COOL, "AC mode (" + id + ")");
                    ac.setTemperatureC(temp);
                    ac.setMode(mode);
                    restored = ac;
                }

                if (restored != null) {
                    ApplianceState st = parseEnum(ApplianceState.class, props.getProperty(prefix + "state"),
                            defMatch != null ? defMatch.getState() : ApplianceState.OFF, "appliance state (" + id + ")");
                    double durSec = parseNonNegativeDouble(props.getProperty(prefix + "operatingSeconds"),
                            defMatch != null ? defMatch.getOperatingDurationSeconds() : 0.0, 1e9, "operating duration (" + id + ")");
                    double kwh = parseNonNegativeDouble(props.getProperty(prefix + "energyKwh"),
                            defMatch != null ? defMatch.getEnergyConsumptionKwh() : 0.0, 1e6, "energy consumption (" + id + ")");
                    long lastOn = parseLongOrDefault(props.getProperty(prefix + "lastTurnOnSimSec"), -1L);
                    long lastOff = parseLongOrDefault(props.getProperty(prefix + "lastTurnOffSimSec"), -1L);

                    restored.restoreSimulatedUsage(durSec, kwh, lastOn, lastOff);
                    if (st == ApplianceState.ON) {
                        restored.turnOn(lastOn >= 0 ? lastOn : 0L);
                    } else {
                        restored.turnOff(lastOff >= 0 ? lastOff : 0L);
                    }
                    targetMgr.registerAppliance(restored);
                }
            } catch (InvalidSettingException ex) {
                addWarning("Skipped corrupted appliance '" + id + "': " + ex.getMessage());
            }
        }

        // Ensure all standard appliances exist (no missing core appliances if file was partial)
        for (Appliance def : defaultRef.getAppliances()) {
            if (targetMgr.findById(def.getId()) == null) {
                try {
                    targetMgr.registerAppliance(cloneFromDefault(def));
                } catch (InvalidSettingException ignored) {
                }
            }
        }
    }

    private static Appliance cloneFromDefault(Appliance def) throws InvalidSettingException {
        if (def instanceof Light) {
            Light copy = new Light(def.getId(), def.getName(), def.getPowerRatingWatts());
            copy.restoreSimulatedUsage(def.getOperatingDurationSeconds(), def.getEnergyConsumptionKwh(),
                    def.getLastTurnOnSimSeconds(), def.getLastTurnOffSimSeconds());
            if (def.isOn()) copy.turnOn(def.getLastTurnOnSimSeconds());
            return copy;
        }
        if (def instanceof Fan) {
            Fan fDef = (Fan) def;
            Fan copy = new Fan(fDef.getId(), fDef.getName(), fDef.getPowerRatingWatts());
            copy.setSpeed(fDef.getSpeed());
            copy.restoreSimulatedUsage(fDef.getOperatingDurationSeconds(), fDef.getEnergyConsumptionKwh(),
                    fDef.getLastTurnOnSimSeconds(), fDef.getLastTurnOffSimSeconds());
            if (fDef.isOn()) copy.turnOn(fDef.getLastTurnOnSimSeconds());
            return copy;
        }
        AirConditioner acDef = (AirConditioner) def;
        AirConditioner copy = new AirConditioner(acDef.getId(), acDef.getName());
        copy.setTemperatureC(acDef.getTemperatureC());
        copy.setMode(acDef.getMode());
        copy.restoreSimulatedUsage(acDef.getOperatingDurationSeconds(), acDef.getEnergyConsumptionKwh(),
                acDef.getLastTurnOnSimSeconds(), acDef.getLastTurnOffSimSeconds());
        if (acDef.isOn()) copy.turnOn(acDef.getLastTurnOnSimSeconds());
        return copy;
    }

    private void restoreSchedules(Properties props, Scheduler scheduler, SmartHomeManager manager) {
        int nextSeq = parseIntInRange(props.getProperty("schedule.nextSequence"), 1, 1, 1000000, null);
        scheduler.setNextSequence(nextSeq);

        String idsRaw = props.getProperty("schedule.ids");
        if (idsRaw == null || idsRaw.trim().isEmpty()) {
            return;
        }

        int maxParsedSeq = nextSeq;
        String[] tokens = idsRaw.split(",");
        for (String token : tokens) {
            String id = token.trim();
            if (id.isEmpty() || scheduler.findById(id) != null) {
                continue;
            }
            if (id.startsWith("sch-")) {
                try {
                    int n = Integer.parseInt(id.substring(4));
                    if (n + 1 > maxParsedSeq) {
                        maxParsedSeq = n + 1;
                    }
                } catch (NumberFormatException ignored) {
                }
            }
            String prefix = "schedule." + id + ".";
            try {
                String name = props.getProperty(prefix + "name");
                String appId = props.getProperty(prefix + "applianceId");
                if (appId == null || manager.findById(appId.trim()) == null) {
                    throw new InvalidSettingException("Unknown target appliance '" + appId + "'.");
                }
                ScheduleAction action = parseEnumStrict(ScheduleAction.class, props.getProperty(prefix + "action"), "schedule action");
                int hour24 = parseIntStrict(props.getProperty(prefix + "hour24"), 0, 23, "schedule hour");
                int minute = parseIntStrict(props.getProperty(prefix + "minute"), 0, 59, "schedule minute");
                ScheduleRepeat repeat = parseEnumStrict(ScheduleRepeat.class, props.getProperty(prefix + "repeat"), "schedule repeat");
                boolean enabled = parseBoolean(props.getProperty(prefix + "enabled"), true);
                boolean completed = parseBoolean(props.getProperty(prefix + "completed"), false);
                String lastDate = props.getProperty(prefix + "lastExecutedDateKey");
                String note = props.getProperty(prefix + "note");

                Set<DayOfWeek> weekdays = EnumSet.noneOf(DayOfWeek.class);
                String daysRaw = props.getProperty(prefix + "weekdays", "");
                if (!daysRaw.trim().isEmpty()) {
                    for (String dTok : daysRaw.split(",")) {
                        String trimmed = dTok.trim();
                        if (!trimmed.isEmpty()) {
                            weekdays.add(DayOfWeek.valueOf(trimmed.toUpperCase()));
                        }
                    }
                }

                Schedule s = new Schedule(id, name, appId, action, hour24, minute, repeat, weekdays, enabled, note);
                s.restoreExecutionMetadata(completed, lastDate);
                scheduler.addSchedule(s);
            } catch (Exception ex) {
                addWarning("Skipped corrupted schedule '" + id + "': " + ex.getMessage());
            }
        }
        scheduler.setNextSequence(maxParsedSeq);
    }

    private List<EnergyPoint> restoreEnergySeries(Properties props, SmartHomeManager manager) {
        List<EnergyPoint> list = new ArrayList<EnergyPoint>();
        int count = parseIntInRange(props.getProperty("energy.series.count"), 0, 0, 100, null);
        for (int i = 0; i < count; i++) {
            String prefix = "energy.series." + i + ".";
            String label = props.getProperty(prefix + "label");
            double kwh = parseNonNegativeDouble(props.getProperty(prefix + "kwh"), -1.0, 1e6, null);
            boolean showAxis = parseBoolean(props.getProperty(prefix + "showAxis"), true);
            if (label != null && !label.trim().isEmpty() && kwh >= 0.0) {
                list.add(new EnergyPoint(label.trim(), kwh, showAxis));
            }
        }
        return list;
    }

    public synchronized void saveAll(SmartHomeState state) {
        if (state == null || !ensureStorageReady()) {
            return;
        }
        saveSettings(state);
        saveAppliances(state);
        saveSchedules(state);
        saveEnergyHistory(state);
    }

    public synchronized void saveSettings(SmartHomeState state) {
        if (state == null || !ensureStorageReady()) {
            return;
        }
        EnergyMonitor monitor = state.getManager().getEnergyMonitor();
        Calendar cal = monitor.getSimulationClockCopy();

        Properties props = new Properties();
        props.setProperty("schema.version", "1");
        props.setProperty("simulation.active", String.valueOf(state.isSimulationActive()));
        props.setProperty("simulation.liveClock", String.valueOf(state.isLiveClockEnabled()));
        props.setProperty("simulation.stepSeconds", String.valueOf(state.getSimulationStepSeconds()));
        props.setProperty("energy.tariffPerKwh", String.valueOf(state.getRatePerKwh()));
        props.setProperty("energy.currencySymbol", state.getCurrencySymbol());
        props.setProperty("voice.assistantName", state.getAssistantName());
        props.setProperty("simClock.year", String.valueOf(cal.get(Calendar.YEAR)));
        props.setProperty("simClock.month", String.valueOf(cal.get(Calendar.MONTH) + 1));
        props.setProperty("simClock.day", String.valueOf(cal.get(Calendar.DAY_OF_MONTH)));
        props.setProperty("simClock.hour24", String.valueOf(cal.get(Calendar.HOUR_OF_DAY)));
        props.setProperty("simClock.minute", String.valueOf(cal.get(Calendar.MINUTE)));
        props.setProperty("simClock.elapsedSeconds", String.valueOf(monitor.getElapsedSimulationSeconds()));

        writePropertiesSafely(getSettingsFile(), props, "Smart Home Simulator - Simulation & Tariff Settings");
    }

    public synchronized void saveAppliances(SmartHomeState state) {
        if (state == null || !ensureStorageReady()) {
            return;
        }
        Properties props = new Properties();
        props.setProperty("schema.version", "1");

        List<Appliance> list = state.getManager().getAppliances();
        StringBuilder ids = new StringBuilder();
        for (Appliance a : list) {
            if (ids.length() > 0) {
                ids.append(",");
            }
            ids.append(a.getId());

            String prefix = "appliance." + a.getId() + ".";
            String type = (a instanceof Light) ? "LIGHT" : ((a instanceof Fan) ? "FAN" : "AC");
            props.setProperty(prefix + "type", type);
            props.setProperty(prefix + "name", a.getName());
            props.setProperty(prefix + "powerWatts", String.valueOf(a.getPowerRatingWatts()));
            props.setProperty(prefix + "state", a.getState().name());
            props.setProperty(prefix + "operatingSeconds", String.valueOf(a.getOperatingDurationSeconds()));
            props.setProperty(prefix + "energyKwh", String.valueOf(a.getEnergyConsumptionKwh()));
            props.setProperty(prefix + "lastTurnOnSimSec", String.valueOf(a.getLastTurnOnSimSeconds()));
            props.setProperty(prefix + "lastTurnOffSimSec", String.valueOf(a.getLastTurnOffSimSeconds()));

            if (a instanceof Fan) {
                props.setProperty(prefix + "fanSpeed", String.valueOf(((Fan) a).getSpeed()));
            } else if (a instanceof AirConditioner) {
                AirConditioner ac = (AirConditioner) a;
                props.setProperty(prefix + "acTemperature", String.valueOf(ac.getTemperatureC()));
                props.setProperty(prefix + "acMode", ac.getMode().name());
            }
        }
        props.setProperty("appliance.ids", ids.toString());

        writePropertiesSafely(getAppliancesFile(), props, "Smart Home Simulator - Appliance States & Configuration");
    }

    public synchronized void saveSchedules(SmartHomeState state) {
        if (state == null || !ensureStorageReady()) {
            return;
        }
        Properties props = new Properties();
        props.setProperty("schema.version", "1");
        props.setProperty("schedule.nextSequence", String.valueOf(state.getScheduler().getNextSequence()));

        List<Schedule> schedules = state.getSchedules();
        StringBuilder ids = new StringBuilder();
        for (Schedule s : schedules) {
            if (ids.length() > 0) {
                ids.append(",");
            }
            ids.append(s.getId());

            String prefix = "schedule." + s.getId() + ".";
            props.setProperty(prefix + "name", s.getName());
            props.setProperty(prefix + "applianceId", s.getApplianceId());
            props.setProperty(prefix + "action", s.getAction().name());
            props.setProperty(prefix + "hour24", String.valueOf(s.getHour24()));
            props.setProperty(prefix + "minute", String.valueOf(s.getMinute()));
            props.setProperty(prefix + "enabled", String.valueOf(s.isEnabled()));
            props.setProperty(prefix + "repeat", s.getRepeat().name());
            props.setProperty(prefix + "completed", String.valueOf(s.isCompleted()));
            if (s.getLastExecutedDateKey() != null) {
                props.setProperty(prefix + "lastExecutedDateKey", s.getLastExecutedDateKey());
            }
            if (s.getOptionalNote() != null) {
                props.setProperty(prefix + "note", s.getOptionalNote());
            }

            StringBuilder days = new StringBuilder();
            for (DayOfWeek dow : s.getWeekdays()) {
                if (days.length() > 0) {
                    days.append(",");
                }
                days.append(dow.name());
            }
            props.setProperty(prefix + "weekdays", days.toString());
        }
        props.setProperty("schedule.ids", ids.toString());

        writePropertiesSafely(getSchedulesFile(), props, "Smart Home Simulator - Scheduled Operations");
    }

    public synchronized void saveEnergyHistory(SmartHomeState state) {
        if (state == null || !ensureStorageReady()) {
            return;
        }
        Properties props = new Properties();
        props.setProperty("schema.version", "1");
        props.setProperty("energy.totalKwh", String.valueOf(state.getTotalEnergyKwh()));
        props.setProperty("energy.estimatedCost", String.valueOf(state.getEstimatedCost()));
        props.setProperty("energy.lastSavedMillis", String.valueOf(System.currentTimeMillis()));

        for (Appliance a : state.getManager().getAppliances()) {
            props.setProperty("energy.appliance." + a.getId() + ".kwh", String.valueOf(a.getEnergyConsumptionKwh()));
            props.setProperty("energy.appliance." + a.getId() + ".seconds", String.valueOf(a.getOperatingDurationSeconds()));
        }

        List<EnergyPoint> series = state.getHourlyEnergy();
        props.setProperty("energy.series.count", String.valueOf(series.size()));
        for (int i = 0; i < series.size(); i++) {
            EnergyPoint pt = series.get(i);
            String prefix = "energy.series." + i + ".";
            props.setProperty(prefix + "label", pt.getTimeLabel());
            props.setProperty(prefix + "kwh", String.valueOf(pt.getKwh()));
            props.setProperty(prefix + "showAxis", String.valueOf(pt.isShowAxisLabel()));
        }

        writePropertiesSafely(getEnergyHistoryFile(), props, "Smart Home Simulator - Energy Monitoring History");
    }

    private boolean ensureStorageReady() {
        if (!storageAvailable) {
            return initializeStorage();
        }
        return true;
    }

    private boolean isNonEmptyFile(Path file) {
        try {
            return Files.exists(file) && Files.isRegularFile(file) && Files.size(file) > 0;
        } catch (IOException ex) {
            return false;
        }
    }

    private Properties loadPropertiesSafely(Path file, String label) {
        Properties props = new Properties();
        if (!Files.exists(file)) {
            return props;
        }
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(file.toFile()), StandardCharsets.UTF_8))) {
            props.load(reader);
            return props;
        } catch (Exception ex) {
            // Preserve the corrupted file on disk (do not delete it silently)
            addWarning("Recovered from corrupted " + label + " file (" + file.getFileName() + "): using safe defaults.");
            Path backup = Paths.get(file.toString() + ".bak");
            if (Files.exists(backup)) {
                Properties backupProps = new Properties();
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(new FileInputStream(backup.toFile()), StandardCharsets.UTF_8))) {
                    backupProps.load(br);
                    return backupProps;
                } catch (Exception ignored) {
                }
            }
            return new Properties();
        }
    }

    private void writePropertiesSafely(Path target, Properties props, String comments) {
        Path tmp = Paths.get(target.toString() + ".tmp");
        Path bak = Paths.get(target.toString() + ".bak");
        try {
            Files.createDirectories(storageDirectory);
            try (BufferedWriter writer = new BufferedWriter(
                    new OutputStreamWriter(new FileOutputStream(tmp.toFile()), StandardCharsets.UTF_8))) {
                props.store(writer, comments);
                writer.flush();
            }
            if (Files.exists(target)) {
                try {
                    Files.copy(target, bak, StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException ignored) {
                }
            }
            try {
                Files.move(tmp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (Exception ex) {
            addWarning("Unable to save " + target.getFileName() + ": " + ex.getMessage());
        } finally {
            try {
                Files.deleteIfExists(tmp);
            } catch (IOException ignored) {
            }
        }
    }

    private boolean parseBoolean(String raw, boolean fallback) {
        if (raw == null) {
            return fallback;
        }
        if ("true".equalsIgnoreCase(raw.trim())) {
            return true;
        }
        if ("false".equalsIgnoreCase(raw.trim())) {
            return false;
        }
        return fallback;
    }

    private int parseIntInRange(String raw, int fallback, int min, int max, String fieldLabel) {
        if (raw == null || raw.trim().isEmpty()) {
            return fallback;
        }
        try {
            int val = Integer.parseInt(raw.trim());
            if (val < min || val > max) {
                if (fieldLabel != null) {
                    addWarning("Out-of-range saved " + fieldLabel + " (" + val + "); using " + fallback + ".");
                }
                return fallback;
            }
            return val;
        } catch (NumberFormatException ex) {
            if (fieldLabel != null) {
                addWarning("Invalid saved " + fieldLabel + " ('" + raw + "'); using " + fallback + ".");
            }
            return fallback;
        }
    }

    private int parseIntStrict(String raw, int min, int max, String fieldLabel) throws InvalidSettingException {
        if (raw == null || raw.trim().isEmpty()) {
            throw new InvalidSettingException("Missing " + fieldLabel);
        }
        try {
            int val = Integer.parseInt(raw.trim());
            if (val < min || val > max) {
                throw new InvalidSettingException("Out of range " + fieldLabel + ": " + val);
            }
            return val;
        } catch (NumberFormatException ex) {
            throw new InvalidSettingException("Invalid " + fieldLabel + ": " + raw);
        }
    }

    private long parseNonNegativeLong(String raw, long fallback) {
        if (raw == null || raw.trim().isEmpty()) {
            return fallback;
        }
        try {
            long v = Long.parseLong(raw.trim());
            return v >= 0L ? v : fallback;
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private long parseLongOrDefault(String raw, long fallback) {
        if (raw == null || raw.trim().isEmpty()) {
            return fallback;
        }
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private double parsePositiveDouble(String raw, double fallback, double min, double max, String fieldLabel) {
        if (raw == null || raw.trim().isEmpty()) {
            return fallback;
        }
        try {
            double val = Double.parseDouble(raw.trim());
            if (Double.isNaN(val) || Double.isInfinite(val) || val < min || val > max) {
                if (fieldLabel != null) {
                    addWarning("Invalid saved " + fieldLabel + " (" + raw + "); using " + fallback + ".");
                }
                return fallback;
            }
            return val;
        } catch (NumberFormatException ex) {
            if (fieldLabel != null) {
                addWarning("Corrupted saved " + fieldLabel + " ('" + raw + "'); using " + fallback + ".");
            }
            return fallback;
        }
    }

    private double parseNonNegativeDouble(String raw, double fallback, double max, String fieldLabel) {
        if (raw == null || raw.trim().isEmpty()) {
            return fallback;
        }
        try {
            double val = Double.parseDouble(raw.trim());
            if (Double.isNaN(val) || Double.isInfinite(val) || val < 0.0 || val > max) {
                if (fieldLabel != null) {
                    addWarning("Invalid saved " + fieldLabel + " (" + raw + "); using " + fallback + ".");
                }
                return fallback;
            }
            return val;
        } catch (NumberFormatException ex) {
            if (fieldLabel != null) {
                addWarning("Corrupted saved " + fieldLabel + " ('" + raw + "'); using " + fallback + ".");
            }
            return fallback;
        }
    }

    private <E extends Enum<E>> E parseEnum(Class<E> enumClass, String raw, E fallback, String fieldLabel) {
        if (raw == null || raw.trim().isEmpty()) {
            return fallback;
        }
        try {
            return Enum.valueOf(enumClass, raw.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            if (fieldLabel != null) {
                addWarning("Invalid saved " + fieldLabel + " ('" + raw + "'); using " + fallback + ".");
            }
            return fallback;
        }
    }

    private <E extends Enum<E>> E parseEnumStrict(Class<E> enumClass, String raw, String fieldLabel)
            throws InvalidSettingException {
        if (raw == null || raw.trim().isEmpty()) {
            throw new InvalidSettingException("Missing " + fieldLabel);
        }
        try {
            return Enum.valueOf(enumClass, raw.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new InvalidSettingException("Invalid " + fieldLabel + ": " + raw);
        }
    }
}
