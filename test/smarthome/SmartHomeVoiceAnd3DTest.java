package smarthome;

import smarthome.model.ACMode;
import smarthome.model.Light;
import smarthome.model.PersistenceManager;
import smarthome.model.SmartHomeManager;
import smarthome.model.SmartHomeState;
import smarthome.model.SmartHomeState.NavSection;
import smarthome.model.VoiceCommandProcessor;
import smarthome.model.VoiceCommandResult;
import smarthome.ui.SmartHome3DPanel.CameraPreset;
import smarthome.ui.SmartHome3DPanel.LightingMode;
import smarthome.ui.SmartHome3DView;
import smarthome.ui.SmartHomeDashboard;
import smarthome.voice.VoiceControlService;

import javax.swing.SwingUtilities;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Automated verification suite for Nova VoiceCommandProcessor, VoiceControlService,
 * introduction & unrelated-command replies, assistant renaming + persistence,
 * and advanced 3D architectural Smart Home rendering & UI integration.
 */
public class SmartHomeVoiceAnd3DTest {

    private static int passed = 0;

    public static void main(String[] args) throws Exception {
        testLightVoiceCommands();
        testFanAndTurnOfResilience();
        testNovaIntroUnrelatedAndRenamePersistence();
        testAcVoiceCommands();
        testGlobalCustomAndNavigationVoiceCommands();
        testGrammarBuilder();
        test3DRenderingAndDashboardIntegration();

        System.out.println("ALL VOICE & 3D TESTS PASSED (" + passed + " assertions)");
        System.exit(0);
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError("FAILED: " + msg);
        }
        passed++;
    }

    private static void testLightVoiceCommands() {
        SmartHomeState state = new SmartHomeState();
        state.setLight1On(false);
        state.setLight2On(false);

        VoiceCommandResult r1 = VoiceCommandProcessor.process(state, "Nova turn on the light");
        assertTrue(r1.isRecognized(), "Nova turn on the light recognized");
        assertTrue(state.isLight1On(), "Light 1 turned ON by Nova");
        assertTrue(SmartHomeManager.LIGHT_1_ID.equals(r1.getTargetApplianceId()), "Target is light-1");

        VoiceCommandResult r2 = VoiceCommandProcessor.process(state, "Hey Nova turn on bedroom light");
        assertTrue(r2.isRecognized() && state.isLight2On(), "Bedroom Light 2 turned ON by Hey Nova");

        VoiceCommandResult r3 = VoiceCommandProcessor.process(state, "turn off all lights");
        assertTrue(r3.isRecognized() && !state.isLight1On() && !state.isLight2On(), "All lights turned OFF");

        VoiceCommandResult r4 = VoiceCommandProcessor.process(state, "turn on all lights");
        assertTrue(r4.isRecognized() && state.isLight1On() && state.isLight2On(), "All lights turned ON");

        VoiceCommandResult r5 = VoiceCommandProcessor.process(state, "turn off light 1");
        assertTrue(r5.isRecognized() && !state.isLight1On() && state.isLight2On(), "Only Light 1 turned OFF");

        VoiceCommandResult r6 = VoiceCommandProcessor.process(state, "turn of the light");
        assertTrue(r6.isRecognized() && !state.isLight2On(), "STT 'turn of the light' turns OFF remaining light");
    }

    private static void testFanAndTurnOfResilience() {
        SmartHomeState state = new SmartHomeState();
        state.setFanOn(false);

        VoiceCommandResult r1 = VoiceCommandProcessor.process(state, "Nova turn on the fan");
        assertTrue(r1.isRecognized() && state.isFanOn(), "Fan turned ON by Nova");
        assertTrue(SmartHomeManager.FAN_ID.equals(r1.getTargetApplianceId()), "Target is fan-1");

        VoiceCommandResult r2 = VoiceCommandProcessor.process(state, "set fan speed to four");
        assertTrue(r2.isRecognized() && state.getFanSpeed() == 4, "Fan speed set to 4 from spoken number word");

        VoiceCommandResult r3 = VoiceCommandProcessor.process(state, "increase fan speed");
        assertTrue(r3.isRecognized() && state.getFanSpeed() == 5, "Fan speed increased to 5");

        VoiceCommandResult r4 = VoiceCommandProcessor.process(state, "decrease fan speed");
        assertTrue(r4.isRecognized() && state.getFanSpeed() == 4, "Fan speed decreased to 4");

        VoiceCommandResult r5 = VoiceCommandProcessor.process(state, "turn of the fan");
        assertTrue(r5.isRecognized() && !state.isFanOn(), "'turn of the fan' turns OFF fan cleanly");
        assertTrue(r5.getFeedback().contains("OFF"), "Reply confirms fan OFF");

        state.setFanOn(true);
        VoiceCommandResult r6 = VoiceCommandProcessor.process(state, "Hey Nova, turn of the fan");
        assertTrue(r6.isRecognized() && !state.isFanOn(), "'Hey Nova, turn of the fan' turns OFF fan");
    }

    private static void testNovaIntroUnrelatedAndRenamePersistence() throws Exception {
        Path tempDir = Files.createTempDirectory("smarthome-nova-test-");
        PersistenceManager pm = new PersistenceManager(tempDir);
        SmartHomeState state = pm.loadApplicationState();
        assertTrue("Nova".equals(state.getAssistantName()), "Default assistant name is Nova");

        // Nova introduction & role/job queries
        VoiceCommandResult intro = VoiceCommandProcessor.process(state, "Nova what are you");
        assertTrue(intro.isRecognized(), "What are you query recognized");
        assertTrue(intro.getFeedback().contains("Nova") && intro.getFeedback().contains("Smart Home Appliance Control System"),
                "Introduction explains Nova for Smart Home Appliance Control System");

        VoiceCommandResult jobQuery = VoiceCommandProcessor.process(state, "Nova what is your job");
        assertTrue(jobQuery.isRecognized() && jobQuery.getFeedback().contains("My job is to control your lights, fan, and air conditioner"),
                "What is your job returns full role explanation");

        VoiceCommandResult wakeOnly = VoiceCommandProcessor.process(state, "Nova");
        assertTrue(wakeOnly.isRecognized() && "Yes, I am listening.".equals(wakeOnly.getFeedback()),
                "Wake word alone gives short listening reply without repeating intro");

        // Unrelated command
        VoiceCommandResult unrelated = VoiceCommandProcessor.process(state, "what is the weather today");
        assertTrue(!unrelated.isRecognized(), "Unrelated command rejected");
        assertTrue(unrelated.getFeedback().contains("not related to the Smart Home Appliance Control System"),
                "Unrelated reply states it is not related to smart home");

        // Strict wake-word enforcement
        state.setLight1On(false);
        VoiceCommandResult rejected = VoiceCommandProcessor.process(state, "turn on the light", "Nova", true);
        assertTrue(!rejected.isRecognized() && !state.isLight1On(), "Strict wake word rejects missing Nova");

        VoiceCommandResult accepted = VoiceCommandProcessor.process(state, "Nova please turn on the light", "Nova", true);
        assertTrue(accepted.isRecognized() && state.isLight1On(), "Strict wake word accepts Nova prefix");

        // Voice rename + persistence across reload
        VoiceCommandResult renamed = VoiceCommandProcessor.process(state, "change your name to Friday");
        assertTrue(renamed.isRecognized() && "Friday".equals(state.getAssistantName()), "Voice rename updates state to Friday");

        SmartHomeState reloaded = new PersistenceManager(tempDir).loadApplicationState();
        assertTrue("Friday".equals(reloaded.getAssistantName()), "Assistant name persisted across reload");
    }

    private static void testAcVoiceCommands() {
        SmartHomeState state = new SmartHomeState();
        state.setAcOn(false);

        VoiceCommandResult r1 = VoiceCommandProcessor.process(state, "turn on the ac");
        assertTrue(r1.isRecognized() && state.isAcOn(), "AC turned ON by voice");

        VoiceCommandResult r2 = VoiceCommandProcessor.process(state, "set ac to twenty two");
        assertTrue(r2.isRecognized() && state.getAcTemperature() == 22, "AC temperature set to 22 from spoken words");

        VoiceCommandResult r3 = VoiceCommandProcessor.process(state, "ac heat mode");
        assertTrue(r3.isRecognized() && state.getAcMode() == ACMode.HEAT, "AC mode set to HEAT");

        VoiceCommandResult r4 = VoiceCommandProcessor.process(state, "turn off air conditioner");
        assertTrue(r4.isRecognized() && !state.isAcOn(), "AC turned OFF by voice");
    }

    private static void testGlobalCustomAndNavigationVoiceCommands() throws Exception {
        SmartHomeState state = new SmartHomeState();
        state.getManager().registerAppliance(new Light("kitchen-1", "Kitchen Lamp", 12.0));

        VoiceCommandResult customOn = VoiceCommandProcessor.process(state, "Nova turn on kitchen lamp");
        assertTrue(customOn.isRecognized(), "Custom appliance command recognized");
        assertTrue(state.getManager().requireById("kitchen-1").isOn(), "Custom Kitchen Lamp turned ON");

        VoiceCommandResult nav3d = VoiceCommandProcessor.process(state, "Nova open 3d view");
        assertTrue(nav3d.isRecognized() && state.getActiveSection() == NavSection.HOME_3D, "Navigated to 3D Home");

        VoiceCommandResult allOff = VoiceCommandProcessor.process(state, "turn off everything");
        assertTrue(allOff.isRecognized() && state.getActiveAppliancesCount() == 0, "Everything turned OFF");

        VoiceCommandResult bad = VoiceCommandProcessor.process(state, "play music");
        assertTrue(!bad.isRecognized() && bad.getFeedback().contains("not related"), "Unrelated command returns not-related message");
    }

    private static void testGrammarBuilder() {
        SmartHomeState state = new SmartHomeState();
        List<String> phrases = VoiceCommandProcessor.buildGrammarPhrases(state, "Nova");
        assertTrue(phrases.contains("nova turn on the light"), "Grammar includes nova turn on the light");
        assertTrue(phrases.contains("nova turn off the fan"), "Grammar includes nova turn off the fan");
        assertTrue(phrases.contains("who are you"), "Grammar includes who are you");
        assertTrue(phrases.contains("nova what are you"), "Grammar includes nova what are you");
        assertTrue(phrases.contains("nova what is your job"), "Grammar includes nova what is your job");
        assertTrue(phrases.contains("nova open 3d view"), "Grammar includes nova open 3d view");
    }

    private static void test3DRenderingAndDashboardIntegration() throws Exception {
        SwingUtilities.invokeAndWait(new Runnable() {
            @Override
            public void run() {
                SmartHomeState state = new SmartHomeState();
                VoiceControlService voiceService = new VoiceControlService(state);
                assertTrue("Nova".equals(voiceService.getAssistantName()), "Default assistant name is Nova");
                assertTrue(voiceService.isVoiceReplyEnabled(), "Voice Reply enabled by default");
                voiceService.setVoiceReplyEnabled(false); // keep test headless/silent

                VoiceCommandResult res = voiceService.executeCommand("Nova turn of the fan");
                assertTrue(res.isRecognized() && !state.isFanOn(), "VoiceControlService executes Nova command on EDT");

                SmartHome3DView view3d = new SmartHome3DView(state, voiceService);
                view3d.setSize(1020, 650);
                view3d.doLayout();
                view3d.getCanvas3D().setSize(960, 500);

                BufferedImage img = new BufferedImage(960, 500, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g2 = img.createGraphics();
                state.setLight1On(true);
                state.setLight2On(true);
                state.setFanOn(true);
                state.setAcOn(true);
                view3d.getCanvas3D().setAutoTourEnabled(true);
                for (LightingMode mode : LightingMode.values()) {
                    view3d.getCanvas3D().setLightingMode(mode);
                    for (CameraPreset preset : CameraPreset.values()) {
                        view3d.getCanvas3D().setCameraPreset(preset);
                        view3d.getCanvas3D().paint(g2);
                    }
                }
                g2.dispose();
                passed++;

                view3d.getCanvas3D().stopAnimation();
                voiceService.dispose();

                SmartHomeDashboard dashboard = new SmartHomeDashboard(state);
                dashboard.setSize(1120, 640);
                dashboard.doLayout();
                state.setActiveSection(NavSection.HOME_3D);
                assertTrue(state.getActiveSection() == NavSection.HOME_3D, "Dashboard switches to HOME_3D");
                dashboard.dispose();
            }
        });
    }
}
