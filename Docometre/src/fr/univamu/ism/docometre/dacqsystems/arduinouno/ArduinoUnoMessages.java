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

public class ArduinoUnoMessages extends NLS {
	
	private static final String BUNDLE_NAME = "fr.univamu.ism.docometre.dacqsystems.arduinouno.messages";//$NON-NLS-1$

	// DACQ CONFIGURATION
	public static String DevicePath_Label;
	public static String DevicePath_Tooltip;
	public static String DeviceBaudRate_Label;
	public static String DeviceBaudRate_Tooltip;
	public static String GlobalFrequency_Label;
	public static String GlobalFrequency_Tooltip;
	public static String DACQGeneralConfigurationPage_Title;
	public static String DACQGeneralConfigurationPage_PageTitle;
	public static String BuilderPath_Label;
	public static String BuilderPath_Tooltip;
	public static String AVRDudePath_Label;
	public static String AVRDudePath_Tooltip;
	public static String ArduinoCLIPath_Label;
	public static String ArduinoCLIPath_Tooltip;
	public static String UseArduinoCLI_Label;
	public static String UseArduinoCLI_Tooltip;
	public static String LibrariesAbsolutePath_Label;
	public static String LibrariesAbsolutePath_Tooltip;
	public static String UserLibrariesAbsolutePath_Label;
	public static String UserLibrariesAbsolutePath_Tooltip;
	public static String Revision_Label;
	public static String Revision_Tooltip;
	public static String Revision_UnoR3;
	public static String Revision_UnoR4WiFi;
	public static String Revision_UnoR4Minima;
	public static String Revision_PMC;
	public static String ARM_RequiresArduinoCLI;
	public static String PMC_InputsOutputsNotSupported;
	public static String PMC_ADS1115NotSupported;
	public static String PMC_DigitalInputsFrequencyWarning;
	public static String SensorType_Label;
	public static String SensorType_Tooltip;
	public static String SensorType_V_0_10;
	public static String SensorType_MA_4_20;
	public static String SensorType_NTC;
	public static String ARM_SerialPortBaudRate;
	public static String PMC_PeriodRounded;
	public static String Calibration_PMCNotAvailable;
	
	// Variables
	public static String Size_Label;
	public static String Size_Tooltip;
	public static String Type_Label;
	public static String Type_Tooltip;
	public static String Parameter_Label;
	public static String Parameter_Tooltip;
	public static String Propagate_Label;
	public static String Propagate_Tooltip;
	public static String InvalidParameterValue;
	public static String StringsMemoryWarning;
	public static String ParametersNotAcknowledged;
	public static String ParametersCountError;
	public static String PropagatedParametersNotReceived;
	public static String LinkError;
	public static String BuildFailed;
	
	public static String GeneralConfigurationSection_Title;
	public static String GeneralConfigurationSectionDescription;
	
	public static String ModuleConfigurationSection_Title;
	public static String ModulesConfigurationSectionDescription;

	public static String ModuleType_ColumnTitle;
	public static String ModuleType_ColumnTooltip;
	
	public static String ANALOG_INPUT;
	public static String ANALOG_OUTPUT;
	public static String DIO;
	public static String ADS1115;
	public static String UNKNOWN;
	
	/*
	 * Variables form page
	 */
	public static String VariablesPage_Title;
	public static String VariablesPageExplanationsSection_Title;
	public static String VariablesPageExplanationsSection_Description;
	public static String VariablesTableSection_Title;
	public static String VariablesTableSection_Description;
	public static String DeleteVariable_Tooltip;
	public static String AddVariable_Tooltip;
	public static String DeleteVariablesDialog_Title;
	public static String DeleteVariablesDialog_Message;
	public static String DeleteVariablesOperation_Label;
	public static String AddVariableOperation_Label;
	public static String VariablesExplanations_Text;
	
	public static String Unit_Label;
	public static String Unit_Tooltip;
	public static String UnitMaxValue_Label;
	public static String UnitMaxValue_Tooltip;
	public static String UnitMinValue_Label;
	public static String UnitMinValue_Tooltip;
	public static String AmpMaxValue_Label;
	public static String AmpMaxValue_Tooltip;
	public static String AmpMinValue_Label;
	public static String AmpMinValue_Tooltip;
	
	/*
	 * AnIn form page
	 */
	public static String AnInConfigurationPage_Title;
	public static String AmplitudeMax_Label;
	public static String AmplitudeMax_Tooltip;
	public static String AmplitudeMin_Tooltip;
	public static String AmplitudeMin_Label;
	public static String SeDiff_Label;
	public static String SeDiff_Tooltip;
	public static String DeleteInput_Tooltip;
	public static String AddInput_Tooltip;
	public static String AnInModuleExplanations_Text;
	public static String AnInModuleExplanations_Text2;
	// Analog input module
	public static String AnalogReference_Label;
	public static String AnalogReference_Tooltip;
	public static String MemoryEffect_Label;
	public static String MemoryEffect_Tooltip;
	public static String ExternalReferenceVoltage_Label;
	public static String ExternalReferenceVoltage_Tooltip;
	public static String Calibrated_Label;
	public static String Calibrated_Tooltip;
	public static String InvalidCalibration_Message;
	public static String Used_Label;
	public static String Used_Tooltip;
	
	/*
	 * AnOut form page
	 */
	public static String ArduinoAnOutConfigurationPage_Title;
	public static String AnOutModuleExplanations_Text;
	public static String AnOutModuleExplanations_Text2;
	
	/*
	 * DIO properties
	 */
	public static String InOut_Label;
	public static String InOut_Tooltip;
	
	/*
	 * DIO form page
	 */
	public static String DigInOutConfigurationPage_Title;
	public static String DigInOutExplanationsSection_Title;
	public static String DigInOutExplanationsSection_Description;
	public static String DigInOutModuleExplanations_Text;
	public static String DigInOutModuleExplanations_Text2;
	
	/*
	 * Refresh device selection dialog
	 */
	public static String Refresh;
	
	/*
	 * Global frequency not match
	 */
	public static String gfNotMatchMessage1;
	public static String gfNotMatchMessage2;
	public static String gfNotMatchMessage3;

	/*
	 * AD1115 module 
	 */
	public static String address_label;
	public static String address_tooltip;
	public static String ADS1115Page_PageTitle;
	public static String mode_tooltip;
	public static String mode_label;
	public static String dataRate_tooltip;
	public static String dataRate_label;
	public static String ADS1115ModuleExplanations_Text;
	public static String Gain_Tooltip;
	public static String Gain_Label;
	public static String ADS1115ModuleExplanations_Text2;
	
	/*
	 * Arduino revision empty !
	 */
	public static String arduinoRevisionNotSpecified;
	public static String fixArduinoRevisionProperty;
	
	/*
	 * Diary
	 */
	public static String ArduinoDiary_TimeSinceLastProcessStopped;

	public static String PinA0AlreadyUsed;
	
	// CALIBRATION, MONITORING
	public static String CalibrationMonitoring_Tooltip;
	public static String Calibration_TaskName;
	public static String Calibration_Connecting;
	public static String Calibration_Uploading;
	public static String Calibration_Configuring;
	public static String Calibration_FirmwareNotFound;
	public static String Calibration_UploadFailed;
	public static String Calibration_NoAnswer;
	public static String Calibration_WrongBoard;
	public static String Calibration_CommandRefused;
	public static String Calibration_TooManyInputs;
	public static String Calibration_TooManyOutputs;
	public static String Calibration_R4RequiresArduinoCLI;
	public static String Calibration_NoChannel;
	public static String Calibration_NoValue;
	
	static {
		NLS.initializeMessages(BUNDLE_NAME, ArduinoUnoMessages.class);
	}

}
