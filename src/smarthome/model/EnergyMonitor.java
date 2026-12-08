package smarthome.model;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Simulated energy monitoring, electricity tariff (₹/kWh), cost estimation,
 * and simulation clock engine.
 *
 * Formulas used:
 *   Energy (kWh) = Power (W) * Operating Time (hours) / 1000
 *   Estimated Cost = Total Energy (kWh) * Electricity Tariff (per kWh)
 *
 * All values represent software-simulated estimates rather than real electrical meter readings.
 */
public class EnergyMonitor {

    public static final double DEFAULT_TARIFF_INR = 12.0;
    public static final double MAX_TARIFF_INR = 500.0;

    public static class EnergyPoint {
        private final String timeLabel;
        private final double kwh;
        private final boolean showAxisLabel;

        public EnergyPoint(String timeLabel, double kwh, boolean showAxisLabel) {
            this.timeLabel = timeLabel;
            this.kwh = kwh;
            this.showAxisLabel = showAxisLabel;
        }

        public String getTimeLabel() {
            return timeLabel;
        }

        public double getKwh() {
            return kwh;
        }

        public boolean isShowAxisLabel() {
            return showAxisLabel;
        }
    }

    private long elapsedSimulationSeconds = 0L;
    private final Calendar simulationClock;
    private double tariffPerKwh = DEFAULT_TARIFF_INR;
    private String currencySymbol = "₹";
    private final List<EnergyPoint> simulationSeries = new ArrayList<EnergyPoint>();
    private double lastSnapshotEnergyKwh = 0.0;
    private int lastSnapshotHour = -1;

    public EnergyMonitor() {
        this.simulationClock = Calendar.getInstance();
        resetClockToMorningStart();
    }

    public synchronized void resetClockToMorningStart() {
        this.simulationClock.set(2025, Calendar.APRIL, 27, 6, 0, 0);
        this.simulationClock.set(Calendar.MILLISECOND, 0);
        this.elapsedSimulationSeconds = 0L;
        this.lastSnapshotEnergyKwh = 0.0;
        this.lastSnapshotHour = 6;
        this.simulationSeries.clear();
        this.simulationSeries.add(new EnergyPoint("6AM", 0.0, true));
    }

    public synchronized void resetClockToCurrentDefault() {
        this.simulationClock.set(2025, Calendar.APRIL, 27, 10, 24, 0);
        this.simulationClock.set(Calendar.MILLISECOND, 0);
        this.elapsedSimulationSeconds = 0L;
        this.lastSnapshotEnergyKwh = 0.0;
        this.lastSnapshotHour = 10;
        this.simulationSeries.clear();
        this.simulationSeries.add(new EnergyPoint("10:24AM", 0.0, true));
    }

    /**
     * Core energy calculation formula:
     * Energy (kWh) = Power (W) * Operating Time (hours) / 1000.
     */
    public static double calculateEnergyKwh(double powerWatts, double operatingHours) {
        if (powerWatts <= 0.0 || operatingHours <= 0.0) {
            return 0.0;
        }
        return (powerWatts * operatingHours) / 1000.0;
    }

    /**
     * Records the current cumulative simulation energy snapshot at the current simulated clock time.
     * Used during simulated timeline stepping so chart data strictly reflects calculated energy.
     */
    public synchronized void recordTimelineSnapshot(List<Appliance> appliances, boolean showAxisLabel) {
        double currentTotal = getTotalEnergyKwh(appliances);
        String label = formatAxisLabel(simulationClock);
        if (simulationSeries.size() >= 14) {
            simulationSeries.remove(0);
        }
        simulationSeries.add(new EnergyPoint(label, round3(currentTotal), showAxisLabel));
        lastSnapshotEnergyKwh = currentTotal;
        lastSnapshotHour = simulationClock.get(Calendar.HOUR_OF_DAY);
    }

    /**
     * Advances simulation clock and accumulates appliance energy without adding
     * intermediate chart snapshots (useful for deterministic baseline replay).
     */
    public synchronized void advanceClockAndAccumulate(List<Appliance> appliances, double deltaSeconds) {
        if (deltaSeconds <= 0.0) {
            return;
        }
        long addWholeSec = Math.round(deltaSeconds);
        elapsedSimulationSeconds += addWholeSec;
        simulationClock.add(Calendar.SECOND, (int) addWholeSec);

        for (Appliance appliance : appliances) {
            appliance.accumulateSimulationTime(deltaSeconds);
        }
    }

    /**
     * Advances simulation clock by deltaSeconds, accumulates operating duration
     * and energy exclusively for appliances currently in the ON state, and updates the chart series.
     */
    public synchronized void advanceSimulation(List<Appliance> appliances, double deltaSeconds) {
        if (deltaSeconds <= 0.0) {
            return;
        }
        advanceClockAndAccumulate(appliances, deltaSeconds);

        double currentTotal = getTotalEnergyKwh(appliances);
        int currentHour = simulationClock.get(Calendar.HOUR_OF_DAY);

        if (simulationSeries.isEmpty()) {
            simulationSeries.add(new EnergyPoint(formatAxisLabel(simulationClock), round3(currentTotal), true));
            lastSnapshotEnergyKwh = currentTotal;
            lastSnapshotHour = currentHour;
        } else {
            int lastIdx = simulationSeries.size() - 1;
            if (currentHour != lastSnapshotHour || Math.abs(currentTotal - lastSnapshotEnergyKwh) >= 0.12) {
                if (simulationSeries.size() >= 14) {
                    simulationSeries.remove(0);
                }
                simulationSeries.add(new EnergyPoint(formatAxisLabel(simulationClock), round3(currentTotal), true));
                lastSnapshotHour = currentHour;
                lastSnapshotEnergyKwh = currentTotal;
            } else {
                EnergyPoint prev = simulationSeries.get(lastIdx);
                simulationSeries.set(lastIdx, new EnergyPoint(formatAxisLabel(simulationClock), round3(currentTotal), prev.isShowAxisLabel()));
            }
        }
    }

    private static String formatAxisLabel(Calendar cal) {
        int min = cal.get(Calendar.MINUTE);
        if (min == 0) {
            return new SimpleDateFormat("ha", Locale.ENGLISH).format(cal.getTime());
        }
        return new SimpleDateFormat("h:mma", Locale.ENGLISH).format(cal.getTime());
    }

    public synchronized long getElapsedSimulationSeconds() {
        return elapsedSimulationSeconds;
    }

    public synchronized void setElapsedSimulationSeconds(long elapsedSimulationSeconds) {
        if (elapsedSimulationSeconds >= 0L) {
            this.elapsedSimulationSeconds = elapsedSimulationSeconds;
        }
    }

    public synchronized void restoreSeries(List<EnergyPoint> restoredPoints, List<Appliance> appliances) {
        simulationSeries.clear();
        if (restoredPoints != null && !restoredPoints.isEmpty()) {
            for (EnergyPoint p : restoredPoints) {
                if (p != null && p.getTimeLabel() != null && p.getKwh() >= 0.0) {
                    simulationSeries.add(p);
                }
            }
        }
        if (simulationSeries.isEmpty()) {
            double total = getTotalEnergyKwh(appliances);
            simulationSeries.add(new EnergyPoint(formatAxisLabel(simulationClock), round3(total), true));
        }
        EnergyPoint last = simulationSeries.get(simulationSeries.size() - 1);
        lastSnapshotEnergyKwh = last.getKwh();
        lastSnapshotHour = simulationClock.get(Calendar.HOUR_OF_DAY);
    }

    public synchronized String getSimulatedDateString() {
        return new SimpleDateFormat("MMM dd, yyyy", Locale.ENGLISH).format(simulationClock.getTime());
    }

    public synchronized String getSimulatedTimeString() {
        return new SimpleDateFormat("h:mm a", Locale.ENGLISH).format(simulationClock.getTime());
    }

    public synchronized Calendar getSimulationClockCopy() {
        return (Calendar) simulationClock.clone();
    }

    public synchronized void setSimulationDateTime(int year, int month1Based, int dayOfMonth, int hour24, int minute)
            throws InvalidSettingException {
        if (year < 1970 || year > 2100 || hour24 < 0 || hour24 > 23 || minute < 0 || minute > 59
                || month1Based < 1 || month1Based > 12 || dayOfMonth < 1) {
            throw new InvalidSettingException("Invalid simulation date/time parameters.");
        }
        Calendar probe = Calendar.getInstance();
        probe.set(year, month1Based - 1, 1, 0, 0, 0);
        int maxDay = probe.getActualMaximum(Calendar.DAY_OF_MONTH);
        if (dayOfMonth > maxDay) {
            throw new InvalidSettingException("Day " + dayOfMonth + " is invalid for month " + month1Based + ".");
        }
        simulationClock.set(year, month1Based - 1, dayOfMonth, hour24, minute, 0);
        simulationClock.set(Calendar.MILLISECOND, 0);
    }

    public synchronized double getTotalEnergyKwh(List<Appliance> appliances) {
        double sum = 0.0;
        for (Appliance appliance : appliances) {
            double kwh = appliance.getEnergyConsumptionKwh();
            if (kwh > 0.0) {
                sum += kwh;
            }
        }
        return sum;
    }

    public synchronized double getTotalActiveWatts(List<Appliance> appliances) {
        double sum = 0.0;
        for (Appliance appliance : appliances) {
            sum += appliance.getCurrentPowerWatts();
        }
        return sum;
    }

    /**
     * Computes total accumulated energy (kWh) grouped by appliance type (Light, Fan, Air Conditioner).
     */
    public synchronized Map<String, Double> getEnergyBreakdownByType(List<Appliance> appliances) {
        Map<String, Double> map = new LinkedHashMap<String, Double>();
        map.put("Light", 0.0);
        map.put("Fan", 0.0);
        map.put("Air Conditioner", 0.0);
        for (Appliance appliance : appliances) {
            String key = appliance.getApplianceType();
            Double prev = map.get(key);
            double updated = (prev == null ? 0.0 : prev) + Math.max(0.0, appliance.getEnergyConsumptionKwh());
            map.put(key, updated);
        }
        return map;
    }

    public synchronized double getEnergyForType(List<Appliance> appliances, Class<? extends Appliance> type) {
        double sum = 0.0;
        for (Appliance appliance : appliances) {
            if (type.isInstance(appliance)) {
                sum += Math.max(0.0, appliance.getEnergyConsumptionKwh());
            }
        }
        return sum;
    }

    public synchronized double getContributionPercentage(List<Appliance> appliances, Class<? extends Appliance> type) {
        double total = getTotalEnergyKwh(appliances);
        if (total <= 1e-9) {
            return 0.0;
        }
        return (getEnergyForType(appliances, type) / total) * 100.0;
    }

    public synchronized List<EnergyPoint> getSimulationSeries() {
        return Collections.unmodifiableList(new ArrayList<EnergyPoint>(simulationSeries));
    }

    public synchronized double getRatePerKwh() {
        return tariffPerKwh;
    }

    public synchronized void setRatePerKwh(double tariffPerKwh) throws InvalidSettingException {
        if (Double.isNaN(tariffPerKwh) || Double.isInfinite(tariffPerKwh)) {
            throw new InvalidSettingException("Electricity tariff must be a valid finite number.");
        }
        if (tariffPerKwh < 0.0) {
            throw new InvalidSettingException(
                    "Electricity tariff cannot be negative. Previous tariff ("
                            + getFormattedTariff() + ") retained.");
        }
        if (tariffPerKwh > MAX_TARIFF_INR) {
            throw new InvalidSettingException(
                    "Electricity tariff exceeds the maximum allowed limit of "
                            + currencySymbol + String.format("%.2f", MAX_TARIFF_INR)
                            + "/kWh. Previous tariff (" + getFormattedTariff() + ") retained.");
        }
        this.tariffPerKwh = tariffPerKwh;
    }

    public synchronized String getCurrencySymbol() {
        return currencySymbol;
    }

    public synchronized void setCurrencySymbol(String currencySymbol) {
        if (currencySymbol != null && !currencySymbol.trim().isEmpty()) {
            this.currencySymbol = currencySymbol.trim();
        }
    }

    public synchronized String getFormattedTariff() {
        if (Math.abs(tariffPerKwh - Math.rint(tariffPerKwh)) < 1e-6) {
            return String.format("%s%.0f/kWh", currencySymbol, tariffPerKwh);
        }
        return String.format("%s%.2f/kWh", currencySymbol, tariffPerKwh);
    }

    /**
     * Core cost formula: Estimated Cost = Total Energy (kWh) * Electricity Tariff.
     */
    public synchronized double getEstimatedCost(List<Appliance> appliances) {
        return Math.max(0.0, getTotalEnergyKwh(appliances)) * tariffPerKwh;
    }

    public synchronized String getFormattedEstimatedCost(List<Appliance> appliances) {
        return String.format("%s%.2f", currencySymbol, getEstimatedCost(appliances));
    }

    private static double round3(double v) {
        return Math.round(v * 1000.0) / 1000.0;
    }
}
