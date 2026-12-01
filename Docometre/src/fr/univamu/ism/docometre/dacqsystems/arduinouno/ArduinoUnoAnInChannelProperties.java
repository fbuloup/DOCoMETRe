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

import org.eclipse.osgi.util.NLS;

import fr.univamu.ism.docometre.calibration.ChannelCalibration;
import fr.univamu.ism.docometre.calibration.RawCalibration;
import fr.univamu.ism.docometre.dacqsystems.Channel;
import fr.univamu.ism.docometre.dacqsystems.ChannelProperties;
import fr.univamu.ism.docometre.dacqsystems.DACQConfiguration;
import fr.univamu.ism.docometre.dacqsystems.Module;
import fr.univamu.ism.docometre.dacqsystems.Property;

public final class ArduinoUnoAnInChannelProperties extends Property {
	
	public static final ArduinoUnoAnInChannelProperties UNIT = new ArduinoUnoAnInChannelProperties("ArduinoUnoAnInChannelProperties.UNIT", ArduinoUnoMessages.Unit_Label, ArduinoUnoMessages.Unit_Tooltip, "^[a-z|A-Z]+[0-9|a-z|A-Z]*$");
	public static final ArduinoUnoAnInChannelProperties UNIT_MAX = new ArduinoUnoAnInChannelProperties("ArduinoUnoAnInChannelProperties.UNIT_MAX", ArduinoUnoMessages.UnitMaxValue_Label, ArduinoUnoMessages.UnitMaxValue_Tooltip, "(^[+-]?\\d*\\.?\\d*[1-9]+\\d*([eE][-+]?[0-9]+)?$)|(^[+]?[1-9]+\\d*\\.\\d*([eE][-+]?[0-9]+)?$)");
	public static final ArduinoUnoAnInChannelProperties UNIT_MIN = new ArduinoUnoAnInChannelProperties("ArduinoUnoAnInChannelProperties.UNIT_MIN", ArduinoUnoMessages.UnitMinValue_Label, ArduinoUnoMessages.UnitMinValue_Tooltip, "(^[+-]?\\d*\\.?\\d*[1-9]+\\d*([eE][-+]?[0-9]+)?$)|(^[+]?[1-9]+\\d*\\.\\d*([eE][-+]?[0-9]+)?$)");
	// Raw values of the converter (see RawCalibration) : integers
	public static final ArduinoUnoAnInChannelProperties AMPLITUDE_MAX = new ArduinoUnoAnInChannelProperties("ArduinoUnoAnInChannelProperties.AMPLITUDE_MAX", ArduinoUnoMessages.AmpMaxValue_Label, ArduinoUnoMessages.AmpMaxValue_Tooltip, "^[+-]?\\d+$");
	public static final ArduinoUnoAnInChannelProperties AMPLITUDE_MIN = new ArduinoUnoAnInChannelProperties("ArduinoUnoAnInChannelProperties.AMPLITUDE_MIN", ArduinoUnoMessages.AmpMinValue_Label, ArduinoUnoMessages.AmpMinValue_Tooltip, "^[+-]?\\d+$");
	// True when AMPLITUDE_MIN/MAX or UNIT_MIN/MAX have been set by the user, false for the default calibration of the
	// hardware, not defined for the configurations saved before the calibration from the raw values (see ChannelCalibration)
	public static final ArduinoUnoAnInChannelProperties CALIBRATED = new ArduinoUnoAnInChannelProperties("ArduinoUnoAnInChannelProperties.CALIBRATED", ArduinoUnoMessages.Calibrated_Label, ArduinoUnoMessages.Calibrated_Tooltip, "^(true|false)$", "true:false");
	/*  GAIN PROPERTY IS ONLY USED WITH ADS1115 ANALOG INPUTS MODULES
		  
		0   (gain = 2/3)   ± 6.144 volts (valeur par défaut)
		1   (gain = 1)	    ± 4.096 volts
		2   (gain = 2)	    ± 2.048 volts
		4   (gain = 4)	    ± 1.024 volts
		8   (gain = 8)	    ± 0.512 volts
		16  (gain = 16)	± 0.256 volts 
		
		0 gives an actual gain of 2/3 with a precision of 0.1875mV and an range of [0-5]V under 5VCC or [0-3.3]V under 3.3VCC
		1 gives an actual gain of 1 with a precision of 0.125mV and an range of [0-4.096]V under 5VCC or [0-3.3]V under 3.3VCC
		2 gives an actual gain of 2 with a precision of 0.0625mV and an range of [0-2.048]V under 5VCC or 3.3VCC
		4 gives an actual gain of 4 with a precision of 0.03125mV and an range of [0-1.0248]V under 5VCC or 3.3VCC
		8 gives an actual gain of 8 with a precision of 0.015625mV and an range of [0-0.512]V under 5VCC or 3.3VCC
		16 gives an actual gain of 16 with a precision of 0.0078125mV and an range of [0-0.256]V under 5VCC or 3.3VCC
		
		C'est seulement en mode différentiel que l'on peut mesurer des tensions négatives.
	*/											
	public static final ArduinoUnoAnInChannelProperties GAIN = new ArduinoUnoAnInChannelProperties("ArduinoUnoAnInChannelProperties.GAIN", ArduinoUnoMessages.Gain_Label, ArduinoUnoMessages.Gain_Tooltip, "^(2/3|1|2|4|8|16)$", "2/3:1:2:4:8:16");
	
	public static String GAIN_0 = "2/3";
	public static String GAIN_1 = "1";
	public static String GAIN_2 = "2";
	public static String GAIN_4 = "4";
	public static String GAIN_8 = "8";
	public static String GAIN_16 = "16";
	public static String[] GAINS = new String[] {GAIN_0, GAIN_1, GAIN_2, GAIN_4, GAIN_8, GAIN_16};
	
	public static float getMaxVoltageForADS1115Gain(String gain) {
		return (float) getADS1115FullScale(gain);
	}
	
	/**
	 * @param gain the gain of an ADS1115 input : 2/3 (or 0, gain of the ADS1X15 library for 2/3), 1, 2, 4, 8 or 16
	 * @return the full scale of the input (V), 0 if the gain is not known
	 */
	public static double getADS1115FullScale(String gain) {
		gain = gain == null ? "" : gain.trim();
		if(GAIN_0.equals(gain) || "0".equals(gain)) return 6.144;
		if(GAIN_1.equals(gain)) return 4.096;
		if(GAIN_2.equals(gain)) return 2.048;
		if(GAIN_4.equals(gain)) return 1.024;
		if(GAIN_8.equals(gain)) return 0.512;
		if(GAIN_16.equals(gain)) return 0.256;
		return 0;
	}
	
	/**
	 * Raw values of the converters for the minimum and maximum voltages : the line of the conversion of the
	 * acquisition processes and of the calibration (see ArduinoUnoCalibrationProtocol#getAnalogVoltage and
	 * #getADS1115Voltage) : voltage = raw * reference / levels
	 */
	public static final int R3_LEVELS = 1024; // 10 bits
	public static final int R4_LEVELS = 16384; // 14 bits
	public static final int ADS1115_LEVELS = 32768; // 16 bits signed
	public static final int PMC_LEVELS = 65536; // Portenta Machine Control : 16 bits
	
	/**
	 * Portenta Machine Control : voltage of the reference of its ADC, measured (3.0 V in the examples of the
	 * Arduino_PortentaMachineControl library : 0 - 10 V inputs measured 11.07 V for 65535 instead of 10.69 V)
	 */
	public static final double PMC_REFERENCE_VOLTAGE = 3.1;
	/** Portenta Machine Control : divider of its 0 - 10 V inputs (Arduino_PortentaMachineControl library) */
	public static final double PMC_0_10_V_DIVIDER = 0.28057;
	/** Portenta Machine Control : sense resistor (Ohm) of its 4 - 20 mA inputs (Arduino_PortentaMachineControl library) */
	public static final double PMC_4_20_MA_SENSE_RESISTOR = 120;
	
	/**
	 * @return the full scale of the analog inputs of the Portenta Machine Control for their type of sensor : about 11 V
	 * (0 - 10 V), about 25.8 mA (4 - 20 mA), voltage of the ADC (NTC : the resistance is not linear with the raw value)
	 */
	public static double getPMCFullScale(String sensorType) {
		if(ArduinoUnoAnInModuleProperties.SENSOR_TYPE_MA_4_20.equals(sensorType)) return PMC_REFERENCE_VOLTAGE / PMC_4_20_MA_SENSE_RESISTOR * 1000;
		if(ArduinoUnoAnInModuleProperties.SENSOR_TYPE_NTC.equals(sensorType)) return PMC_REFERENCE_VOLTAGE;
		return PMC_REFERENCE_VOLTAGE / PMC_0_10_V_DIVIDER;
	}
	
	/**
	 * Default calibration of an analog input : raw values of the converter <-> voltages, given by
	 * <ul>
	 * <li>analog inputs of the board : 0 / levels <-> 0 V / voltage of the analog reference of the module (DEFAULT,
	 * INTERNAL or EXTERNAL), levels of the revision of the board (1024 on R3, 16384 on R4) ;</li>
	 * <li>ADS1115 inputs : -32768 / 32768 <-> -/+ full scale of the gain of the input ;</li>
 * <li>analog inputs of the Portenta Machine Control : 0 / 65536 <-> 0 / full scale of the type of sensor of the module
 * (see {@link #getPMCFullScale(String)}).</li>
	 * </ul>
	 * @return null if the channel is not in an analog inputs module or if its configuration is not known
	 */
	public static RawCalibration.Range getDefaultRange(Channel channel) {
		Module module = channel.getModule();
		if(module instanceof ArduinoUnoADS1115Module) {
			double fullScale = getADS1115FullScale(channel.getProperty(GAIN));
			if(fullScale <= 0) return null;
			return new RawCalibration.Range(-ADS1115_LEVELS, ADS1115_LEVELS, -fullScale, fullScale);
		}
		if(module instanceof ArduinoUnoAnInModule) {
			DACQConfiguration dacqConfiguration = module.getDACQConfiguration();
			if(dacqConfiguration == null) return null;
			if(ArduinoUnoDACQConfigurationProperties.isPMC(dacqConfiguration.getProperty(ArduinoUnoDACQConfigurationProperties.REVISION)))
				return new RawCalibration.Range(0, PMC_LEVELS, 0, getPMCFullScale(ArduinoUnoAnInModuleProperties.getSensorType(module)));
			int levels = ArduinoUnoAnInModuleProperties.isR4(dacqConfiguration) ? R4_LEVELS : R3_LEVELS;
			return new RawCalibration.Range(0, levels, 0, ArduinoUnoAnInModuleProperties.getReferenceVoltage(module));
		}
		return null;
	}
	
	/**
	 * Calibration of the analog inputs : default values, changes of the hardware, conversion of the configurations
	 * saved before the calibration from the raw values
	 */
	public static final ChannelCalibration CALIBRATION = new ChannelCalibration(AMPLITUDE_MIN, AMPLITUDE_MAX, UNIT_MIN, UNIT_MAX, CALIBRATED, ArduinoUnoAnInChannelProperties::getDefaultRange);
	
	// Calibration of a channel created without analog inputs module : R3, reference of 5 V
	private static final RawCalibration.Range FALLBACK_RANGE = new RawCalibration.Range(0, R3_LEVELS, 0, 5);
	
	/**
	 * Conversion of the calibration of an analog input saved before the calibration from the raw values (see
	 * ChannelCalibration#migrate). AMPLITUDE_MIN/MAX have been captured in volts by the calibration dialog, except
	 * with the EXTERNAL reference, whose voltage was not known : raw values.
	 */
	public static void migrate(Channel channel) {
		Module module = channel.getModule();
		boolean amplitudesInVolts = !(module instanceof ArduinoUnoAnInModule) || !ArduinoUnoAnInModuleProperties.isExternalReference(module);
		CALIBRATION.migrate(channel, amplitudesInVolts);
	}
	
	public static void populateProperties(Channel channel) {
		ArduinoUnoChannelProperties.populateProperties(channel);
		channel.setProperty(UNIT, "Volt");
		channel.setProperty(GAIN, "0");
		// Default calibration : raw values of the converter <-> voltages
		CALIBRATION.applyDefault(channel, FALLBACK_RANGE);
	}

	public static Channel cloneChannel(ArduinoUnoChannel channel) {
		ArduinoUnoChannel newChannel = new ArduinoUnoChannel(null);
		ArduinoUnoChannelProperties.cloneChannel(channel, newChannel);
		newChannel.setProperty(UNIT, new String(channel.getProperty(UNIT)));
		newChannel.setProperty(GAIN, new String(channel.getProperty(GAIN)));
		CALIBRATION.copy(channel, newChannel);
		return newChannel;
	}
	
	/**
	 * @return {k, b} of the calibration of an analog input (physical value = k * raw value + b, see RawCalibration),
	 * as C float literals, for the code of the acquisition (see acquireAnalogInput() in ArduinoUnoProcess)
	 * @throws IllegalArgumentException if the calibration of the input is not valid (AMPLITUDE_MIN = AMPLITUDE_MAX or
	 * a value which is not a number)
	 */
	public static String[] getCoefficientsCode(Channel channel) {
		double[] calibration = CALIBRATION.getCalibration(channel);
		try {
			return RawCalibration.getCFloatCoefficients(calibration[0], calibration[1], calibration[2], calibration[3]);
		} catch (IllegalArgumentException e) {
			throw new IllegalArgumentException(NLS.bind(ArduinoUnoMessages.InvalidCalibration_Message, channel.getProperty(ChannelProperties.NAME)), e);
		}
	}
	
	/**
	 * @return the C code of the raw value of an analog input : analogRead(channelNumber) on the Uno,
	 * MachineControl_AnalogIn.read(channelNumber) on the Portenta Machine Control
	 */
	public static String getRawValueCode(Channel channel) {
		String channelNumber = channel.getProperty(ChannelProperties.CHANNEL_NUMBER);
		Module module = channel.getModule();
		DACQConfiguration dacqConfiguration = module != null ? module.getDACQConfiguration() : null;
		if(dacqConfiguration != null && ArduinoUnoDACQConfigurationProperties.isPMC(dacqConfiguration.getProperty(ArduinoUnoDACQConfigurationProperties.REVISION)))
			return "MachineControl_AnalogIn.read(" + channelNumber + ")";
		return "analogRead(" + channelNumber + ")";
	}
	
	/**
	 * @param rawValueCode code of the raw value of the input (see getRawValueCode)
	 * @return the C code of the physical value of an analog input : k * rawValueCode + b, in single precision
	 * @throws IllegalArgumentException if the calibration of the input is not valid
	 */
	public static String getPhysicalValueCode(Channel channel, String rawValueCode) {
		double[] calibration = CALIBRATION.getCalibration(channel);
		try {
			return RawCalibration.getCode(rawValueCode, calibration[0], calibration[1], calibration[2], calibration[3], true);
		} catch (IllegalArgumentException e) {
			throw new IllegalArgumentException(NLS.bind(ArduinoUnoMessages.InvalidCalibration_Message, channel.getProperty(ChannelProperties.NAME)), e);
		}
	}
	
	private ArduinoUnoAnInChannelProperties(String key, String label, String tooltip, String regExp) {
		super(key, label, tooltip, regExp);
	}
	
	private ArduinoUnoAnInChannelProperties(String key, String label, String tooltip, String regExp, String availableValues) {
		super(key, label, tooltip, regExp, availableValues);
	}

}
