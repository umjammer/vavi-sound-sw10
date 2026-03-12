[![Release](https://jitpack.io/v/umjammer/vavi-sound-sw10.svg)](https://jitpack.io/#umjammer/vavi-sound-sw10)
[![Java CI](https://github.com/umjammer/vavi-sound-sw10/actions/workflows/maven.yml/badge.svg)](https://github.com/umjammer/vavi-sound-sw10/actions/workflows/maven.yml)
[![CodeQL](https://github.com/umjammer/vavi-sound-sw10/actions/workflows/codeql.yml/badge.svg)](https://github.com/umjammer/vavi-sound-sw10/actions/workflows/codeql.yml)
![Java](https://img.shields.io/badge/Java-25-b07219)

# vavi-sound-sw10

CASIO SW-10 Software Synthesizer powered by [casio_sw-10](https://github.com/M-HT/casio_sw-10)

## Install

 * [maven](https://jitpack.io/#umjammer/vavi-sound-sw10)

### Casio SW-10

```shell
$ git clone https://github.com/M-HT/casio_sw-10
$ cd casio_sw-10/sw10_coredrv
$ vi Makefile
```

```diff
diff --git a/sw10_coredrv/Makefile b/sw10_coredrv/Makefile
index e48056e..91d7c44 100644
--- a/sw10_coredrv/Makefile
+++ b/sw10_coredrv/Makefile
@@ -1,8 +1,11 @@
-all: sw10_coredrv
+all: sw10_coredrv libsw10_coredrv.dylib
 
 sw10_coredrv: sw10_coredrv.c ../VLSG/VLSG.c ../VLSG/VLSG.h
        $(CC) -O2 -Wall -o sw10_coredrv sw10_coredrv.c ../VLSG/VLSG.c -I../VLSG -lpthread -framework CoreMIDI -framework CoreFoundation -framework AudioToolbox
 
+libsw10_coredrv.dylib: sw10_coredrv.c ../VLSG/VLSG.c ../VLSG/VLSG.h
+       $(CC) -O2 -Wall -dynamicllb -o libsw10_coredrv.dylib sw10_coredrv.c ../VLSG/VLSG.c -I../VLSG -lpthread -framework CoreMIDI -framework CoreFoundation -framework AudioToolbox
+
 .PHONY: clean
 clean:
-       rm -f sw10_coredrv
+       rm -f sw10_coredrv libsw10_coredrv.dylib
```

```shell
$ make
$ ls
Makefile  libsw10_coredrv.dylib  sw10_coredrv  sw10_coredrv.c
```

## Usage

### system property

`vavi.sound.midi.sw10.datafile` ... specify data file path.

e.g.

`System.setProperty("vavi.sound.midi.sw10.datafile", "/usr/local/src/casio_sw/ROMSXGM.BIN")`

### jvm arg

`Djava.library.path` ... specify shared library location.

e.g.

`-Djava.library.path=/usr/local/src/casio_sw-10/sw10_coredrv`

### sample

* [sample](src/test/java/vavi/sound/midi/sw10/TestCase.java)

## References

- [original](https://github.com/M-HT/casio_sw-10)

## TODO
