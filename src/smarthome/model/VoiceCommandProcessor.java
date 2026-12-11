package smarthome.model;

import smarthome.model.SmartHomeState.NavSection;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Natural-language intent parser and executor for Jarvis-style voice and text commands.
 * Supports optional/required wake-word prefixes (e.g. "Jarvis turn on the light"),
 * resilient STT phrasing (including "turn of the fan"), conversational status replies,
 * and dynamic matching of custom registered appliances.
 */
public final class VoiceCommandProcessor {

    public static final String DEFAULT_ASSISTANT_NAME = "Nova";
    private static final Pattern NUMBER_PATTERN = Pattern.compile("\\b(\\d{1,2})\\b");
    private static final Pattern RENAME_PATTERN = Pattern.compile(
            "^(?:change your name to|rename yourself to|rename assistant to|set your name to|set assistant name to|call you|your name is)\\s+([a-z][a-z0-9]{1,19})$");

    private VoiceCommandProcessor() {
    }

    public static VoiceCommandResult process(SmartHomeState state, String rawCommand) {
        String name = state != null ? state.getAssistantName() : DEFAULT_ASSISTANT_NAME;
        return process(state, rawCommand, name, false);
    }

    /**
     * Parses and executes a voice or typed command against SmartHomeState,
     * optionally requiring the wake word (e.g., "Jarvis") to precede the command.
     */
    public static VoiceCommandResult process(SmartHomeState state,
                                             String rawCommand,
                                             String assistantName,
                                             boolean requireWakeWord) {
        if (state == null) {
            return VoiceCommandResult.unrecognized(rawCommand, "SmartHomeState is unavailable.");
        }
        if (rawCommand == null || rawCommand.trim().isEmpty()) {
            return VoiceCommandResult.unrecognized("", "No command heard. Try: \"Jarvis, turn on the light\".");
        }

        String wakeName = (assistantName == null || assistantName.trim().isEmpty())
                ? DEFAULT_ASSISTANT_NAME.toLowerCase(Locale.ENGLISH)
                : assistantName.trim().toLowerCase(Locale.ENGLISH);

        String normalized = normalizeCommand(rawCommand);
        if (normalized.isEmpty()) {
            return VoiceCommandResult.unrecognized(rawCommand, "Could not understand command.");
        }

        boolean hadWakeWord = hasWakeWord(normalized, wakeName);
        if (requireWakeWord && !hadWakeWord) {
            return VoiceCommandResult.unrecognized(
                    rawCommand,
                    "Wake word \"" + capitalize(wakeName) + "\" required — say \"" + capitalize(wakeName) + ", turn on the light\".");
        }

        String stripped = stripWakeWordAndPoliteness(normalized, wakeName);
        if (stripped.isEmpty()) {
            if (hadWakeWord) {
                return VoiceCommandResult.globalAction(
                        rawCommand,
                        "Yes, I am listening.");
            }
            return VoiceCommandResult.unrecognized(rawCommand, buildUnrelatedReply(wakeName));
        }

        // 0. Assistant rename command ("change your name to Friday")
        Matcher renameMatcher = RENAME_PATTERN.matcher(stripped);
        if (renameMatcher.matches()) {
            String newName = capitalize(renameMatcher.group(1));
            state.setAssistantName(newName);
            return VoiceCommandResult.globalAction(
                    rawCommand,
                    "Okay, my name is now " + newName + ". I am your voice assistant for the Smart Home Appliance Control System.");
        }

        // 0b. Assistant introduction, role/job, greetings, help, and live status queries
        if (containsAny(stripped, "who are you", "introduce yourself", "about yourself", "what are you",
                "what is your job", "whats your job", "your job", "what do you do", "about " + wakeName)) {
            return VoiceCommandResult.globalAction(rawCommand, buildIntroduction(wakeName));
        }

        if (containsAny(stripped, "hello", "hi", "hey", "good morning", "good evening")
                && !containsAny(stripped, "light", "fan", "ac", "air", "all", "everything", "3d", "open")) {
            return VoiceCommandResult.globalAction(
                    rawCommand,
                    "Hello! " + capitalize(wakeName) + " is online. " + buildStatusSummary(state));
        }

        if (containsAny(stripped, "status", "report", "what is on", "whats on", "how much power", "power usage", "energy usage")) {
            return VoiceCommandResult.globalAction(rawCommand, buildStatusSummary(state));
        }

        if (stripped.equals("help") || stripped.contains("what can you do")) {
            return VoiceCommandResult.globalAction(
                    rawCommand,
                    "Try: \"" + capitalize(wakeName) + " turn on the light\", \"turn off the fan\", \"set AC to 22\", or \"open 3D view\".");
        }

        // 1. Navigation commands
        VoiceCommandResult navResult = tryNavigation(stripped, rawCommand);
        if (navResult != null) {
            state.setActiveSection(navResult.getNavigatedSection());
            return navResult;
        }

        // 2. Global power commands ("turn off everything", "all off", "goodnight")
        if (containsAny(stripped, "turn off everything", "turn everything off", "everything off",
                "all appliances off", "turn off all", "turn all off", "all off", "goodnight", "good night")) {
            for (Appliance appliance : state.getManager().getAppliances()) {
                state.setApplianceOn(appliance.getId(), false);
            }
            return VoiceCommandResult.globalAction(rawCommand, "All appliances turned OFF.");
        }
        if (containsAny(stripped, "turn on everything", "turn everything on", "everything on",
                "all appliances on", "turn on all", "turn all on", "all on")) {
            for (Appliance appliance : state.getManager().getAppliances()) {
                state.setApplianceOn(appliance.getId(), true);
            }
            return VoiceCommandResult.globalAction(rawCommand, "All appliances turned ON.");
        }

        Boolean turnOnIntent = detectPowerIntent(stripped);

        // 3. Dynamic custom appliances registered in SmartHomeManager (checked before generic keywords)
        if (turnOnIntent != null) {
            VoiceCommandResult customResult = tryCustomAppliance(state, rawCommand, stripped, turnOnIntent.booleanValue());
            if (customResult != null) {
                return customResult;
            }
        }

        // 4. Light commands
        if (stripped.contains("light") || stripped.contains("lamp")) {
            return handleLightCommand(state, rawCommand, stripped, turnOnIntent);
        }

        // 5. Fan commands (power + speed)
        if (stripped.contains("fan") && !stripped.contains("ac fan") && !stripped.contains("fan mode")) {
            return handleFanCommand(state, rawCommand, stripped, turnOnIntent);
        }

        // 6. Air Conditioner commands (power + temperature + mode)
        if (containsAny(stripped, "ac", "air conditioner", "aircon", "cool mode", "heat mode", "auto mode", "fan mode", "temperature")) {
            return handleAcCommand(state, rawCommand, stripped, turnOnIntent);
        }

        return VoiceCommandResult.unrecognized(rawCommand, buildUnrelatedReply(wakeName));
    }

    public static String buildIntroduction(String assistantName) {
        String name = capitalize(assistantName);
        return "I am " + name
                + ", your voice assistant for the Smart Home Appliance Control System. "
                + "My job is to control your lights, fan, and air conditioner, track energy usage, and manage the 3D smart home for you.";
    }

    public static String buildStartupInstruction(String assistantName) {
        String name = capitalize(assistantName);
        return name + " is ready. Say turn on the light, or ask " + name + " what is your job.";
    }

    public static String buildShortIntro(String assistantName) {
        return buildStartupInstruction(assistantName);
    }

    public static String buildUnrelatedReply(String assistantName) {
        String name = capitalize(assistantName);
        return "Sorry, that is not related to the Smart Home Appliance Control System. "
                + "Try \"" + name + " turn on the light\", \"turn off the fan\", or \"turn on the AC\".";
    }

    private static String buildStatusSummary(SmartHomeState state) {
        return String.format("%d of %d appliances ON, drawing %d watts, %.2f kilowatt hours used today.",
                state.getActiveAppliancesCount(),
                state.getTotalAppliancesCount(),
                state.getTotalCurrentWatts(),
                state.getTotalEnergyKwh());
    }

    private static boolean hasWakeWord(String normalized, String wakeName) {
        String escaped = Pattern.quote(wakeName);
        return normalized.matches("^(hey\\s+|ok\\s+|okay\\s+|hi\\s+|hello\\s+)?" + escaped + "\\b.*")
                || normalized.matches(".*\\b" + escaped + "$");
    }

    private static String stripWakeWordAndPoliteness(String normalized, String wakeName) {
        String s = normalized;
        String escaped = Pattern.quote(wakeName);
        s = s.replaceAll("^(hey\\s+|ok\\s+|okay\\s+|hi\\s+|hello\\s+)?" + escaped + "\\b", "").trim();
        s = s.replaceAll("\\b" + escaped + "$", "").trim();
        s = s.replaceAll("^(please|can you|could you|would you|kindly)\\s+", "").trim();
        s = s.replaceAll("\\s+please$", "").trim();
        return s;
    }

    private static VoiceCommandResult tryNavigation(String normalized, String rawCommand) {
        if (!containsAny(normalized, "open", "show", "go to", "switch to", "view", "3d")) {
            return null;
        }
        if (containsAny(normalized, "3d", "house view", "room view", "home view")) {
            return VoiceCommandResult.navigationAction(rawCommand, "Opened 3D Smart Home view.", NavSection.HOME_3D);
        }
        if (normalized.contains("dashboard") || normalized.contains("home screen")) {
            return VoiceCommandResult.navigationAction(rawCommand, "Opened Dashboard.", NavSection.DASHBOARD);
        }
        if (normalized.contains("appliance")) {
            return VoiceCommandResult.navigationAction(rawCommand, "Opened Appliance Management.", NavSection.APPLIANCES);
        }
        if (normalized.contains("energy") || normalized.contains("usage")) {
            return VoiceCommandResult.navigationAction(rawCommand, "Opened Energy Monitoring.", NavSection.ENERGY);
        }
        if (normalized.contains("schedule")) {
            return VoiceCommandResult.navigationAction(rawCommand, "Opened Scheduler.", NavSection.SCHEDULER);
        }
        if (normalized.contains("setting")) {
            return VoiceCommandResult.navigationAction(rawCommand, "Opened Settings.", NavSection.SETTINGS);
        }
        if (normalized.contains("about")) {
            return VoiceCommandResult.navigationAction(rawCommand, "Opened About.", NavSection.ABOUT);
        }
        return null;
    }

    private static VoiceCommandResult handleLightCommand(SmartHomeState state, String rawCommand,
                                                         String normalized, Boolean turnOnIntent) {
        boolean allLights = containsAny(normalized, "all lights", "both lights", "lights");
        boolean targetLight2 = containsAny(normalized, "light 2", "bedroom", "second light", "lamp 2");
        boolean targetLight1 = containsAny(normalized, "light 1", "living room", "first light", "main light", "lamp 1");

        if (turnOnIntent == null) {
            if (normalized.contains("toggle")) {
                if (targetLight2) {
                    boolean next = !state.isLight2On();
                    state.setLight2On(next);
                    return VoiceCommandResult.applianceAction(rawCommand,
                            "Bedroom Light 2 turned " + (next ? "ON" : "OFF") + ".",
                            SmartHomeManager.LIGHT_2_ID);
                }
                boolean next = !state.isLight1On();
                state.setLight1On(next);
                return VoiceCommandResult.applianceAction(rawCommand,
                        "Living Room Light 1 turned " + (next ? "ON" : "OFF") + ".",
                        SmartHomeManager.LIGHT_1_ID);
            }
            return VoiceCommandResult.unrecognized(rawCommand, "Say \"turn on the light\" or \"turn off the light\".");
        }

        boolean on = turnOnIntent.booleanValue();
        if (allLights && !targetLight1 && !targetLight2) {
            for (Light light : state.getManager().getAppliancesByType(Light.class)) {
                state.setApplianceOn(light.getId(), on);
            }
            return VoiceCommandResult.applianceAction(rawCommand,
                    "All lights turned " + (on ? "ON" : "OFF") + ".",
                    SmartHomeManager.LIGHT_1_ID);
        }

        if (targetLight2) {
            state.setLight2On(on);
            return VoiceCommandResult.applianceAction(rawCommand,
                    "Bedroom Light 2 turned " + (on ? "ON" : "OFF") + ".",
                    SmartHomeManager.LIGHT_2_ID);
        }

        if (targetLight1) {
            state.setLight1On(on);
            return VoiceCommandResult.applianceAction(rawCommand,
                    "Living Room Light 1 turned " + (on ? "ON" : "OFF") + ".",
                    SmartHomeManager.LIGHT_1_ID);
        }

        if (!on && !state.isLight1On() && state.isLight2On()) {
            state.setLight2On(false);
            return VoiceCommandResult.applianceAction(rawCommand,
                    "Bedroom Light 2 turned OFF.",
                    SmartHomeManager.LIGHT_2_ID);
        }
        state.setLight1On(on);
        return VoiceCommandResult.applianceAction(rawCommand,
                "Living Room Light 1 turned " + (on ? "ON" : "OFF") + ".",
                SmartHomeManager.LIGHT_1_ID);
    }

    private static VoiceCommandResult handleFanCommand(SmartHomeState state, String rawCommand,
                                                       String normalized, Boolean turnOnIntent) {
        if (containsAny(normalized, "increase", "faster", "speed up", "higher")) {
            if (!state.isFanOn()) {
                state.setFanOn(true);
            }
            int nextSpeed = Math.min(Fan.MAX_SPEED, state.getFanSpeed() + 1);
            try {
                state.setFanSpeed(nextSpeed);
                return VoiceCommandResult.applianceAction(rawCommand,
                        "Fan speed increased to " + nextSpeed + ".",
                        SmartHomeManager.FAN_ID);
            } catch (InvalidSettingException ex) {
                return VoiceCommandResult.unrecognized(rawCommand, ex.getMessage());
            }
        }

        if (containsAny(normalized, "decrease", "slower", "slow down", "lower")) {
            int nextSpeed = Math.max(Fan.MIN_SPEED, state.getFanSpeed() - 1);
            try {
                state.setFanSpeed(nextSpeed);
                return VoiceCommandResult.applianceAction(rawCommand,
                        "Fan speed decreased to " + nextSpeed + ".",
                        SmartHomeManager.FAN_ID);
            } catch (InvalidSettingException ex) {
                return VoiceCommandResult.unrecognized(rawCommand, ex.getMessage());
            }
        }

        Integer speed = extractInteger(normalized);
        if (speed != null && (normalized.contains("speed") || normalized.contains("to ") || normalized.matches(".*\\bfan\\s+\\d+.*"))) {
            int s = speed.intValue();
            if (s < Fan.MIN_SPEED || s > Fan.MAX_SPEED) {
                return VoiceCommandResult.unrecognized(rawCommand,
                        "Fan speed must be between " + Fan.MIN_SPEED + " and " + Fan.MAX_SPEED + ".");
            }
            try {
                state.setFanSpeed(s);
                if (!state.isFanOn()) {
                    state.setFanOn(true);
                }
                return VoiceCommandResult.applianceAction(rawCommand,
                        "Fan turned ON at speed " + s + ".",
                        SmartHomeManager.FAN_ID);
            } catch (InvalidSettingException ex) {
                return VoiceCommandResult.unrecognized(rawCommand, ex.getMessage());
            }
        }

        if (turnOnIntent != null) {
            boolean on = turnOnIntent.booleanValue();
            state.setFanOn(on);
            return VoiceCommandResult.applianceAction(rawCommand,
                    "Living Room Fan turned " + (on ? "ON at speed " + state.getFanSpeed() : "OFF") + ".",
                    SmartHomeManager.FAN_ID);
        }

        if (normalized.contains("toggle")) {
            boolean next = !state.isFanOn();
            state.setFanOn(next);
            return VoiceCommandResult.applianceAction(rawCommand,
                    "Living Room Fan turned " + (next ? "ON" : "OFF") + ".",
                    SmartHomeManager.FAN_ID);
        }

        return VoiceCommandResult.unrecognized(rawCommand, "Say \"turn on the fan\" or \"set fan speed to 3\".");
    }

    private static VoiceCommandResult handleAcCommand(SmartHomeState state, String rawCommand,
                                                      String normalized, Boolean turnOnIntent) {
        ACMode requestedMode = null;
        if (normalized.contains("cool")) {
            requestedMode = ACMode.COOL;
        } else if (normalized.contains("heat")) {
            requestedMode = ACMode.HEAT;
        } else if (normalized.contains("auto")) {
            requestedMode = ACMode.AUTO;
        } else if (normalized.contains("fan mode") || normalized.contains("ac fan")) {
            requestedMode = ACMode.FAN;
        }

        if (requestedMode != null) {
            try {
                state.setAcMode(requestedMode);
                if (!state.isAcOn()) {
                    state.setAcOn(true);
                }
                return VoiceCommandResult.applianceAction(rawCommand,
                        "AC set to " + requestedMode.getLabel() + " mode.",
                        SmartHomeManager.AC_ID);
            } catch (InvalidSettingException ex) {
                return VoiceCommandResult.unrecognized(rawCommand, ex.getMessage());
            }
        }

        Integer temp = extractInteger(normalized);
        if (temp != null) {
            int t = temp.intValue();
            if (t < AirConditioner.MIN_TEMPERATURE_C || t > AirConditioner.MAX_TEMPERATURE_C) {
                return VoiceCommandResult.unrecognized(rawCommand,
                        "AC temperature must be between " + AirConditioner.MIN_TEMPERATURE_C + " and " + AirConditioner.MAX_TEMPERATURE_C + " °C.");
            }
            try {
                state.setAcTemperature(t);
                if (!state.isAcOn()) {
                    state.setAcOn(true);
                }
                return VoiceCommandResult.applianceAction(rawCommand,
                        "AC set to " + t + " °C.",
                        SmartHomeManager.AC_ID);
            } catch (InvalidSettingException ex) {
                return VoiceCommandResult.unrecognized(rawCommand, ex.getMessage());
            }
        }

        if (containsAny(normalized, "warmer", "increase temp", "raise temp", "hotter")) {
            int nextTemp = Math.min(AirConditioner.MAX_TEMPERATURE_C, state.getAcTemperature() + 1);
            try {
                state.setAcTemperature(nextTemp);
                return VoiceCommandResult.applianceAction(rawCommand,
                        "AC temperature raised to " + nextTemp + " °C.",
                        SmartHomeManager.AC_ID);
            } catch (InvalidSettingException ex) {
                return VoiceCommandResult.unrecognized(rawCommand, ex.getMessage());
            }
        }

        if (containsAny(normalized, "cooler", "colder", "decrease temp", "lower temp")) {
            int nextTemp = Math.max(AirConditioner.MIN_TEMPERATURE_C, state.getAcTemperature() - 1);
            try {
                state.setAcTemperature(nextTemp);
                return VoiceCommandResult.applianceAction(rawCommand,
                        "AC temperature lowered to " + nextTemp + " °C.",
                        SmartHomeManager.AC_ID);
            } catch (InvalidSettingException ex) {
                return VoiceCommandResult.unrecognized(rawCommand, ex.getMessage());
            }
        }

        if (turnOnIntent != null) {
            boolean on = turnOnIntent.booleanValue();
            state.setAcOn(on);
            return VoiceCommandResult.applianceAction(rawCommand,
                    "Master AC turned " + (on ? "ON at " + state.getAcTemperature() + " °C" : "OFF") + ".",
                    SmartHomeManager.AC_ID);
        }

        if (normalized.contains("toggle")) {
            boolean next = !state.isAcOn();
            state.setAcOn(next);
            return VoiceCommandResult.applianceAction(rawCommand,
                    "Master AC turned " + (next ? "ON" : "OFF") + ".",
                    SmartHomeManager.AC_ID);
        }

        return VoiceCommandResult.unrecognized(rawCommand, "Say \"turn on the AC\" or \"set AC to 22\".");
    }

    private static VoiceCommandResult tryCustomAppliance(SmartHomeState state, String rawCommand,
                                                           String normalized, boolean turnOn) {
        for (Appliance appliance : state.getManager().getAppliances()) {
            String id = appliance.getId();
            if (SmartHomeManager.LIGHT_1_ID.equals(id) || SmartHomeManager.LIGHT_2_ID.equals(id)
                    || SmartHomeManager.FAN_ID.equals(id) || SmartHomeManager.AC_ID.equals(id)) {
                continue;
            }
            String nameLower = appliance.getName().toLowerCase(Locale.ENGLISH);
            String idLower = id.toLowerCase(Locale.ENGLISH);
            if (normalized.contains(nameLower) || normalized.contains(idLower)) {
                state.setApplianceOn(id, turnOn);
                return VoiceCommandResult.applianceAction(rawCommand,
                        appliance.getName() + " turned " + (turnOn ? "ON" : "OFF") + ".",
                        id);
            }
        }
        return null;
    }

    private static Boolean detectPowerIntent(String normalized) {
        boolean hasOn = containsAny(normalized, "turn on", "switch on", "power on", "enable")
                || normalized.matches(".*\\bon\\b.*");
        boolean hasOff = containsAny(normalized, "turn off", "switch off", "power off", "disable", "shut off", "cut off")
                || normalized.matches(".*\\boff\\b.*");
        if (hasOn && !hasOff) {
            return Boolean.TRUE;
        }
        if (hasOff && !hasOn) {
            return Boolean.FALSE;
        }
        return null;
    }

    private static boolean containsAny(String haystack, String... needles) {
        for (String needle : needles) {
            if (haystack.contains(needle)) {
                return true;
            }
        }
        return false;
    }

    private static Integer extractInteger(String normalized) {
        Matcher m = NUMBER_PATTERN.matcher(normalized);
        if (m.find()) {
            try {
                return Integer.valueOf(Integer.parseInt(m.group(1)));
            } catch (NumberFormatException ignored) {
            }
        }
        return null;
    }

    /**
     * Normalizes punctuation, STT misrecognitions ("turn of" -> "turn off"),
     * and spoken number words into clean lowercase tokens.
     */
    public static String normalizeCommand(String raw) {
        String s = raw.toLowerCase(Locale.ENGLISH)
                .replaceAll("[^a-z0-9\\s]", " ")
                .replaceAll("\\s+", " ")
                .trim();

        // Fix common Speech-to-Text confusions ("turn of the fan" -> "turn off the fan")
        s = s.replaceAll("\\bturn of\\b", "turn off")
                .replaceAll("\\bswitch of\\b", "switch off")
                .replaceAll("\\bpower of\\b", "power off")
                .replaceAll("\\bshut of\\b", "shut off")
                .replaceAll("\\b(light|lights|fan|ac|everything|all) of\\b", "$1 off")
                .replaceAll("\\ba c\\b", "ac")
                .replaceAll("\\bairconditioner\\b", "air conditioner")
                .replaceAll("\\bthree d\\b", "3d")
                .replaceAll("\\b3 d\\b", "3d")
                .replaceAll("\\blivingroom\\b", "living room")
                .replaceAll("\\bbed room\\b", "bedroom");

        // Convert standalone spoken number words to digits (including compound 20..29)
        s = s.replaceAll("\\btwenty one\\b", "21")
                .replaceAll("\\btwenty two\\b", "22")
                .replaceAll("\\btwenty three\\b", "23")
                .replaceAll("\\btwenty four\\b", "24")
                .replaceAll("\\btwenty five\\b", "25")
                .replaceAll("\\btwenty six\\b", "26")
                .replaceAll("\\btwenty seven\\b", "27")
                .replaceAll("\\btwenty eight\\b", "28")
                .replaceAll("\\btwenty nine\\b", "29")
                .replaceAll("\\bthirty\\b", "30")
                .replaceAll("\\btwenty\\b", "20")
                .replaceAll("\\bnineteen\\b", "19")
                .replaceAll("\\beighteen\\b", "18")
                .replaceAll("\\bseventeen\\b", "17")
                .replaceAll("\\bsixteen\\b", "16")
                .replaceAll("\\bfive\\b", "5")
                .replaceAll("\\bfour\\b", "4")
                .replaceAll("\\bthree\\b", "3")
                .replaceAll("\\btwo\\b", "2")
                .replaceAll("\\bone\\b", "1");

        return s;
    }

    /**
     * Builds target appliance phrases (including any custom appliances registered in SmartHomeManager)
     * for both flat grammar lists and compositional GrammarBuilder rules.
     */
    public static List<String> buildTargetPhrases(SmartHomeState state) {
        Set<String> targets = new LinkedHashSet<String>();
        String[] builtIns = {
                "light", "lights", "light 1", "light 2", "light one", "light two",
                "living room light", "bedroom light", "all lights", "both lights",
                "fan", "ceiling fan", "living room fan",
                "ac", "air conditioner",
                "everything", "all", "all appliances"
        };
        for (String t : builtIns) {
            targets.add(t);
        }
        if (state != null) {
            for (Appliance app : state.getManager().getAppliances()) {
                String clean = app.getName().toLowerCase(Locale.ENGLISH)
                        .replaceAll("[^a-z0-9\\s]", " ")
                        .replaceAll("\\s+", " ")
                        .trim();
                if (!clean.isEmpty()) {
                    targets.add(clean);
                }
            }
        }
        return new ArrayList<String>(targets);
    }

    /**
     * Builds a comprehensive phrase list including wake-word prefixed phrases ("Jarvis ...").
     */
    public static List<String> buildGrammarPhrases(SmartHomeState state) {
        return buildGrammarPhrases(state, DEFAULT_ASSISTANT_NAME);
    }

    public static List<String> buildGrammarPhrases(SmartHomeState state, String assistantName) {
        String wake = (assistantName == null || assistantName.trim().isEmpty())
                ? "nova"
                : assistantName.trim().toLowerCase(Locale.ENGLISH);

        Set<String> phrases = new LinkedHashSet<String>();
        List<String> targets = buildTargetPhrases(state);
        String[] actions = {"turn on", "turn off", "switch on", "switch off", "toggle"};
        for (String act : actions) {
            for (String target : targets) {
                phrases.add(act + " " + target);
                phrases.add(act + " the " + target);
                phrases.add(wake + " " + act + " " + target);
                phrases.add(wake + " " + act + " the " + target);
                phrases.add("hey " + wake + " " + act + " " + target);
                phrases.add("hey " + wake + " " + act + " the " + target);
            }
        }
        String[] extras = {
                wake, "hey " + wake, "ok " + wake,
                wake + " status", wake + " hello", wake + " help",
                "who are you", "what are you", "what is your job", "what do you do", "introduce yourself", "tell me about yourself",
                wake + " who are you", wake + " what are you", wake + " what is your job", wake + " what do you do", wake + " introduce yourself",
                "status", "hello", "help",
                "increase fan speed", "decrease fan speed",
                wake + " increase fan speed", wake + " decrease fan speed",
                "ac cool mode", "ac heat mode", "ac auto mode", "ac fan mode",
                wake + " ac cool mode", wake + " ac heat mode",
                "open 3d view", "show 3d house", "open dashboard", "open appliances",
                "open energy", "open scheduler", "open settings",
                wake + " open 3d view", wake + " open dashboard"
        };
        for (String e : extras) {
            phrases.add(e);
        }
        for (int s = Fan.MIN_SPEED; s <= Fan.MAX_SPEED; s++) {
            phrases.add("set fan speed to " + s);
            phrases.add(wake + " set fan speed to " + s);
        }
        for (int t = AirConditioner.MIN_TEMPERATURE_C; t <= AirConditioner.MAX_TEMPERATURE_C; t++) {
            phrases.add("set ac to " + t);
            phrases.add(wake + " set ac to " + t);
        }
        return new ArrayList<String>(phrases);
    }

    private static String capitalize(String s) {
        if (s == null || s.isEmpty()) {
            return DEFAULT_ASSISTANT_NAME;
        }
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
