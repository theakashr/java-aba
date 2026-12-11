package smarthome.voice;

import smarthome.model.SmartHomeState;
import smarthome.model.VoiceCommandProcessor;
import smarthome.model.VoiceCommandResult;

import javax.swing.SwingUtilities;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Advanced Jarvis Voice Control Service:
 * - Continuous async Windows Speech Recognition (RecognizeAsync + Compositional GrammarBuilder + Dictation fallback)
 * - Configurable Assistant Wake Name (default: "Jarvis") with optional strict wake-word mode
 * - Instant spoken TTS confirmations via persistent SpeechSynthesizer worker
 * - Real-time partial hearing feedback ("Hearing: ...") and EDT-safe state updates
 */
public class VoiceControlService {

    public interface VoiceListener {
        void onListeningChanged(boolean listening);

        void onStatusUpdated(String statusText, boolean error);

        void onCommandProcessed(VoiceCommandResult result);
    }

    private final SmartHomeState state;
    private final List<VoiceListener> listeners = new CopyOnWriteArrayList<VoiceListener>();
    private final ExecutorService ttsExecutor = Executors.newSingleThreadExecutor();

    private volatile boolean listening = false;
    private volatile boolean voiceReplyEnabled = true;
    private volatile boolean requireWakeWord = false;
    private volatile String assistantName;

    private volatile Process recognitionProcess;
    private volatile Thread readerThread;
    private volatile Path tempTargetsFile;

    private volatile Process ttsProcess;
    private volatile BufferedWriter ttsWriter;

    private volatile String lastStatus;
    private volatile String lastHeardText = "";
    private volatile String lastReplyText;
    private volatile int lastMicLevel = 0;
    private volatile long suppressInputUntilMs = 0L;
    private volatile boolean introSpoken = false;

    public VoiceControlService(final SmartHomeState state) {
        this.state = state;
        this.assistantName = state != null ? state.getAssistantName() : VoiceCommandProcessor.DEFAULT_ASSISTANT_NAME;
        this.lastStatus = this.assistantName + " ready — say \"" + this.assistantName + " turn on the light\"";
        this.lastReplyText = VoiceCommandProcessor.buildShortIntro(this.assistantName);
        if (state != null) {
            state.addListener(new SmartHomeState.StateListener() {
                @Override
                public void onStateChanged() {
                    String modelName = state.getAssistantName();
                    if (modelName != null && !modelName.equalsIgnoreCase(assistantName)) {
                        applyAssistantNameChange(modelName);
                    }
                }
            });
        }
    }

    public void addListener(VoiceListener listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    public void removeListener(VoiceListener listener) {
        listeners.remove(listener);
    }

    public boolean isListening() {
        return listening;
    }

    public boolean isVoiceReplyEnabled() {
        return voiceReplyEnabled;
    }

    public void setVoiceReplyEnabled(boolean voiceReplyEnabled) {
        this.voiceReplyEnabled = voiceReplyEnabled;
    }

    public boolean isRequireWakeWord() {
        return requireWakeWord;
    }

    public void setRequireWakeWord(boolean requireWakeWord) {
        this.requireWakeWord = requireWakeWord;
        notifyStatus(requireWakeWord
                ? "Wake-word mode ON — say \"" + assistantName + ", turn on the light\""
                : "Hands-free mode — say \"" + assistantName + " ...\" or direct command", false);
    }

    public String getAssistantName() {
        return assistantName;
    }

    public void setAssistantName(String name) {
        String clean = (name == null || name.trim().isEmpty())
                ? VoiceCommandProcessor.DEFAULT_ASSISTANT_NAME
                : name.trim();
        if (state != null && !clean.equals(state.getAssistantName())) {
            state.setAssistantName(clean);
        }
        applyAssistantNameChange(clean);
    }

    private synchronized void applyAssistantNameChange(String clean) {
        if (!clean.equalsIgnoreCase(this.assistantName)) {
            this.assistantName = clean;
            if (listening) {
                stopListening();
                startListening();
            } else {
                notifyStatus("Assistant renamed to \"" + this.assistantName + "\"", false);
            }
        }
    }

    public synchronized void speakIntroduction() {
        if (introSpoken) {
            return;
        }
        introSpoken = true;
        String intro = VoiceCommandProcessor.buildStartupInstruction(assistantName);
        this.lastReplyText = intro;
        notifyStatus(intro, false);
        if (voiceReplyEnabled) {
            speakAsync(intro);
        }
    }

    public String getLastStatus() {
        return lastStatus;
    }

    public String getLastHeardText() {
        return lastHeardText;
    }

    public String getLastReplyText() {
        return lastReplyText;
    }

    public boolean isSpeechEngineSupported() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ENGLISH);
        return os.contains("win");
    }

    /**
     * Executes a typed or spoken command on the EDT, speaks confirmation if enabled, and notifies listeners.
     */
    public VoiceCommandResult executeCommand(final String rawCommand) {
        final VoiceCommandResult[] holder = new VoiceCommandResult[1];
        if (SwingUtilities.isEventDispatchThread()) {
            holder[0] = runAndNotify(rawCommand);
        } else {
            try {
                SwingUtilities.invokeAndWait(new Runnable() {
                    @Override
                    public void run() {
                        holder[0] = runAndNotify(rawCommand);
                    }
                });
            } catch (Exception ex) {
                return VoiceCommandResult.unrecognized(rawCommand, "Failed to dispatch command: " + ex.getMessage());
            }
        }
        return holder[0];
    }

    private VoiceCommandResult runAndNotify(String rawCommand) {
        VoiceCommandResult result = VoiceCommandProcessor.process(state, rawCommand, assistantName, requireWakeWord);
        this.lastHeardText = result.getInputText();
        this.lastReplyText = result.getFeedback();
        notifyStatus(result.getFeedback(), !result.isRecognized());
        for (VoiceListener listener : listeners) {
            listener.onCommandProcessed(result);
        }
        if (voiceReplyEnabled && result.getFeedback() != null && !result.getFeedback().trim().isEmpty()) {
            speakAsync(result.getFeedback());
        }
        return result;
    }

    public synchronized void toggleListening() {
        if (listening) {
            stopListening();
        } else {
            startListening();
        }
    }

    public synchronized void startListening() {
        if (listening) {
            return;
        }
        if (!isSpeechEngineSupported()) {
            notifyStatus("Microphone speech engine requires Windows; use the command bar.", true);
            return;
        }

        try {
            List<String> phrases = VoiceCommandProcessor.buildGrammarPhrases(state, assistantName);
            tempTargetsFile = Files.createTempFile("smarthome-jarvis-grammar-", ".txt");
            Files.write(tempTargetsFile, phrases, StandardCharsets.UTF_8);

            String script = buildPowerShellRecognitionScript(tempTargetsFile.toAbsolutePath().toString(), assistantName);
            String encoded = Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE));

            ProcessBuilder pb = new ProcessBuilder(
                    "powershell.exe",
                    "-NoProfile",
                    "-NonInteractive",
                    "-ExecutionPolicy", "Bypass",
                    "-EncodedCommand", encoded);
            pb.redirectErrorStream(true);

            recognitionProcess = pb.start();
            listening = true;
            notifyListening(true);
            notifyStatus("Starting " + assistantName + " microphone...", false);

            final Process proc = recognitionProcess;
            readerThread = new Thread(new Runnable() {
                @Override
                public void run() {
                    readRecognitionStream(proc);
                }
            }, "SmartHome-JarvisVoiceListener");
            readerThread.setDaemon(true);
            readerThread.start();
        } catch (Exception ex) {
            cleanupRecognitionResources();
            notifyListening(false);
            notifyStatus("Could not start voice listener: " + ex.getMessage(), true);
        }
    }

    public synchronized void stopListening() {
        if (!listening && recognitionProcess == null) {
            return;
        }
        listening = false;
        cleanupRecognitionResources();
        notifyListening(false);
        notifyStatus(assistantName + " microphone paused.", false);
    }

    public void dispose() {
        stopListening();
        shutdownTtsProcess();
        ttsExecutor.shutdownNow();
    }

    private void readRecognitionStream(Process proc) {
        try {
            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8));
            String line;
            while ((line = reader.readLine()) != null) {
                if (!listening) {
                    break;
                }
                final String trimmed = line.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                if (trimmed.startsWith("READY:")) {
                    notifyStatus(assistantName + " listening — say \"" + assistantName + " turn on the light\" or \"turn off the fan\"", false);
                } else if (trimmed.startsWith("LEVEL:")) {
                    try {
                        lastMicLevel = Integer.parseInt(trimmed.substring("LEVEL:".length()).trim());
                    } catch (NumberFormatException ignored) {
                    }
                } else if (trimmed.startsWith("HYPOTHESIS:")) {
                    if (System.currentTimeMillis() < suppressInputUntilMs) {
                        continue;
                    }
                    String partial = trimmed.substring("HYPOTHESIS:".length()).trim();
                    if (!partial.isEmpty()) {
                        notifyStatus("Hearing: \"" + partial + "\"...", false);
                    }
                } else if (trimmed.startsWith("RECOGNIZED:")) {
                    if (System.currentTimeMillis() < suppressInputUntilMs) {
                        continue;
                    }
                    String payload = trimmed.substring("RECOGNIZED:".length()).trim();
                    String[] parts = payload.split("\\|", 3);
                    final String text = parts.length > 0 ? parts[0].trim() : payload;
                    SwingUtilities.invokeLater(new Runnable() {
                        @Override
                        public void run() {
                            runAndNotify(text);
                        }
                    });
                } else if (trimmed.startsWith("UNRELATED:")) {
                    if (System.currentTimeMillis() < suppressInputUntilMs) {
                        continue;
                    }
                    final String unrelatedReply = VoiceCommandProcessor.buildUnrelatedReply(assistantName);
                    this.lastReplyText = unrelatedReply;
                    notifyStatus(unrelatedReply, true);
                    if (voiceReplyEnabled) {
                        speakAsync(unrelatedReply);
                    }
                } else if (trimmed.startsWith("REJECTED:")) {
                    if (System.currentTimeMillis() < suppressInputUntilMs) {
                        continue;
                    }
                    String rejText = trimmed.substring("REJECTED:".length()).trim();
                    if (rejText.isEmpty()) {
                        notifyStatus("Heard brief sound (level " + lastMicLevel + ") — say \"" + assistantName + " turn on the light\"", false);
                    } else {
                        notifyStatus("Heard \"" + rejText + "\" — try \"" + assistantName + " turn on the light\"", false);
                    }
                } else if (trimmed.startsWith("ERROR:")) {
                    notifyStatus("Voice error: " + trimmed.substring("ERROR:".length()).trim(), true);
                }
            }
        } catch (IOException ignored) {
        } finally {
            if (listening) {
                listening = false;
                cleanupRecognitionResources();
                notifyListening(false);
            }
        }
    }

    private void cleanupRecognitionResources() {
        Process proc = recognitionProcess;
        recognitionProcess = null;
        if (proc != null) {
            try {
                proc.destroyForcibly();
            } catch (Exception ignored) {
            }
        }
        Path targets = tempTargetsFile;
        tempTargetsFile = null;
        if (targets != null) {
            try {
                Files.deleteIfExists(targets);
            } catch (IOException ignored) {
            }
        }
    }

    public void speakAsync(final String text) {
        if (!isSpeechEngineSupported() || text == null || text.trim().isEmpty()) {
            return;
        }
        final String clean = text
                .replace("°C", " degrees Celsius")
                .replace("•", ",")
                .replace("≈", "about")
                .replaceAll("[\\r\\n]+", " ")
                .trim();

        final long estimatedSpeechMs = Math.min(10000L, Math.max(2600L, clean.length() * 75L));
        this.suppressInputUntilMs = System.currentTimeMillis() + estimatedSpeechMs + 1000L;

        ttsExecutor.submit(new Runnable() {
            @Override
            public void run() {
                try {
                    ensureTtsProcessStarted();
                    if (ttsWriter != null) {
                        suppressInputUntilMs = System.currentTimeMillis() + estimatedSpeechMs;
                        ttsWriter.write(clean);
                        ttsWriter.newLine();
                        ttsWriter.flush();
                    }
                } catch (Exception ex) {
                    shutdownTtsProcess();
                }
            }
        });
    }

    private void ensureTtsProcessStarted() throws IOException {
        if (ttsProcess != null && ttsProcess.isAlive() && ttsWriter != null) {
            return;
        }
        shutdownTtsProcess();
        String script = ""
                + "[Console]::InputEncoding = [System.Text.Encoding]::UTF8\n"
                + "Add-Type -AssemblyName System.Speech\n"
                + "$synth = New-Object System.Speech.Synthesis.SpeechSynthesizer\n"
                + "$synth.Rate = 1\n"
                + "while ($null -ne ($line = [Console]::In.ReadLine())) {\n"
                + "  if ($line.Trim().Length -gt 0) {\n"
                + "    $synth.SpeakAsyncCancelAll()\n"
                + "    $null = $synth.SpeakAsync($line)\n"
                + "  }\n"
                + "}\n";
        String encoded = Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE));
        ProcessBuilder pb = new ProcessBuilder(
                "powershell.exe",
                "-NoProfile",
                "-NonInteractive",
                "-ExecutionPolicy", "Bypass",
                "-EncodedCommand", encoded);
        ttsProcess = pb.start();
        ttsWriter = new BufferedWriter(new OutputStreamWriter(ttsProcess.getOutputStream(), StandardCharsets.UTF_8));
    }

    private void shutdownTtsProcess() {
        if (ttsWriter != null) {
            try {
                ttsWriter.close();
            } catch (IOException ignored) {
            }
            ttsWriter = null;
        }
        if (ttsProcess != null) {
            try {
                ttsProcess.destroyForcibly();
            } catch (Exception ignored) {
            }
            ttsProcess = null;
        }
    }

    private void notifyListening(final boolean isNowListening) {
        SwingUtilities.invokeLater(new Runnable() {
            @Override
            public void run() {
                for (VoiceListener listener : listeners) {
                    listener.onListeningChanged(isNowListening);
                }
            }
        });
    }

    private void notifyStatus(final String status, final boolean error) {
        this.lastStatus = status;
        SwingUtilities.invokeLater(new Runnable() {
            @Override
            public void run() {
                for (VoiceListener listener : listeners) {
                    listener.onStatusUpdated(status, error);
                }
            }
        });
    }

    private static String buildPowerShellRecognitionScript(String grammarFilePath, String assistantName) {
        String escapedPath = grammarFilePath.replace("'", "''");

        return ""
                + "[Console]::OutputEncoding = [System.Text.Encoding]::UTF8\n"
                + "try {\n"
                + "  Add-Type -AssemblyName System.Speech\n"
                + "  $phrases = Get-Content -LiteralPath '" + escapedPath + "' -Encoding UTF8 | Where-Object { $_ -and $_.Trim().Length -gt 0 }\n"
                + "  $rec = New-Object System.Speech.Recognition.SpeechRecognitionEngine\n"
                + "  try { $rec.UpdateRecognizerSetting('CFGConfidenceRejectionThreshold', 10) } catch {}\n"
                + "  $rec.InitialSilenceTimeout = [TimeSpan]::Zero\n"
                + "  $rec.BabbleTimeout = [TimeSpan]::Zero\n"
                + "  $rec.EndSilenceTimeout = [TimeSpan]::FromMilliseconds(450)\n"
                + "  $rec.EndSilenceTimeoutAmbiguous = [TimeSpan]::FromMilliseconds(600)\n"
                + "  $choices = New-Object System.Speech.Recognition.Choices\n"
                + "  foreach ($p in $phrases) { $choices.Add($p) }\n"
                + "  $gb = New-Object System.Speech.Recognition.GrammarBuilder($choices)\n"
                + "  $grammar = New-Object System.Speech.Recognition.Grammar($gb)\n"
                + "  $grammar.Name = 'SmartHomeCommands'\n"
                + "  $rec.LoadGrammar($grammar)\n"
                + "  $rec.SetInputToDefaultAudioDevice()\n"
                + "  $q = New-Object System.Collections.Concurrent.ConcurrentQueue[string]\n"
                + "  $tracker = [hashtable]::Synchronized(@{ Start = [DateTime]::UtcNow; Peak = 0 })\n"
                + "  $null = Register-ObjectEvent -InputObject $rec -EventName SpeechDetected -MessageData $tracker -Action {\n"
                + "    $Event.MessageData.Start = [DateTime]::UtcNow\n"
                + "    $Event.MessageData.Peak = 0\n"
                + "  }\n"
                + "  $null = Register-ObjectEvent -InputObject $rec -EventName AudioLevelUpdated -MessageData $tracker -Action {\n"
                + "    if ($EventArgs.AudioLevel -gt $Event.MessageData.Peak) { $Event.MessageData.Peak = $EventArgs.AudioLevel }\n"
                + "  }\n"
                + "  $null = Register-ObjectEvent -InputObject $rec -EventName SpeechHypothesized -MessageData $q -Action {\n"
                + "    if ($EventArgs.Result -and $EventArgs.Result.Text) { $Event.MessageData.Enqueue('HYPOTHESIS:' + $EventArgs.Result.Text) }\n"
                + "  }\n"
                + "  $null = Register-ObjectEvent -InputObject $rec -EventName SpeechRecognized -MessageData $q -Action {\n"
                + "    $r = $EventArgs.Result\n"
                + "    if ($r -and $r.Confidence -ge 0.24) {\n"
                + "      $Event.MessageData.Enqueue('RECOGNIZED:' + $r.Text + '|' + [Math]::Round($r.Confidence, 2) + '|Command')\n"
                + "    } elseif ($r) {\n"
                + "      $Event.MessageData.Enqueue('REJECTED:' + $r.Text)\n"
                + "    }\n"
                + "  }\n"
                + "  $null = Register-ObjectEvent -InputObject $rec -EventName SpeechRecognitionRejected -MessageData @{ Q = $q; T = $tracker } -Action {\n"
                + "    $r = $EventArgs.Result\n"
                + "    $elapsedMs = ([DateTime]::UtcNow - $Event.MessageData.T.Start).TotalMilliseconds\n"
                + "    $peak = $Event.MessageData.T.Peak\n"
                + "    $best = ''\n"
                + "    if ($r -and $r.Alternates -and $r.Alternates.Count -gt 0) { $best = $r.Alternates[0].Text }\n"
                + "    if ($elapsedMs -ge 380 -and $peak -ge 4) {\n"
                + "      $Event.MessageData.Q.Enqueue('UNRELATED:' + $best)\n"
                + "    } else {\n"
                + "      $Event.MessageData.Q.Enqueue('REJECTED:' + $best)\n"
                + "    }\n"
                + "  }\n"
                + "  $rec.RecognizeAsync([System.Speech.Recognition.RecognizeMode]::Multiple)\n"
                + "  [Console]::Out.WriteLine('READY:' + $rec.RecognizerInfo.Culture.Name)\n"
                + "  [Console]::Out.Flush()\n"
                + "  $ticks = 0\n"
                + "  while ($true) {\n"
                + "    $msg = $null\n"
                + "    while ($q.TryDequeue([ref]$msg)) {\n"
                + "      [Console]::Out.WriteLine($msg)\n"
                + "      [Console]::Out.Flush()\n"
                + "    }\n"
                + "    $ticks++\n"
                + "    if (($ticks % 10) -eq 0) {\n"
                + "      [Console]::Out.WriteLine('LEVEL:' + $rec.AudioLevel)\n"
                + "      [Console]::Out.Flush()\n"
                + "    }\n"
                + "    Start-Sleep -Milliseconds 60\n"
                + "  }\n"
                + "} catch {\n"
                + "  [Console]::Out.WriteLine('ERROR:' + $_.Exception.Message)\n"
                + "  [Console]::Out.Flush()\n"
                + "}\n";
    }
}
