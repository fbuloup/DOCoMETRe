[![CeCILL-B License](https://img.shields.io/badge/Licence-CeCILL--B-brightgreen)](https://github.com/fbuloup/DOCoMETRe/blob/master/LICENCE)
[![SWH](https://archive.softwareheritage.org/badge/origin/https://github.com/fbuloup/DOCoMETRe/)](https://archive.softwareheritage.org/browse/origin/?origin_url=https://github.com/fbuloup/DOCoMETRe/)

Welcome to DOCoMETRe software !

This software can be useful if you want to acquire signals based on ADwin or Arduino Uno devices. It can also be helpful to visualise and analyse acquired signals (e.g. filtering, points marking or features computation).

If you need more informations on DOCoMETRe, please check this [overview](https://raw.githubusercontent.com/fbuloup/Docometre/master/Docometre.Overview/Overview.pdf) !

Need more details on installation procedure ? Follow this [link](https://raw.githubusercontent.com/fbuloup/Docometre/master/Docometre.Installation/Installation.pdf).

Videos tutorials ? It's [here](https://github.com/fbuloup/DOCoMETRe/wiki/videos)

To download DOCoMETRe, please follow the link related to your platform :

* [Linux64](https://github.com/fbuloup/docometre-release/releases/download/docometre/DocometreLinux.zip) (tested with Ubuntu 24.04 LTS)
* [MacOSX Apple Silicon (M1, M2...) - DMG file](https://github.com/fbuloup/docometre-release/releases/download/docometre/DOCoMETRe-AppleSilicon.dmg)
* [MacOSX Apple Silicon (M1, M2...)](https://github.com/fbuloup/docometre-release/releases/download/docometre/DocometreMacOS-AppleSilicon.zip)
* [MacOSX - DMG file](https://github.com/fbuloup/docometre-release/releases/download/docometre/DOCoMETRe.dmg)
* [MacOSX](https://github.com/fbuloup/docometre-release/releases/download/docometre/DocometreMacOS.zip)
* [Win64](https://github.com/fbuloup/docometre-release/releases/download/docometre/DocometreWindows.zip)

<ins>**You are using OSX ?**</ins> You could unfortunately get an error the first time you launch DOCoMETRe.
Please read this page to get a solution : [note for OSX users](https://github.com/fbuloup/DOCoMETRe/wiki/Note-for-OSX-Users).

There is no installer : simply unzip downloaded file and copy/paste resulting folder where you want, but in a folder where you have all rights.

DOCoMETRe stands for "Dispositif d'Observation et de COntrôle du Mouvement En Temps Réel". It's obviously a very bad acronym, but has the advantage to evoke a meter device ! It is composed of a multiplatform software developed in Java using [Eclipse RCP](https://wiki.eclipse.org/Rich_Client_Platform) framework and for now is able to handle these hardwares : 

* [ADwin Gold](https://www.adwin.de/us/products/gold1.html) and [ADwin Gold II](https://www.adwin.de/us/products/gold2.html) 
* [ADwin Pro](https://www.adwin.de/us/products/pro1total.html) and [ADwin Pro II](https://www.adwin.de/us/products/pro2total.html)
* [Arduino UNO R3 and R4 (Wifi and Minima)](https://store.arduino.cc/arduino-uno-rev3) (with support for [ADS1115](https://www.adafruit.com/product/1085?srsltid=AfmBOoqnt6zaNOScCpEz-Lrld_ugPS9gVksIbEYY5uhDtfzFVi7tzfjg), ADC 16bits - I2C)
* [Portenta Machine Control](https://store.arduino.cc/products/arduino-portenta-machine-control?selectedStore=eu)

Enhanced Arduino Uno with support for [MCP4725](https://www.microchip.com/en-us/product/MCP4725) (DAC 12 bits - I2C) or [Teensy 4.0](https://www.pjrc.com/store/teensy40.html) support are planned.

If you want to use DOCoMETRe, you must first download Java 21 or later from [AdoptOpenJDK](https://adoptopenjdk.net), [Azul](https://www.azul.com/downloads/?package=jre), [Amazon](https://docs.aws.amazon.com/corretto/index.html), [Liberica](https://bell-sw.com), [OpenJDK](https://openjdk.java.net) or [Oracle](https://www.oracle.com/fr/java/technologies/downloads/#java17).

You can find direct Oracle JDK 21 links below :

* [Windows 64](https://docometre.ism.univ-amu.fr/java-releases/jdk-21_windows-x64_bin.exe)
* [Linux Debian 64](https://docometre.ism.univ-amu.fr/java-releases/jdk-21_linux-x64_bin.deb)
* [Linux RPM 64](https://docometre.ism.univ-amu.fr/java-releases/jdk-21_linux-x64_bin.rpm)
* [Mac OS](https://docometre.ism.univ-amu.fr/java-releases/jdk-21_macos-x64_bin.dmg)
* [Mac OS Apple Silicon](https://download.oracle.com/java/21/latest/jdk-21_macos-aarch64_bin.dmg)

<ins>**Mac with Apple Silicon (M1, M2...) ?**</ins> The Apple Silicon version of DOCoMETRe needs an Apple Silicon (aarch64) Java, the Intel version an Intel (x64) Java.

If you want to use Python as mathengine, please use 3.10.4 version. You can find direct links below :

* [Windows 64](https://docometre.ism.univ-amu.fr/python-releases/python-3.10.4-amd64.exe)
* [Mac OS](https://docometre.ism.univ-amu.fr/python-releases/python-3.10.4-macos11.pkg)

Hope you will appreciate this software :-)
