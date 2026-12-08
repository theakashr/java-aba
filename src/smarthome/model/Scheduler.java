package smarthome.model;

import java.text.SimpleDateFormat;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Central Smart Home scheduling engine managing structured Schedule records,
 * validation, CRUD operations, deterministic clock evaluation, and diagnostics logging.
 */
public class Scheduler {

    public interface ExecutionListener {
        void onScheduleExecuted(Schedule schedule, Appliance appliance, String message);
    }

    private final List<Schedule> schedules = new ArrayList<Schedule>();
    private final List<String> executionLog = new ArrayList<String>();
    private final List<String> diagnosticLog = new ArrayList<String>();
    private ExecutionListener executionListener;
    private String lastExecutionBanner = "";
    private int nextSequence = 1;
    private Calendar lastEvaluatedClock;
    private String lastLoggedMinuteKey = "";
    private boolean consoleDiagnosticsEnabled = true;

    public Scheduler() {
    }

    public synchronized boolean isConsoleDiagnosticsEnabled() {
        return consoleDiagnosticsEnabled;
    }

    public synchronized void setConsoleDiagnosticsEnabled(boolean enabled) {
        this.consoleDiagnosticsEnabled = enabled;
    }

    public synchronized List<String> getDiagnosticLog() {
        return Collections.unmodifiableList(new ArrayList<String>(diagnosticLog));
    }

    private void recordDiagnostic(String entry, boolean printToConsole) {
        diagnosticLog.add(0, entry);
        if (diagnosticLog.size() > 120) {
            diagnosticLog.remove(diagnosticLog.size() - 1);
        }
        if (printToConsole && consoleDiagnosticsEnabled) {
            System.out.println("[Scheduler] " + entry);
        }
    }

    public synchronized int getNextSequence() {
        return nextSequence;
    }

    public synchronized void setNextSequence(int nextSequence) {
        if (nextSequence > this.nextSequence) {
            this.nextSequence = nextSequence;
        }
    }

    public synchronized void setExecutionListener(ExecutionListener executionListener) {
        this.executionListener = executionListener;
    }

    public synchronized void addSchedule(Schedule schedule) throws InvalidSettingException {
        if (schedule == null) {
            throw new InvalidSettingException("Schedule cannot be null.");
        }
        if (findById(schedule.getId()) != null) {
            throw new InvalidSettingException("A schedule with ID '" + schedule.getId() + "' already exists.");
        }
        schedules.add(schedule);
        lastLoggedMinuteKey = "";
        recordDiagnostic("Added schedule '" + schedule.getName() + "' (" + schedule.getId()
                + ") -> appliance=" + schedule.getApplianceId() + " action=" + schedule.getAction().name()
                + " at " + schedule.getFormattedTime() + " [" + schedule.getRepeatSummary() + ", enabled=" + schedule.isEnabled() + "]", false);
    }

    public synchronized Schedule createSchedule(String name, String applianceId, ScheduleAction action,
                                                int hour24, int minute, ScheduleRepeat repeat,
                                                Set<DayOfWeek> weekdays, boolean enabled)
            throws InvalidSettingException {
        return createSchedule(name, applianceId, action, hour24, minute, repeat, weekdays, enabled, null);
    }

    public synchronized Schedule createSchedule(String name, String applianceId, ScheduleAction action,
                                                int hour24, int minute, ScheduleRepeat repeat,
                                                Set<DayOfWeek> weekdays, boolean enabled, String optionalNote)
            throws InvalidSettingException {
        String id;
        do {
            id = "sch-" + (nextSequence++);
        } while (findById(id) != null);

        Schedule created = new Schedule(id, name, applianceId, action, hour24, minute, repeat, weekdays, enabled, optionalNote);
        schedules.add(created);
        lastLoggedMinuteKey = "";
        boolean userInteractive = optionalNote == null;
        recordDiagnostic("Saved schedule '" + created.getName() + "' (" + created.getId()
                + ") -> appliance=" + created.getApplianceId() + " action=" + created.getAction().name()
                + " at " + created.getFormattedTime() + " [" + created.getRepeatSummary() + ", enabled=" + created.isEnabled() + "]", userInteractive);
        return created;
    }

    public synchronized void editSchedule(String id, String name, String applianceId, ScheduleAction action,
                                          int hour24, int minute, ScheduleRepeat repeat,
                                          Set<DayOfWeek> weekdays, boolean enabled)
            throws InvalidSettingException {
        Schedule target = requireById(id);
        target.update(name, applianceId, action, hour24, minute, repeat, weekdays, enabled, null);
        lastLoggedMinuteKey = "";
        recordDiagnostic("Updated schedule '" + target.getName() + "' (" + target.getId()
                + ") -> appliance=" + target.getApplianceId() + " action=" + target.getAction().name()
                + " at " + target.getFormattedTime() + " [" + target.getRepeatSummary() + ", enabled=" + target.isEnabled() + "]", true);
    }

    public synchronized void deleteSchedule(String id) throws InvalidSettingException {
        Schedule target = requireById(id);
        schedules.remove(target);
        lastLoggedMinuteKey = "";
    }

    public synchronized void enableSchedule(String id) throws InvalidSettingException {
        Schedule target = requireById(id);
        target.setEnabled(true);
        lastLoggedMinuteKey = "";
        recordDiagnostic("Enabled schedule '" + target.getName() + "' (" + id + ")", true);
    }

    public synchronized void disableSchedule(String id) throws InvalidSettingException {
        Schedule target = requireById(id);
        target.setEnabled(false);
        lastLoggedMinuteKey = "";
        recordDiagnostic("Disabled schedule '" + target.getName() + "' (" + id + ")", true);
    }

    public synchronized void toggleSchedule(String id) throws InvalidSettingException {
        Schedule target = requireById(id);
        target.setEnabled(!target.isEnabled());
        lastLoggedMinuteKey = "";
        recordDiagnostic("Toggled schedule '" + target.getName() + "' (" + id + ") enabled=" + target.isEnabled(), true);
    }

    public synchronized void resetCompletedSchedule(String id) throws InvalidSettingException {
        Schedule target = requireById(id);
        target.resetCompletion();
        target.setEnabled(true);
        lastLoggedMinuteKey = "";
        recordDiagnostic("Re-armed ONCE schedule '" + target.getName() + "' (" + id + ")", true);
    }

    public synchronized Schedule findById(String id) {
        if (id == null) {
            return null;
        }
        for (Schedule s : schedules) {
            if (s.getId().equals(id)) {
                return s;
            }
        }
        return null;
    }

    public synchronized Schedule requireById(String id) throws InvalidSettingException {
        Schedule found = findById(id);
        if (found == null) {
            throw new InvalidSettingException("Schedule not found: " + id);
        }
        return found;
    }

    public synchronized List<Schedule> getSchedules() {
        return Collections.unmodifiableList(new ArrayList<Schedule>(schedules));
    }

    public synchronized List<Schedule> getEnabledSchedules() {
        List<Schedule> result = new ArrayList<Schedule>();
        for (Schedule s : schedules) {
            if (s.isEnabled()) {
                result.add(s);
            }
        }
        return Collections.unmodifiableList(result);
    }

    public synchronized String getLastExecutionBanner() {
        return lastExecutionBanner;
    }

    public synchronized List<String> getExecutionLog() {
        return Collections.unmodifiableList(new ArrayList<String>(executionLog));
    }

    /**
     * Synchronizes the internal minute cursor to a starting clock without executing past schedules.
     */
    public synchronized void syncClockBaseline(Calendar currentSimClock) {
        if (currentSimClock != null) {
            this.lastEvaluatedClock = truncateToMinute(currentSimClock);
            this.lastLoggedMinuteKey = "";
            recordDiagnostic("Clock baseline synced to " + formatClockStamp(this.lastEvaluatedClock), false);
        }
    }

    /**
     * Evaluates every minute elapsed between the previous check and currentSimClock,
     * executing matching schedules deterministically without duplicate triggers.
     */
    public synchronized int evaluate(Calendar currentSimClock, SmartHomeManager manager) {
        if (currentSimClock == null || manager == null) {
            return 0;
        }
        Calendar targetMin = truncateToMinute(currentSimClock);
        String targetMinuteKey = formatDateTimeKey(targetMin);

        if (lastEvaluatedClock == null) {
            lastEvaluatedClock = (Calendar) targetMin.clone();
            int count = evaluateSingleMinute(targetMin, manager, true);
            lastLoggedMinuteKey = targetMinuteKey;
            return count;
        }

        if (targetMin.before(lastEvaluatedClock)) {
            recordDiagnostic("Clock moved backwards (" + formatClockStamp(lastEvaluatedClock)
                    + " -> " + formatClockStamp(targetMin) + "); resetting baseline and evaluating target minute.", true);
            lastEvaluatedClock = (Calendar) targetMin.clone();
            int count = evaluateSingleMinute(targetMin, manager, true);
            lastLoggedMinuteKey = targetMinuteKey;
            return count;
        }

        int executedCount = 0;
        Calendar cursor = (Calendar) lastEvaluatedClock.clone();
        // If still within the same minute as last check, check for any newly added/enabled schedule
        if (cursor.equals(targetMin)) {
            boolean firstCheckThisMinute = !targetMinuteKey.equals(lastLoggedMinuteKey);
            executedCount += evaluateSingleMinute(cursor, manager, firstCheckThisMinute && !schedules.isEmpty());
            lastLoggedMinuteKey = targetMinuteKey;
        } else {
            long diffMinutes = (targetMin.getTimeInMillis() - cursor.getTimeInMillis()) / 60000L;
            if (diffMinutes > 10080L) {
                recordDiagnostic("Large clock jump detected (" + diffMinutes + " min: "
                        + formatClockStamp(cursor) + " -> " + formatClockStamp(targetMin)
                        + "); syncing baseline to target minute.", true);
                lastEvaluatedClock = (Calendar) targetMin.clone();
                executedCount += evaluateSingleMinute(targetMin, manager, true);
                lastLoggedMinuteKey = targetMinuteKey;
                return executedCount;
            }

            boolean logEachMinuteSkips = diffMinutes <= 3 && !schedules.isEmpty();
            if (diffMinutes > 3 && !schedules.isEmpty()) {
                recordDiagnostic("Evaluating multi-minute jump (" + diffMinutes + " min: "
                        + formatClockStamp(cursor) + " -> " + formatClockStamp(targetMin) + ")", false);
            }
            int steps = 0;
            while (cursor.before(targetMin) && steps < 10080) {
                cursor.add(Calendar.MINUTE, 1);
                executedCount += evaluateSingleMinute(cursor, manager, logEachMinuteSkips);
                steps++;
            }
            lastEvaluatedClock = (Calendar) targetMin.clone();
            lastLoggedMinuteKey = targetMinuteKey;
        }
        return executedCount;
    }

    private int evaluateSingleMinute(Calendar simMinuteCal, SmartHomeManager manager, boolean logSkips) {
        String dateKey = formatDateKey(simMinuteCal);
        String clockStamp = formatClockStamp(simMinuteCal);
        DayOfWeek dayOfWeek = toDayOfWeek(simMinuteCal.get(Calendar.DAY_OF_WEEK));
        int hour24 = simMinuteCal.get(Calendar.HOUR_OF_DAY);
        int minute = simMinuteCal.get(Calendar.MINUTE);
        long simSec = manager.getEnergyMonitor().getElapsedSimulationSeconds();

        int triggered = 0;
        for (Schedule schedule : new ArrayList<Schedule>(schedules)) {
            String skipReason = schedule.diagnoseSkipReason(dateKey, dayOfWeek, hour24, minute);
            if (skipReason != null) {
                boolean atScheduledMinute = (schedule.getHour24() == hour24 && schedule.getMinute() == minute);
                if (logSkips) {
                    boolean meaningfulConsoleSkip = atScheduledMinute && !skipReason.startsWith("Already executed");
                    recordDiagnostic(String.format(
                            "Clock=%s | Schedule='%s' | Scheduled=%s (%s) | Enabled=%s | Matched=false | Attempted=false | ApplianceId=%s | Found=N/A | Action=%s | Result=SKIPPED | Reason=%s",
                            clockStamp, schedule.getName(), schedule.getFormattedTime(), schedule.getRepeatSummary(),
                            schedule.isEnabled(), schedule.getApplianceId(), schedule.getAction().name(), skipReason),
                            meaningfulConsoleSkip);
                }
                continue;
            }

            Appliance target = manager.findById(schedule.getApplianceId());
            if (target == null) {
                schedule.markExecuted(dateKey);
                String warnMsg = String.format("%s: Appliance '%s' not found (%s)",
                        schedule.getName(), schedule.getApplianceId(), schedule.getFormattedTime());
                lastExecutionBanner = warnMsg;
                executionLog.add(0, warnMsg);
                if (executionLog.size() > 25) {
                    executionLog.remove(executionLog.size() - 1);
                }
                recordDiagnostic(String.format(
                        "Clock=%s | Schedule='%s' | Scheduled=%s | Enabled=%s | Matched=true | Attempted=true | ApplianceId=%s | Found=false | Action=%s | Result=FAILED | Reason=Target appliance ID not found",
                        clockStamp, schedule.getName(), schedule.getFormattedTime(),
                        schedule.isEnabled(), schedule.getApplianceId(), schedule.getAction().name()),
                        true);
                continue;
            }

            if (schedule.getAction() == ScheduleAction.ON) {
                target.turnOn(simSec);
            } else {
                target.turnOff(simSec);
            }
            schedule.markExecuted(dateKey);
            triggered++;

            String stateLabel = target.isOn() ? "ON" : "OFF";
            String msg = String.format("%s: %s turned %s (%s)",
                    schedule.getName(),
                    target.getName(),
                    schedule.getAction() == ScheduleAction.ON ? "ON" : "OFF",
                    schedule.getFormattedTime());
            lastExecutionBanner = msg;
            executionLog.add(0, msg);
            if (executionLog.size() > 25) {
                executionLog.remove(executionLog.size() - 1);
            }
            recordDiagnostic(String.format(
                    "Clock=%s | Schedule='%s' | Scheduled=%s | Enabled=%s | Matched=true | Attempted=true | ApplianceId=%s | Found=true | Action=%s | Result=SUCCESS (Appliance=%s, %.0f W) | Reason=None",
                    clockStamp, schedule.getName(), schedule.getFormattedTime(),
                    schedule.isEnabled(), schedule.getApplianceId(), schedule.getAction().name(),
                    stateLabel, target.getCurrentPowerWatts()),
                    true);
            if (executionListener != null) {
                executionListener.onScheduleExecuted(schedule, target, msg);
            }
        }
        return triggered;
    }

    private static String formatDateTimeKey(Calendar cal) {
        return String.format(Locale.ENGLISH, "%04d-%02d-%02d %02d:%02d",
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH),
                cal.get(Calendar.HOUR_OF_DAY),
                cal.get(Calendar.MINUTE));
    }

    public static String formatClockStamp(Calendar cal) {
        return new SimpleDateFormat("EEE, MMM dd, yyyy h:mm a", Locale.ENGLISH).format(cal.getTime());
    }

    public static Calendar truncateToMinute(Calendar cal) {
        Calendar copy = (Calendar) cal.clone();
        copy.set(Calendar.SECOND, 0);
        copy.set(Calendar.MILLISECOND, 0);
        return copy;
    }

    public static String formatDateKey(Calendar cal) {
        return String.format(Locale.ENGLISH, "%04d-%02d-%02d",
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH));
    }

    public static DayOfWeek toDayOfWeek(int calendarDayOfWeek) {
        switch (calendarDayOfWeek) {
            case Calendar.MONDAY: return DayOfWeek.MONDAY;
            case Calendar.TUESDAY: return DayOfWeek.TUESDAY;
            case Calendar.WEDNESDAY: return DayOfWeek.WEDNESDAY;
            case Calendar.THURSDAY: return DayOfWeek.THURSDAY;
            case Calendar.FRIDAY: return DayOfWeek.FRIDAY;
            case Calendar.SATURDAY: return DayOfWeek.SATURDAY;
            case Calendar.SUNDAY:
            default:
                return DayOfWeek.SUNDAY;
        }
    }
}
