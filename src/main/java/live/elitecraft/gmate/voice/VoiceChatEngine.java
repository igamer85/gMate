package live.elitecraft.gmate.voice;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import javax.sound.sampled.*;
import live.elitecraft.gmate.config.GmateConfig;
import live.elitecraft.gmate.core.model.VoiceChannel;
import live.elitecraft.gmate.core.state.GmateSessionStore;
import org.lwjgl.openal.*;

public class VoiceChatEngine {
    public static final AudioFormat FORMAT = new AudioFormat(16000.0f, 16, 1, true, false);
    private static final int RATE = 16000, FRAME_SAMPLES = 320, FRAME_BYTES = 640;

    private static volatile boolean audioAvailable = true, running = false;
    private static volatile String audioStatus = "Ready";
    private static volatile Consumer<String> audioSender;
    private static volatile Thread captureThread;
    private static final Map<String, Long> SPEAKING_UNTIL = new ConcurrentHashMap<>();
    private static final ConcurrentLinkedQueue<byte[]> AL_QUEUE = new ConcurrentLinkedQueue<>();
    private static int alSource = 0;

    public static void setAudioSender(Consumer<String> sender) { audioSender = sender; syncCaptureState(); }

    public static void syncCaptureState() {
        GmateSessionStore s = GmateSessionStore.get();
        boolean active = s.activeVoiceChannel != VoiceChannel.OFF && !s.selfMuted && audioSender != null;
        if (active && !running) startCaptureLoop();
        else if (!active && running) stopCaptureLoop();
    }

    private static synchronized void startCaptureLoop() {
        if (running) return;
        running = true;
        captureThread = new Thread(() -> {
            long alDev = 0L;
            TargetDataLine jMic = null;
            try {
                // 1. Primary: LWJGL OpenAL Capture (MojoLauncher Android + PC: try 16k, 48k, 44.1k)
                int capRate = RATE;
                int[] rates = { 16000, 48000, 44100 };
                String defDev = null;
                try { defDev = ALC10.alcGetString(0L, ALC11.ALC_CAPTURE_DEFAULT_DEVICE_SPECIFIER); } catch (Throwable ignored) {}
                for (int r : rates) {
                    try { alDev = ALC11.alcCaptureOpenDevice((CharSequence) null, r, AL10.AL_FORMAT_MONO16, r / 4); } catch (Throwable ignored) { alDev = 0L; }
                    if (alDev == 0L && defDev != null && !defDev.isEmpty()) {
                        try { alDev = ALC11.alcCaptureOpenDevice(defDev, r, AL10.AL_FORMAT_MONO16, r / 4); } catch (Throwable ignored) { alDev = 0L; }
                    }
                    if (alDev != 0L) { capRate = r; break; }
                }

                if (alDev != 0L) {
                    ALC11.alcCaptureStart(alDev);
                    audioAvailable = true;
                    audioStatus = "Mic Active (" + (capRate / 1000) + "kHz)";
                    int capSamples = Math.max(FRAME_SAMPLES, (capRate * 20) / 1000);
                    ByteBuffer bb = ByteBuffer.allocateDirect(capSamples * 2).order(ByteOrder.LITTLE_ENDIAN);
                    byte[] raw = new byte[capSamples * 2];
                    byte[] out = new byte[FRAME_BYTES];
                    GmateSessionStore s = GmateSessionStore.get();
                    while (running && s.activeVoiceChannel != VoiceChannel.OFF && !s.selfMuted) {
                        int avail = ALC10.alcGetInteger(alDev, ALC11.ALC_CAPTURE_SAMPLES);
                        if (avail >= capSamples) {
                            bb.clear();
                            ALC11.alcCaptureSamples(alDev, bb, capSamples);
                            bb.rewind(); bb.get(raw);
                            if (capRate == RATE) {
                                processMicFrame(s, raw, FRAME_BYTES);
                            } else {
                                // Fast linear downsample to 16kHz PCM16
                                for (int i = 0; i < FRAME_SAMPLES; i++) {
                                    int srcIdx = Math.min(capSamples - 1, (i * capSamples) / FRAME_SAMPLES) * 2;
                                    out[i * 2] = raw[srcIdx];
                                    out[i * 2 + 1] = raw[srcIdx + 1];
                                }
                                processMicFrame(s, out, FRAME_BYTES);
                            }
                        } else {
                            Thread.sleep(10);
                        }
                    }
                    return;
                }

                // 2. Fallback: Java Sound (Desktop PC)
                DataLine.Info info = new DataLine.Info(TargetDataLine.class, FORMAT);
                if (!AudioSystem.isLineSupported(info)) {
                    audioAvailable = false;
                    audioStatus = "No Mic (Check App Permission)";
                    return;
                }
                jMic = (TargetDataLine) AudioSystem.getLine(info);
                jMic.open(FORMAT, FRAME_BYTES * 4);
                jMic.start();
                audioAvailable = true;
                audioStatus = "Mic Active (PC)";
                byte[] buf = new byte[FRAME_BYTES];
                GmateSessionStore s = GmateSessionStore.get();
                while (running && s.activeVoiceChannel != VoiceChannel.OFF && !s.selfMuted) {
                    int read = jMic.read(buf, 0, buf.length);
                    if (read > 0) processMicFrame(s, buf, read);
                }
            } catch (Throwable t) {
                audioAvailable = false;
                audioStatus = "Mic Error (Check Permission)";
            } finally {
                running = false;
                if (alDev != 0L) {
                    try { ALC11.alcCaptureStop(alDev); } catch (Throwable ignored) {}
                    try { ALC11.alcCaptureCloseDevice(alDev); } catch (Throwable ignored) {}
                }
                if (jMic != null) {
                    try { jMic.stop(); } catch (Throwable ignored) {}
                    try { jMic.close(); } catch (Throwable ignored) {}
                }
            }
        }, "gmate-vc-capture");
        captureThread.setDaemon(true);
        captureThread.start();
    }

    private static void processMicFrame(GmateSessionStore s, byte[] buf, int read) {
        if (computeRms(buf, read) > 220) {
            markSpeaking(s.username);
            Consumer<String> sender = audioSender;
            if (sender != null) {
                byte[] out = (read == buf.length) ? buf : Arrays.copyOf(buf, read);
                sender.accept(Base64.getEncoder().encodeToString(out));
            }
        }
    }

    private static synchronized void stopCaptureLoop() {
        running = false;
        Thread t = captureThread; captureThread = null;
        if (t != null) t.interrupt();
    }

    public static void playIncomingPcm(String sender, String base64Pcm) {
        if (sender == null || sender.isBlank() || base64Pcm == null || base64Pcm.isEmpty()) return;
        GmateSessionStore s = GmateSessionStore.get();
        if (s.activeVoiceChannel == VoiceChannel.OFF || sender.equalsIgnoreCase(s.username)) return;
        markSpeaking(sender);
        try {
            byte[] pcm = Base64.getDecoder().decode(base64Pcm);
            applyVolume(pcm, pcm.length, Math.max(0f, Math.min(1.5f, GmateConfig.get().masterVoiceVolume)));
            if (AL_QUEUE.size() < 40) AL_QUEUE.offer(pcm);
        } catch (Throwable ignored) {}
    }

    public static void tickPlayback() {
        if (AL_QUEUE.isEmpty() && alSource == 0) return;
        try {
            if (ALC10.alcGetCurrentContext() == 0L) return;
            if (alSource == 0) {
                alSource = AL10.alGenSources();
                AL10.alSourcei(alSource, AL10.AL_SOURCE_RELATIVE, AL10.AL_TRUE);
            }
            int proc = AL10.alGetSourcei(alSource, AL10.AL_BUFFERS_PROCESSED);
            while (proc-- > 0) AL10.alDeleteBuffers(AL10.alSourceUnqueueBuffers(alSource));

            byte[] pcm;
            while ((pcm = AL_QUEUE.poll()) != null) {
                int buf = AL10.alGenBuffers();
                ByteBuffer bb = ByteBuffer.allocateDirect(pcm.length).order(ByteOrder.LITTLE_ENDIAN);
                bb.put(pcm).flip();
                AL10.alBufferData(buf, AL10.AL_FORMAT_MONO16, bb, RATE);
                AL10.alSourceQueueBuffers(alSource, buf);
            }
            if (AL10.alGetSourcei(alSource, AL10.AL_BUFFERS_QUEUED) > 0
                    && AL10.alGetSourcei(alSource, AL10.AL_SOURCE_STATE) != AL10.AL_PLAYING) {
                AL10.alSourcePlay(alSource);
            }
        } catch (Throwable ignored) {}
    }

    public static void markSpeaking(String u) { if (u != null && !u.isBlank()) SPEAKING_UNTIL.put(u, System.currentTimeMillis() + 350L); }
    public static List<String> getActiveSpeakers() {
        long now = System.currentTimeMillis();
        SPEAKING_UNTIL.entrySet().removeIf(e -> e.getValue() < now);
        return new ArrayList<>(SPEAKING_UNTIL.keySet());
    }
    public static boolean isAudioAvailable() { return audioAvailable; }
    public static String getAudioStatus() { return audioStatus; }

    private static long computeRms(byte[] b, int len) {
        long sum = 0; int n = 0;
        for (int i = 0; i + 1 < len; i += 2) { short s = (short)((b[i]&0xFF)|(b[i+1]<<8)); sum += (long)s*s; n++; }
        return n == 0 ? 0 : (long) Math.sqrt((double) sum / n);
    }
    private static void applyVolume(byte[] b, int len, float g) {
        if (Math.abs(g - 1f) < 0.01f) return;
        for (int i = 0; i + 1 < len; i += 2) {
            int v = Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, Math.round((short)((b[i]&0xFF)|(b[i+1]<<8)) * g)));
            b[i] = (byte)(v & 0xFF); b[i+1] = (byte)((v >>> 8) & 0xFF);
        }
    }
}
