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

import fr.univamu.ism.docometre.Activator;
import fr.univamu.ism.docometre.dacqsystems.AbstractElement;
import fr.univamu.ism.docometre.dacqsystems.Channel;
import fr.univamu.ism.docometre.dacqsystems.ChannelProperties;
import fr.univamu.ism.docometre.dacqsystems.DACQConfiguration;
import fr.univamu.ism.docometre.dacqsystems.Module;
import fr.univamu.ism.docometre.dacqsystems.Property;
import fr.univamu.ism.docometre.preferences.GeneralPreferenceConstants;

public class ArduinoUnoDigInOutModule extends Module {
	
	public static final long serialVersionUID = AbstractElement.serialVersionUID;
	
	public ArduinoUnoDigInOutModule(DACQConfiguration dacqConfiguration) {
		super(dacqConfiguration);
		ArduinoUnoDigInOutModuleProperties.populateProperties(this);
	}


	/**
	 * Portenta Machine Control : name of the variable of the inputs read by readAll(), once per period (see ACQUISITION)
	 */
	public static final String PMC_DIGITAL_INPUTS_VARIABLE = "pmcDigitalInputs";
	/**
	 * Portenta Machine Control : clock of the I2C bus of the expander of its digital inputs (TCA6424A) : readAll() lasts
	 * about 183 us at 400 kHz, 594 us at 100 kHz (default)
	 */
	public static final String PMC_I2C_CLOCK = "400000";

	/*
	 * Used channels (existing on the board) of the digital inputs (inputs = true) or outputs of the Portenta Machine Control
	 */
	private boolean hasUsedPMCChannel(boolean inputs) {
		for (Channel channel : getChannels()) {
			if(!ArduinoUnoBoardChannels.isPMCChannel(channel) || !ArduinoUnoBoardChannels.isUsed(channel)) continue;
			if(ArduinoUnoBoardChannels.isPMCDigitalInput(channel) == inputs) return true;
		}
		return false;
	}
	
	/*
	 * Portenta Machine Control : condition of the period of at least one of its digital inputs used (readAll() once per period)
	 */
	private String getPMCInputsAcquisitionCondition() {
		String condition = "";
		for (Channel channel : getChannels()) {
			if(!ArduinoUnoBoardChannels.isPMCDigitalInput(channel) || !ArduinoUnoBoardChannels.isUsed(channel)) continue;
			String name = channel.getProperty(ChannelProperties.NAME);
			String frequencyRatio = String.valueOf(getFrequencyRatio(channel));
			condition = condition + (condition.isEmpty() ? "" : " || ") + "acquire_" + name + "_index == " + frequencyRatio;
		}
		return condition;
	}
	
	private int getFrequencyRatio(Channel channel) {
		float gsfFloat = Float.parseFloat(dacqConfiguration.getProperty(ArduinoUnoDACQConfigurationProperties.GLOBAL_FREQUENCY));
		float sfFloat = Float.parseFloat(channel.getProperty(ChannelProperties.SAMPLE_FREQUENCY));
		return (int) (gsfFloat/sfFloat);
	}

	/**
	 * Code of the digital inputs and outputs : pins D0 to D13 of the Uno (digitalRead(), digitalWrite()), digital inputs DI0
	 * to DI7 and outputs DO0 to DO7 of the Portenta Machine Control (Arduino_PortentaMachineControl library) :
	 * <ul>
	 * <li>its inputs are read through the I2C bus (expander TCA6424A, clock of 400 kHz) : all the inputs are read once per
	 * period (readAll()) when at least one of them is acquired, each input is a bit of the value read
	 * (DIN_READ_CH_PIN_00 to DIN_READ_CH_PIN_07) ;</li>
	 * <li>its outputs are high side switches (24 V), with a thermal protection in latch mode (begin(true)) : an output
	 * in overload stays off until it is written again.</li>
	 * </ul>
	 * Only the channels which exist on the board are generated (see ArduinoUnoBoardChannels).
	 */
	@Override
	public String getCodeSegment(Object segment) throws Exception {
		
		String code = "";
		
		int delay = Activator.getDefault().getPreferenceStore().getInt(GeneralPreferenceConstants.ARDUINO_DELAY_TIME_AFTER_SERIAL_PRINT);
		
		// Portenta Machine Control : inputs read through the I2C bus, outputs (see begin())
		boolean pmcInputs = hasUsedPMCChannel(true);
		boolean pmcOutputs = hasUsedPMCChannel(false);
		if (segment == ArduinoUnoCodeSegmentProperties.DECLARATION && pmcInputs) {
			code = code + "// ******** Portenta Machine Control : digital inputs DI0 to DI7 read once per period (readAll())\n";
			code = code + "uint32_t " + PMC_DIGITAL_INPUTS_VARIABLE + ";\n";
		}
		if (segment == ArduinoUnoCodeSegmentProperties.INITIALIZATION && (pmcInputs || pmcOutputs)) {
			code = code + "\t\t// Portenta Machine Control : digital inputs (expander on the I2C bus) and outputs, configured once\n";
			code = code + "\t\tif(firstStart) {\n";
			if(pmcInputs) {
				code = code + "\t\t\t\tWire.begin();\n";
				code = code + "\t\t\t\tMachineControl_DigitalInputs.begin();\n";
				code = code + "\t\t\t\t// I2C clock of 400 kHz : readAll() lasts about 183 us (594 us at 100 kHz)\n";
				code = code + "\t\t\t\tWire.setClock(" + PMC_I2C_CLOCK + ");\n";
			}
			// Thermal protection in latch mode : an output in overload stays off until it is written again
			if(pmcOutputs) code = code + "\t\t\t\tMachineControl_DigitalOutputs.begin(true);\n";
			code = code + "\t\t}\n";
		}
		if (segment == ArduinoUnoCodeSegmentProperties.ACQUISITION && pmcInputs) {
			code = code + "\n\t\t// Portenta Machine Control : all the digital inputs read once when at least one of them is acquired\n";
			code = code + "\t\tif(" + getPMCInputsAcquisitionCondition() + ") " + PMC_DIGITAL_INPUTS_VARIABLE + " = MachineControl_DigitalInputs.readAll();\n";
		}
		
		for (int i = 0; i < getChannelsNumber(); i++) {
			
			Channel channel = getChannel(i);
			
			// Used and existing on the board (D0 to D13 on the Uno, DI0 to DI7 and DO0 to DO7 on the Portenta Machine Control)
			boolean isUsed = ArduinoUnoBoardChannels.isUsed(channel);
			boolean isPMC = ArduinoUnoBoardChannels.isPMCChannel(channel);
			String name = channel.getProperty(ChannelProperties.NAME);
			String transferNumber = channel.getProperty(ChannelProperties.TRANSFER_NUMBER);
			String channelNumber = channel.getProperty(ChannelProperties.CHANNEL_NUMBER);
			String gsfProcess = dacqConfiguration.getProperty(ArduinoUnoDACQConfigurationProperties.GLOBAL_FREQUENCY);
			String transfer = channel.getProperty(ChannelProperties.TRANSFER);
			float gsfFloat = Float.parseFloat(gsfProcess);	
			String sfChannel = channel.getProperty(ChannelProperties.SAMPLE_FREQUENCY);
			float sfFloat = Float.parseFloat(sfChannel);
			boolean isTransfered = Boolean.valueOf(transfer);
			int frequencyRatio = (int) (gsfFloat/sfFloat);
			boolean isInput = channel.getProperty(ArduinoUnoDigInOutChannelProperties.IN_OUT).equals(ArduinoUnoDigInOutChannelProperties.INPUT);
			boolean isInputPullUp = channel.getProperty(ArduinoUnoDigInOutChannelProperties.IN_OUT).equals(ArduinoUnoDigInOutChannelProperties.INPUT_PULLUP);
			
			if (segment == ArduinoUnoCodeSegmentProperties.DECLARATION) {
				if(isUsed && (isInput | isInputPullUp)) {
					code = code + "// ******** Digital input : " + name + "\n";
					code = code + "unsigned int " + name + ";\n";
					code = code + "byte acquire_" + name + "_index = " + frequencyRatio + ";\n";
				} else if(isUsed && !(isInput | isInputPullUp)) {
					code = code + "// ******** Digital output : " + name + "\n";
					code = code + "unsigned int " + name + ";\n";
					code = code + "byte generate_" + name + "_index = " + frequencyRatio + ";\n";
				}
			}
			
			if (segment == ArduinoUnoCodeSegmentProperties.INITIALIZATION) {
				// Initial values, as after a board reset : the process can be restarted by software
				if(isUsed && (isInput | isInputPullUp)) {
					code = code + "\t\t" + name + " = 0;\n";
					code = code + "\t\tacquire_" + name + "_index = " + frequencyRatio + ";\n";
					if(isInput && !isPMC) code = code + "\t\tpinMode(" + channelNumber + ", INPUT);\n";
					if(isInputPullUp && !isPMC) code = code + "\t\tpinMode(" + channelNumber + ", INPUT_PULLUP);\n";
				} else if(isUsed && !(isInput | isInputPullUp)) {
					code = code + "\t\t" + name + " = 0;\n";
					code = code + "\t\tgenerate_" + name + "_index = " + frequencyRatio + ";\n";
					if(!isPMC) code = code + "\t\tpinMode(" + channelNumber + ", OUTPUT);\n";
				}
			}
			
			if (segment == ArduinoUnoCodeSegmentProperties.ACQUISITION) {
				
				if(isUsed && (isInput | isInputPullUp)) {
					code = code + "\n\t\tif(acquire_" + name + "_index == " + frequencyRatio + ") {\n";
					code = code + "\t\t\t\tacquire_" + name + "_index = 0;\n";
					// Portenta Machine Control : bit of the input in the value read by readAll() (see above)
					if(isPMC) code = code + "\t\t\t\t" + name + " = (" + PMC_DIGITAL_INPUTS_VARIABLE + " >> DIN_READ_CH_PIN_0" + channelNumber + ") & 1;\n";
					else code = code + "\t\t\t\t" + name + " = digitalRead(" + channelNumber + ");\n";
					if(isTransfered) {
						// Sent with Serial.write() on the Uno R3, by loop() on the ARM boards (see ArduinoUnoTransferCode)
						code = code + "\t\t\t\ttransferInteger(" + ArduinoUnoTransferCode.getPrefix(transferNumber) + ", " + name + ");\n";
						if(delay > 0) code = code + "\t\t\t\tdelayMicroseconds(" + delay + ");\n";
					}
					code = code + "\t\t}\n";
					code = code + "\t\tacquire_" + name + "_index += 1;\n\n";
				}
				
			}
			
			
			if (segment == ArduinoUnoCodeSegmentProperties.GENERATION) {
				if(isUsed && !(isInput | isInputPullUp)) {
					code = code + "\n\t\tif(generate_" + name + "_index == " + frequencyRatio + ") {\n";
					code = code + "\t\t\t\tgenerate_" + name + "_index = 0;\n";
					if(isPMC) code = code + "\t\t\t\tMachineControl_DigitalOutputs.write(" + channelNumber + ", " + name + " ? HIGH : LOW);\n";
					else code = code + "\t\t\t\tdigitalWrite(" + channelNumber + ", " + name + ");\n";
					if(isTransfered) {
						// Sent with Serial.write() on the Uno R3, by loop() on the ARM boards (see ArduinoUnoTransferCode)
						code = code + "\t\t\t\ttransferInteger(" + ArduinoUnoTransferCode.getPrefix(transferNumber) + ", " + name + ");\n";
						if(delay > 0) code = code + "\t\t\tdelayMicroseconds(" + delay + ");\n";
					}
					code = code + "\t\t}\n";
					code = code + "\t\tgenerate_" + name + "_index += 1;\n\n";
					
				}
			}
			
		}
		return code;
	}

	@Override
	public void recovery() {
		// TODO Auto-generated method stub

	}

	@Override
	public void generation() {
		// TODO Auto-generated method stub

	}

	@Override
	public void reset() {
		// TODO Auto-generated method stub

	}

	@Override
	public void update(Property property, Object newValue, Object oldValue, AbstractElement element) {
		// TODO Auto-generated method stub

	}

	@Override
	public Channel initializeChannelProperties() {
		ArduinoUnoChannel arduinoUnoChannel = new ArduinoUnoChannel(this);
		ArduinoUnoDigInOutChannelProperties.populateProperties(arduinoUnoChannel);
		String gsfProcess = dacqConfiguration.getProperty(ArduinoUnoDACQConfigurationProperties.GLOBAL_FREQUENCY);
		arduinoUnoChannel.setProperty(ChannelProperties.SAMPLE_FREQUENCY, gsfProcess);
		arduinoUnoChannel.setProperty(ChannelProperties.NAME, "PIN");
		arduinoUnoChannel.setProperty(ChannelProperties.CHANNEL_NUMBER, "0");
		arduinoUnoChannel.setProperty(ChannelProperties.TRANSFER_NUMBER,"0");
		return arduinoUnoChannel;
	}

	@Override
	public Object clone() throws CloneNotSupportedException {
		Module newModule = ArduinoUnoDigInOutModuleProperties.cloneModule(this);
		addClonedChannels(newModule);
		return newModule;
	}

	@Override
	public void initializeObservers() {
		// TODO Auto-generated method stub

	}

}
