/*
 * Copyright (c) 2026 by Naohide Sano, All rights reserved.
 *
 * Programmed by Naohide Sano
 */

package vavi.sound.midi.sw10;

import java.io.InputStream;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.Collections;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.ConcurrentLinkedQueue;

import javax.sound.midi.Instrument;
import javax.sound.midi.MidiChannel;
import javax.sound.midi.MidiMessage;
import javax.sound.midi.MidiUnavailableException;
import javax.sound.midi.Patch;
import javax.sound.midi.Receiver;
import javax.sound.midi.ShortMessage;
import javax.sound.midi.Soundbank;
import javax.sound.midi.Synthesizer;
import javax.sound.midi.SysexMessage;
import javax.sound.midi.Transmitter;
import javax.sound.midi.VoiceStatus;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.SourceDataLine;

/**
 * CASIO SW-10 Synthesizer.
 *
 * @author <a href="mailto:umjammer@gmail.com">Naohide Sano</a> (nsano)
 * @version 0.00 2026-03-12 nsano initial version <br>
 */
public class Sw10Synthesizer implements Synthesizer {

    private static final Logger logger = System.getLogger(Sw10Synthesizer.class.getName());

    private boolean isOpen;
    private SourceDataLine line;
    private Thread renderThread;
    private volatile boolean running;
    private final ConcurrentLinkedQueue<MidiMessage> messageQueue = new ConcurrentLinkedQueue<>();

    private final String dataFilePath = System.getProperty("vavi.sound.midi.sw10.datafile", "/usr/local/src/casio_sw-10/ROMSXGM.BIN");

    private Arena arena;
    private MemorySegment romData;
    private MemorySegment midiBuffer;
    
    private static long startTime;

    public static int getTime() {
        return (int) ((System.nanoTime() - startTime) / 1_000_000);
    }

    private static final String version;

    static {
        try {
            try (InputStream is = Sw10Synthesizer.class.getResourceAsStream("/META-INF/maven/vavi/vavi-sound-sw10/pom.properties")) {
                if (is != null) {
                    Properties props = new Properties();
                    props.load(is);
                    version = props.getProperty("version", "undefined in pom.properties");
                } else {
                    version = System.getProperty("vavi.test.version", "undefined");
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static class Sw10Info extends Info {
        protected Sw10Info() {
            super("CASIO SW-10", "Roman Pauer", "Software Synthesizer for CASIO SW-10", "Version " + version);
        }
    }

    static final Info info = new Sw10Info();

    @Override
    public Info getDeviceInfo() {
        return info;
    }

    @Override
    public void open() throws MidiUnavailableException {
        if (isOpen) return;

        try {
            arena = Arena.ofShared();
            
            Path romPath = Paths.get(dataFilePath);
            try (FileChannel channel = FileChannel.open(romPath, StandardOpenOption.READ)) {
                romData = channel.map(FileChannel.MapMode.READ_ONLY, 0, channel.size(), arena);
            }

            // 1: OutputBuffer, 2: ROMAddress, 3: Frequency, 4: Polyphony, 5: Effect
            Sw10Driver.setParameter(2, romData.address());
            
            midiBuffer = arena.allocate(65536);
            Sw10Driver.setParameter(1, midiBuffer.address());
            
            Sw10Driver.setParameter(3, 2); // 44100 Hz
            Sw10Driver.setParameter(4, 0x10 + 3); // 64 voices
            Sw10Driver.setParameter(5, 0x20 + 1); // Reverb 1
            
            MethodHandle getHandle = MethodHandles.lookup().findStatic(Sw10Synthesizer.class, "getTime", MethodType.methodType(int.class));
            MemorySegment getTimeStub = Linker.nativeLinker().upcallStub(getHandle, FunctionDescriptor.of(ValueLayout.JAVA_INT), arena);
            Sw10Driver.setFuncGetTime(getTimeStub);
            
            AudioFormat format = new AudioFormat(44100, 16, 2, true, false);
            DataLine.Info info = new DataLine.Info(SourceDataLine.class, format);
            line = (SourceDataLine) AudioSystem.getLine(info);
            line.open(format, 8192);
            line.start();

            startTime = System.nanoTime() - 1_000_000_000L; // Offset by 1 second like coredrv
            Sw10Driver.playbackStart();

            running = true;
            renderThread = new Thread(this::renderLoop);
            renderThread.setDaemon(true);
            renderThread.start();

            isOpen = true;
        } catch (Exception e) {
            throw new MidiUnavailableException(e.getMessage());
        }
    }

    private void renderLoop() {
        int outbufCounter = 0;
        int samplesPerCall = 256 << 2; // frequency = 2
        int bytesPerCall = 4 * samplesPerCall; // 4096

        byte[] byteBuffer = new byte[bytesPerCall];
        
        try (Arena renderArena = Arena.ofConfined()) {
            MemorySegment timeSeg = renderArena.allocate(4);
            MemorySegment dataSeg = renderArena.allocate(1);

            while (running) {
                MidiMessage message;
                while ((message = messageQueue.poll()) != null) {
                    byte[] data = message.getMessage();
                    int time = getTime();
                    timeSeg.set(ValueLayout.JAVA_INT_UNALIGNED.withOrder(ByteOrder.LITTLE_ENDIAN), 0, time);
                    for (byte b : data) {
                        dataSeg.set(ValueLayout.JAVA_BYTE, 0, b);
                        Sw10Driver.addMidiData(timeSeg, 4);
                        Sw10Driver.addMidiData(dataSeg, 1);
                    }
                }

                Sw10Driver.fillOutputBuffer(outbufCounter);
                
                int bufIndex = outbufCounter & 15;
                MemorySegment subBuffer = midiBuffer.asSlice((long) bufIndex * bytesPerCall, bytesPerCall);
                MemorySegment.copy(subBuffer, ValueLayout.JAVA_BYTE, 0, byteBuffer, 0, bytesPerCall);
                
                line.write(byteBuffer, 0, bytesPerCall);
                
                outbufCounter++;
            }
        }
    }

    @Override
    public void close() {
        if (!isOpen) return;

        Sw10Driver.playbackStop();

        running = false;
        try {
            if (renderThread != null) renderThread.join();
        } catch (InterruptedException e) {
            logger.log(Level.ERROR, e.getMessage(), e);
        }
        if (line != null) {
            line.stop();
            line.close();
        }
        if (arena != null) {
            arena.close();
            arena = null;
        }
        isOpen = false;
    }

    @Override
    public boolean isOpen() {
        return isOpen;
    }

    @Override
    public long getMicrosecondPosition() {
        return line != null ? line.getMicrosecondPosition() : 0;
    }

    @Override
    public int getMaxReceivers() {
        return -1;
    }

    @Override
    public int getMaxTransmitters() {
        return 0;
    }

    @Override
    public Receiver getReceiver() throws MidiUnavailableException {
        return new Sw10Receiver();
    }

    @Override
    public List<Receiver> getReceivers() {
        return Collections.singletonList(getReceiverImpl());
    }

    private Receiver getReceiverImpl() {
        return new Sw10Receiver();
    }

    @Override
    public Transmitter getTransmitter() throws MidiUnavailableException {
        throw new MidiUnavailableException("No transmitters");
    }

    @Override
    public List<Transmitter> getTransmitters() {
        return Collections.emptyList();
    }

    @Override
    public int getMaxPolyphony() {
        return 64;
    }

    @Override
    public long getLatency() {
        return 0;
    }

    @Override
    public MidiChannel[] getChannels() {
        return new MidiChannel[0];
    }

    @Override
    public VoiceStatus[] getVoiceStatus() {
        return new VoiceStatus[0];
    }

    @Override
    public boolean isSoundbankSupported(Soundbank soundbank) {
        return false;
    }

    @Override
    public boolean loadInstrument(Instrument instrument) {
        return false;
    }

    @Override
    public void unloadInstrument(Instrument instrument) {
    }

    @Override
    public boolean remapInstrument(Instrument from, Instrument to) {
        return false;
    }

    @Override
    public Soundbank getDefaultSoundbank() {
        return null;
    }

    @Override
    public Instrument[] getAvailableInstruments() {
        return new Instrument[0];
    }

    @Override
    public Instrument[] getLoadedInstruments() {
        return new Instrument[0];
    }

    @Override
    public boolean loadAllInstruments(Soundbank soundbank) {
        return false;
    }

    @Override
    public void unloadAllInstruments(Soundbank soundbank) {
    }

    @Override
    public boolean loadInstruments(Soundbank soundbank, Patch[] patchList) {
        return false;
    }

    @Override
    public void unloadInstruments(Soundbank soundbank, Patch[] patchList) {
    }

    private class Sw10Receiver implements Receiver {

        @Override
        public void send(MidiMessage message, long timeStamp) {
            try {
                if (message instanceof ShortMessage sm) {
                    ShortMessage copy = new ShortMessage();
                    copy.setMessage(sm.getStatus(), sm.getData1(), sm.getData2());
                    messageQueue.offer(copy);
                } else if (message instanceof SysexMessage sm) {
                    byte[] data = sm.getData();
                    if (data.length > 5 && data[0] == (byte) 0x7f) { // Universal Realtime
                        int c = data[1]; // 0x7f: Disregards channel
                        // Sub-ID, Sub-ID2
                        if (data[2] == 0x04 && data[3] == 0x01) { // Device Control / Master Volume
                            float gain = ((data[4] & 0x7f) | ((data[5] & 0x7f) << 7)) / 16383f;
                            logger.log(Level.DEBUG, "sysex volume: gain: %4.2f".formatted(gain));
                            if (line != null && line.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                                FloatControl gainControl = (FloatControl) line.getControl(FloatControl.Type.MASTER_GAIN);
                                float min = gainControl.getMinimum();
                                float max = gainControl.getMaximum();
                                float dB = (float) (Math.log10(gain > 0 ? gain : 0.0001) * 20.0);
                                gainControl.setValue(Math.max(min, Math.min(max, dB)));
                            }
                            return;
                        }
                    }
                    SysexMessage copy = new SysexMessage();
                    copy.setMessage(sm.getMessage(), sm.getLength());
                    messageQueue.offer(copy);
                }
            } catch (Exception e) {
                logger.log(Level.ERROR, e.getMessage(), e);
            }
        }

        @Override
        public void close() {
        }
    }
}
