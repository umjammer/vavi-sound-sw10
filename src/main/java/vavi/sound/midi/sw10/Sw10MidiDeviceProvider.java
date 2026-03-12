/*
 * Copyright (c) 2026 by Naohide Sano, All rights reserved.
 *
 * Programmed by Naohide Sano
 */

package vavi.sound.midi.sw10;

import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import javax.sound.midi.MidiDevice;
import javax.sound.midi.spi.MidiDeviceProvider;

import static java.lang.System.getLogger;


/**
 * CASIO SW-10 MidiDeviceProvider.
 *
 * @author <a href="mailto:umjammer@gmail.com">Naohide Sano</a> (nsano)
 * @version 0.00 260212 nsano initial version <br>
 */
public class Sw10MidiDeviceProvider extends MidiDeviceProvider {

    private static final Logger logger = getLogger(Sw10MidiDeviceProvider.class.getName());

    /** CASIO */
    public final static int MANUFACTURER_ID = 0x44;

    /** */
    private static final MidiDevice.Info[] infos = { Sw10Synthesizer.info };

    @Override
    public MidiDevice.Info[] getDeviceInfo() {
        return infos;
    }

    @Override
    public MidiDevice getDevice(MidiDevice.Info info) throws IllegalArgumentException {

        if (info == Sw10Synthesizer.info) {
logger.log(Level.DEBUG, "★1 info: " + info);
            Sw10Synthesizer synthesizer = new Sw10Synthesizer();
            return synthesizer;
        } else {
logger.log(Level.DEBUG, "★1 here: " + info);
            throw new IllegalArgumentException();
        }
    }
}
