/*******************************************************************************
 * Copyright or © or Copr. Institut des Sciences du Mouvement 
 * (CNRS & Aix Marseille Université)
 * 
 * The DOCoMETER Software must be used with a real time data acquisition 
 * system marketed by ADwin (ADwin Pro and Gold, I and II) or an Arduino 
 * Uno. This software, created within the Institute of Movement Sciences, 
 * has been developed to facilitate their use by a "neophyte" public in the 
 * fields of industrial computing and electronics.  Students, researchers or 
 * engineers can configure this acquisition system in the best possible 
 * conditions so that it best meets their experimental needs. 
 * 
 * This software is governed by the CeCILL-B license under French law and
 * abiding by the rules of distribution of free software.  You can  use, 
 * modify and/ or redistribute the software under the terms of the CeCILL-B
 * license as circulated by CEA, CNRS and INRIA at the following URL
 * "http://www.cecill.info". 
 * 
 * As a counterpart to the access to the source code and  rights to copy,
 * modify and redistribute granted by the license, users are provided only
 * with a limited warranty  and the software's author,  the holder of the
 * economic rights,  and the successive licensors  have only  limited
 * liability. 
 * 
 * In this respect, the user's attention is drawn to the risks associated
 * with loading,  using,  modifying and/or developing or reproducing the
 * software by the user in light of its specific status of free software,
 * that may mean  that it is complicated to manipulate,  and  that  also
 * therefore means  that it is reserved for developers  and  experienced
 * professionals having in-depth computer knowledge. Users are therefore
 * encouraged to load and test the software's suitability as regards their
 * requirements in conditions enabling the security of their systems and/or 
 * data to be ensured and,  more generally, to use and operate it in the 
 * same conditions as regards security. 
 * 
 * The fact that you are presently reading this means that you have had
 * knowledge of the CeCILL-B license and that you accept its terms.
 * 
 * Contributors:
 *  - Frank Buloup - frank.buloup@univ-amu.fr - initial API and implementation [25/03/2020]
 ******************************************************************************/
package fr.univamu.ism.docometre.dacqsystems.arduinouno;

import java.util.Locale;

import org.eclipse.core.runtime.preferences.DefaultScope;
import org.eclipse.core.runtime.preferences.IEclipsePreferences;

import fr.univamu.ism.docometre.Activator;
import fr.univamu.ism.docometre.dacqsystems.DACQConfiguration;
import fr.univamu.ism.docometre.dacqsystems.DACQConfigurationProperties;
import fr.univamu.ism.docometre.dacqsystems.Property;

public final class ArduinoUnoDACQConfigurationProperties extends Property {
	
	public static final ArduinoUnoDACQConfigurationProperties BUILDER_PATH = new ArduinoUnoDACQConfigurationProperties("ArduinoUnoDACQConfigurationProperties.BUILDER_PATH", ArduinoUnoMessages.BuilderPath_Label, ArduinoUnoMessages.BuilderPath_Tooltip, "(.)+");
	public static final ArduinoUnoDACQConfigurationProperties AVRDUDE_PATH = new ArduinoUnoDACQConfigurationProperties("ArduinoUnoDACQConfigurationProperties.AVRDUDE_PATH", ArduinoUnoMessages.AVRDudePath_Label, ArduinoUnoMessages.AVRDudePath_Tooltip, "(.)+");
	public static final ArduinoUnoDACQConfigurationProperties ARDUINOCLI_PATH = new ArduinoUnoDACQConfigurationProperties("ArduinoUnoDACQConfigurationProperties.ARDUINOCLI_PATH", ArduinoUnoMessages.ArduinoCLIPath_Label, ArduinoUnoMessages.ArduinoCLIPath_Tooltip, "(.)+");
	public static final ArduinoUnoDACQConfigurationProperties USE_ARDUINOCLI = new ArduinoUnoDACQConfigurationProperties("ArduinoUnoDACQConfigurationProperties.USE_ARDUINOCLI", ArduinoUnoMessages.UseArduinoCLI_Label, ArduinoUnoMessages.UseArduinoCLI_Tooltip, "^(true|false)$", "true:false");	
	public static final ArduinoUnoDACQConfigurationProperties DEVICE_PATH = new ArduinoUnoDACQConfigurationProperties("ArduinoUnoDACQConfigurationProperties.DEVICE_PATH", ArduinoUnoMessages.DevicePath_Label, ArduinoUnoMessages.DevicePath_Tooltip, isWindows()?"^COM\\d+$":"(.)+");
	public static final ArduinoUnoDACQConfigurationProperties BAUD_RATE = new ArduinoUnoDACQConfigurationProperties("ArduinoUnoDACQConfigurationProperties.BAUD_RATE", ArduinoUnoMessages.DeviceBaudRate_Label, ArduinoUnoMessages.DeviceBaudRate_Tooltip, "^(300|600|1200|2400|4800|9600|14400|19200|28800|38400|57600|115200|230400|250000|460800|500000|921600|1000000|1500000|2000000)$", "300:600:1200:2400:4800:9600:14400:19200:28800:38400:57600:115200:230400:250000:460800:500000:921600:1000000:1500000:2000000");
	public static final ArduinoUnoDACQConfigurationProperties GLOBAL_FREQUENCY = new ArduinoUnoDACQConfigurationProperties("ArduinoUnoDACQConfigurationProperties.GLOBAL_FREQUENCY", ArduinoUnoMessages.GlobalFrequency_Label, ArduinoUnoMessages.GlobalFrequency_Tooltip, "(^\\d{1,10}$)");
	public static final ArduinoUnoDACQConfigurationProperties LIBRARIES_ABSOLUTE_PATH = new ArduinoUnoDACQConfigurationProperties("ArduinoUnoDACQConfigurationProperties.LIBRARIES_ABSOLUTE_PATH", ArduinoUnoMessages.LibrariesAbsolutePath_Label, ArduinoUnoMessages.LibrariesAbsolutePath_Tooltip, "(.)+", true);
	public static final ArduinoUnoDACQConfigurationProperties USER_LIBRARIES_ABSOLUTE_PATH = new ArduinoUnoDACQConfigurationProperties("ArduinoUnoDACQConfigurationProperties.USER_LIBRARIES_ABSOLUTE_PATH", ArduinoUnoMessages.UserLibrariesAbsolutePath_Label, ArduinoUnoMessages.UserLibrariesAbsolutePath_Tooltip, "(.)+");
	public static final ArduinoUnoDACQConfigurationProperties REVISION = new ArduinoUnoDACQConfigurationProperties("ArduinoUnoDACQConfigurationProperties.REVISION", ArduinoUnoMessages.Revision_Label, ArduinoUnoMessages.Revision_Tooltip, "^(R3|R4_WIFI|R4_MINIMA|PMC)$", "R3:R4_WIFI:R4_MINIMA:PMC");

	public static String BAUD_RATE_300 = "300";
	public static String BAUD_RATE_600 = "600";
	public static String BAUD_RATE_1200 = "1200";
	public static String BAUD_RATE_2400 = "2400";
	public static String BAUD_RATE_4800 = "4800";
	public static String BAUD_RATE_9600 = "9600";
	public static String BAUD_RATE_14400 = "14400";
	public static String BAUD_RATE_19200 = "19200";
	public static String BAUD_RATE_28800 = "28800";
	public static String BAUD_RATE_38400 = "38400";
	public static String BAUD_RATE_57600 = "57600";
	public static String BAUD_RATE_115200 = "115200";
	public static String BAUD_RATE_230400 = "230400";
	public static String BAUD_RATE_250000 = "250000";
	public static String BAUD_RATE_460800 = "460800";
	public static String BAUD_RATE_500000 = "500000";
	public static String BAUD_RATE_921600 = "921600";
	public static String BAUD_RATE_1000000 = "1000000";
	public static String BAUD_RATE_1500000 = "1500000";
	public static String BAUD_RATE_2000000 = "2000000";
	public static String[] BAUD_RATES = new String[] {
		    BAUD_RATE_300,
		    BAUD_RATE_600,
		    BAUD_RATE_1200,
		    BAUD_RATE_2400,
		    BAUD_RATE_4800,
		    BAUD_RATE_9600,
		    BAUD_RATE_14400,
		    BAUD_RATE_19200,
		    BAUD_RATE_28800,
		    BAUD_RATE_38400,
		    BAUD_RATE_57600,
		    BAUD_RATE_115200,
		    BAUD_RATE_230400,
		    BAUD_RATE_250000,
		    BAUD_RATE_460800,
		    BAUD_RATE_500000,
		    BAUD_RATE_921600,
		    BAUD_RATE_1000000,
		    BAUD_RATE_1500000,
		    BAUD_RATE_2000000
		};
	/**
	 * Operating system read from the Java system properties, not from the Eclipse platform : this class is used in the
	 * static initialization of its fields (DEVICE_PATH), which must work without a running platform (unit tests)
	 * @return true if the operating system is Windows (serial ports COM1, COM2...)
	 */
	private static boolean isWindows() {
		return System.getProperty("os.name", "").toLowerCase(Locale.ENGLISH).startsWith("windows");
	}
	
	public static String REVISION_R3 = "R3";
	public static String REVISION_R4_WIFI = "R4_WIFI";
	public static String REVISION_R4_MINIMA = "R4_MINIMA";
	// Portenta Machine Control (Portenta H7, Arduino Pro)
	public static String REVISION_PMC = "PMC";
	public static String[] REVISIONS = new String[] { REVISION_R3, REVISION_R4_WIFI, REVISION_R4_MINIMA, REVISION_PMC };
	// Boards displayed to the user, same order as REVISIONS : the revisions saved in the DACQ configurations do not change
	public static String[] REVISIONS_LABELS = new String[] { ArduinoUnoMessages.Revision_UnoR3, ArduinoUnoMessages.Revision_UnoR4WiFi, ArduinoUnoMessages.Revision_UnoR4Minima, ArduinoUnoMessages.Revision_PMC };

	/**
	 * @param revision a revision of REVISIONS, as saved in the DACQ configurations
	 * @return the board displayed to the user (e.g. "Uno R4 WiFi" for R4_WIFI), or revision itself if it is unknown
	 */
	public static String getRevisionLabel(String revision) {
		for (int i = 0; i < REVISIONS.length; i++) if(REVISIONS[i].equals(revision)) return REVISIONS_LABELS[i];
		return revision;
	}

	/**
	 * @param revisionLabel a board displayed to the user (see REVISIONS_LABELS)
	 * @return the corresponding revision of REVISIONS, saved in the DACQ configurations, or revisionLabel itself if it is
	 * not a displayed board
	 */
	public static String getRevision(String revisionLabel) {
		for (int i = 0; i < REVISIONS_LABELS.length; i++) if(REVISIONS_LABELS[i].equals(revisionLabel)) return REVISIONS[i];
		return revisionLabel;
	}
	
	/**
	 * @return true if the revision is the Portenta Machine Control
	 */
	public static boolean isPMC(String revision) {
		return REVISION_PMC.equals(revision);
	}
	
	/**
	 * @return true if the board of the revision has an ARM microcontroller (Uno R4 WiFi and Minima, Portenta Machine
	 * Control) : int on 32 bits, floats written with snprintf(), messages of the real time loop sent by loop() (see
	 * SerialMessages in ArduinoUnoProcess)
	 */
	public static boolean isARM(String revision) {
		return REVISION_R4_WIFI.equals(revision) || REVISION_R4_MINIMA.equals(revision) || REVISION_PMC.equals(revision);
	}
	
	/**
	 * @return true if the serial port of the board of the revision is the native USB of its microcontroller (Uno R4
	 * Minima, Portenta Machine Control) : uploaded with dfu-util (failure given by its exit code only, it can write
	 * errors on success), port created again by the board after the upload (opened with retries), opening it at
	 * 1200 bauds starts the bootloader
	 */
	public static boolean isNativeUSB(String revision) {
		return REVISION_R4_MINIMA.equals(revision) || REVISION_PMC.equals(revision);
	}
	
	/**
	 * @return the fully qualified board name of the revision for arduino-builder and arduino-cli (Uno R3 by default)
	 */
	public static String getFullyQualifiedBoardName(String revision) {
		if(REVISION_R4_WIFI.equals(revision)) return "arduino:renesas_uno:unor4wifi";
		if(REVISION_R4_MINIMA.equals(revision)) return "arduino:renesas_uno:minima";
		if(REVISION_PMC.equals(revision)) return "arduino:mbed_portenta:envie_m7";
		return "arduino:avr:uno";
	}
	
	/**
	 * @return true if the compiled sketch is uploaded as a .bin file (arduino-cli, Uno R4 WiFi and Minima, Portenta
	 * Machine Control), false if it is uploaded as a .hex file (avrdude or arduino-cli, Uno R3)
	 */
	public static boolean isUploadedAsBinFile(String revision) {
		return isARM(revision);
	}
	
	/*
	 * Default value of a preference of DOCoMETRe, defaultValue when the preferences are not available
	 * (OSGi framework not running : tests launched as simple JUnit tests)
	 */
	private static String getDefaultPreference(String key, String defaultValue) {
		try {
			IEclipsePreferences defaults = DefaultScope.INSTANCE.getNode(Activator.PLUGIN_ID);
			return defaults.get(key, defaultValue);
		} catch (RuntimeException | LinkageError e) {
			return defaultValue;
		}
	}
	
	public static void populateProperties(DACQConfiguration daqGeneralConfiguration) {
		DACQConfigurationProperties.populateProperties(daqGeneralConfiguration);
		daqGeneralConfiguration.setProperty(BUILDER_PATH, "");
		daqGeneralConfiguration.setProperty(AVRDUDE_PATH, "");
		daqGeneralConfiguration.setProperty(ARDUINOCLI_PATH, "");
		daqGeneralConfiguration.setProperty(USE_ARDUINOCLI, "false");
		if(isWindows()) daqGeneralConfiguration.setProperty(DEVICE_PATH, "COM3");
		else daqGeneralConfiguration.setProperty(DEVICE_PATH, "/dev/tty.usb*");
		daqGeneralConfiguration.setProperty(BAUD_RATE, BAUD_RATE_2000000);
		daqGeneralConfiguration.setProperty(GLOBAL_FREQUENCY, "100");
		daqGeneralConfiguration.setProperty(LIBRARIES_ABSOLUTE_PATH, getDefaultPreference(LIBRARIES_ABSOLUTE_PATH.getKey(), ""));
		daqGeneralConfiguration.setProperty(USER_LIBRARIES_ABSOLUTE_PATH, "");
		daqGeneralConfiguration.setProperty(REVISION, REVISION_R3);
	}

	public static ArduinoUnoDACQConfiguration cloneConfiguration(ArduinoUnoDACQConfiguration daqGeneralConfiguration) {
		ArduinoUnoDACQConfiguration clonedGeneralConfiguration = new ArduinoUnoDACQConfiguration();
		clonedGeneralConfiguration.setProperty(BUILDER_PATH, new String(daqGeneralConfiguration.getProperty(BUILDER_PATH)));
		clonedGeneralConfiguration.setProperty(AVRDUDE_PATH, new String(daqGeneralConfiguration.getProperty(AVRDUDE_PATH)));
		clonedGeneralConfiguration.setProperty(ARDUINOCLI_PATH, new String(daqGeneralConfiguration.getProperty(ARDUINOCLI_PATH)));
		clonedGeneralConfiguration.setProperty(USE_ARDUINOCLI, new String(daqGeneralConfiguration.getProperty(USE_ARDUINOCLI)));
		clonedGeneralConfiguration.setProperty(DEVICE_PATH, new String(daqGeneralConfiguration.getProperty(DEVICE_PATH)));
		clonedGeneralConfiguration.setProperty(BAUD_RATE, new String(daqGeneralConfiguration.getProperty(BAUD_RATE)));
		clonedGeneralConfiguration.setProperty(GLOBAL_FREQUENCY, new String(daqGeneralConfiguration.getProperty(GLOBAL_FREQUENCY)));
		clonedGeneralConfiguration.setProperty(LIBRARIES_ABSOLUTE_PATH, new String(daqGeneralConfiguration.getProperty(LIBRARIES_ABSOLUTE_PATH)));
		clonedGeneralConfiguration.setProperty(USER_LIBRARIES_ABSOLUTE_PATH, new String(daqGeneralConfiguration.getProperty(USER_LIBRARIES_ABSOLUTE_PATH)));
		clonedGeneralConfiguration.setProperty(REVISION, new String(daqGeneralConfiguration.getProperty(REVISION)));
		return clonedGeneralConfiguration;
	}
	
	private ArduinoUnoDACQConfigurationProperties(String key, String label, String tooltip, String regExp) {
		super(key, label, tooltip, regExp);
	}
	
	private ArduinoUnoDACQConfigurationProperties(String key, String label, String tooltip, String regExp, boolean portablePath) {
		super(key, label, tooltip, regExp);
		setPortablePath(portablePath);
	}
	
	private ArduinoUnoDACQConfigurationProperties(String key, String label, String tooltip, String regExp, String availableValues) {
		super(key, label, tooltip, regExp, availableValues);
	}

}
