package vavi.sound.midi.sw10;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;

public class Sw10Driver {

    private static final Arena arena = Arena.ofAuto();
    private static final SymbolLookup lookup;
    private static final Linker linker = Linker.nativeLinker();

    static {
        System.loadLibrary("sw10_coredrv");
        lookup = SymbolLookup.loaderLookup();
    }

    private static MethodHandle getHandle(String name, FunctionDescriptor desc) {
        return linker.downcallHandle(lookup.find(name).orElseThrow(() -> new UnsatisfiedLinkError("Symbol not found: " + name)), desc);
    }

    private static final MethodHandle VLSG_GetVersion = getHandle("VLSG_GetVersion", FunctionDescriptor.of(ValueLayout.JAVA_INT));
    private static final MethodHandle VLSG_GetName = getHandle("VLSG_GetName", FunctionDescriptor.of(ValueLayout.ADDRESS));
    private static final MethodHandle VLSG_SetFunc_GetTime = getHandle("VLSG_SetFunc_GetTime", FunctionDescriptor.ofVoid(ValueLayout.ADDRESS));
    private static final MethodHandle VLSG_SetParameter = getHandle("VLSG_SetParameter", FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_LONG));
    private static final MethodHandle VLSG_PlaybackStart = getHandle("VLSG_PlaybackStart", FunctionDescriptor.of(ValueLayout.JAVA_INT));
    private static final MethodHandle VLSG_PlaybackStop = getHandle("VLSG_PlaybackStop", FunctionDescriptor.of(ValueLayout.JAVA_INT));
    private static final MethodHandle VLSG_AddMidiData = getHandle("VLSG_AddMidiData", FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle VLSG_FillOutputBuffer = getHandle("VLSG_FillOutputBuffer", FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));

    public static int getVersion() {
        try {
            return (int) VLSG_GetVersion.invokeExact();
        } catch (Throwable e) { throw new RuntimeException(e); }
    }

    public static String getName() {
        try {
            MemorySegment str = (MemorySegment) VLSG_GetName.invokeExact();
            return str.getString(0);
        } catch (Throwable e) { throw new RuntimeException(e); }
    }

    public static void setFuncGetTime(MemorySegment funcPtr) {
        try {
            VLSG_SetFunc_GetTime.invokeExact(funcPtr);
        } catch (Throwable e) { throw new RuntimeException(e); }
    }

    public static int setParameter(int type, long value) {
        try {
            return (int) VLSG_SetParameter.invokeExact(type, value);
        } catch (Throwable e) { throw new RuntimeException(e); }
    }

    public static int playbackStart() {
        try {
            return (int) VLSG_PlaybackStart.invokeExact();
        } catch (Throwable e) { throw new RuntimeException(e); }
    }

    public static int playbackStop() {
        try {
            return (int) VLSG_PlaybackStop.invokeExact();
        } catch (Throwable e) { throw new RuntimeException(e); }
    }

    public static void addMidiData(MemorySegment ptr, int len) {
        try {
            VLSG_AddMidiData.invokeExact(ptr, len);
        } catch (Throwable e) { throw new RuntimeException(e); }
    }

    public static int fillOutputBuffer(int outputBufferCounter) {
        try {
            return (int) VLSG_FillOutputBuffer.invokeExact(outputBufferCounter);
        } catch (Throwable e) { throw new RuntimeException(e); }
    }
}