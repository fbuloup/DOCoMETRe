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
 *  - Frank Buloup - frank.buloup@univ-amu.fr - initial API and implementation [01/12/2026]
 ******************************************************************************/
package fr.univamu.ism.docometre.dacqsystems.arduinouno;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import fr.univamu.ism.docometre.dacqsystems.Channel;
import fr.univamu.ism.docometre.dacqsystems.ChannelProperties;
import fr.univamu.ism.docometre.dacqsystems.Module;

/**
 * Generated code of the digital inputs and outputs (see ArduinoUnoDigInOutModule) : pins of the Uno, digital inputs DI0 to
 * DI7 and outputs DO0 to DO7 of the Portenta Machine Control. The code reads the preferences (delay after the transfers)
 * and the DACQ configuration the default preferences : to be run as a JUnit Plug-in Test.
 */
public class ArduinoUnoDigitalInputsOutputsCodeTest {
	
	private static ArduinoUnoDigInOutModule getDigitalModule(ArduinoUnoDACQConfiguration dacqConfiguration) {
		for (Module module : dacqConfiguration.getModules()) if(module instanceof ArduinoUnoDigInOutModule) return (ArduinoUnoDigInOutModule) module;
		return null;
	}
	
	private static Channel use(ArduinoUnoDigInOutModule module, String name, String transferNumber) {
		for (Channel channel : module.getChannels()) {
			if(!name.equals(channel.getProperty(ChannelProperties.NAME))) continue;
			channel.setProperty(ArduinoUnoChannelProperties.USED, "true");
			channel.setProperty(ChannelProperties.TRANSFER, transferNumber == null ? "false" : "true");
			if(transferNumber != null) channel.setProperty(ChannelProperties.TRANSFER_NUMBER, transferNumber);
			return channel;
		}
		throw new IllegalArgumentException(name);
	}
	
	private static int count(String code, String text) {
		int count = 0;
		for (int index = code.indexOf(text); index >= 0; index = code.indexOf(text, index + 1)) count++;
		return count;
	}
	
	@Test
	public void portentaMachineControl() throws Exception {
		ArduinoUnoDACQConfiguration dacqConfiguration = new ArduinoUnoDACQConfiguration();
		dacqConfiguration.setProperty(ArduinoUnoDACQConfigurationProperties.REVISION, ArduinoUnoDACQConfigurationProperties.REVISION_PMC);
		ArduinoUnoBoardChannels.update(dacqConfiguration);
		ArduinoUnoDigInOutModule module = getDigitalModule(dacqConfiguration);
		assertFalse(ArduinoUnoBoardChannels.hasUsedPMCDigitalInput(dacqConfiguration));
		use(module, "DI0", "1");
		// Digital inputs read through the I2C bus : frequency of the real time loop checked by the compilation
		assertTrue(ArduinoUnoBoardChannels.hasUsedPMCDigitalInput(dacqConfiguration));
		use(module, "DI3", null);
		use(module, "DO1", "2");
		// A pin of the Uno used before the board changed : not generated on the Portenta Machine Control
		use(module, "DIGITAL2", null);
		
		String declaration = module.getCodeSegment(ArduinoUnoCodeSegmentProperties.DECLARATION);
		assertTrue(declaration.contains("uint32_t pmcDigitalInputs;"));
		assertTrue(declaration.contains("unsigned int DI0;"));
		assertTrue(declaration.contains("unsigned int DO1;"));
		assertFalse(declaration.contains("DIGITAL2"));
		
		String initialization = module.getCodeSegment(ArduinoUnoCodeSegmentProperties.INITIALIZATION);
		assertEquals(1, count(initialization, "if(firstStart) {"));
		assertTrue(initialization.contains("Wire.begin();"));
		assertTrue(initialization.contains("MachineControl_DigitalInputs.begin();"));
		assertTrue(initialization.contains("Wire.setClock(400000);"));
		assertTrue(initialization.indexOf("MachineControl_DigitalInputs.begin();") < initialization.indexOf("Wire.setClock(400000);"));
		assertTrue(initialization.contains("MachineControl_DigitalOutputs.begin(true);"));
		assertFalse(initialization.contains("pinMode"));
		
		String acquisition = module.getCodeSegment(ArduinoUnoCodeSegmentProperties.ACQUISITION);
		// All the inputs read once, when at least one of them is acquired
		assertEquals(1, count(acquisition, "readAll()"));
		assertTrue(acquisition.contains("if(acquire_DI0_index == 1 || acquire_DI3_index == 1) pmcDigitalInputs = MachineControl_DigitalInputs.readAll();"));
		assertTrue(acquisition.indexOf("readAll()") < acquisition.indexOf("if(acquire_DI0_index == 1) {"));
		assertTrue(acquisition.contains("DI0 = (pmcDigitalInputs >> DIN_READ_CH_PIN_00) & 1;"));
		assertTrue(acquisition.contains("DI3 = (pmcDigitalInputs >> DIN_READ_CH_PIN_03) & 1;"));
		assertTrue(acquisition.contains("transferInteger(\"1:\", DI0);"));
		assertFalse(acquisition.contains("digitalRead"));
		
		String generation = module.getCodeSegment(ArduinoUnoCodeSegmentProperties.GENERATION);
		assertTrue(generation.contains("MachineControl_DigitalOutputs.write(1, DO1 ? HIGH : LOW);"));
		assertTrue(generation.contains("transferInteger(\"2:\", DO1);"));
		assertFalse(generation.contains("digitalWrite"));
	}
	
	@Test
	public void portentaMachineControlWithoutDigitalChannel() throws Exception {
		ArduinoUnoDACQConfiguration dacqConfiguration = new ArduinoUnoDACQConfiguration();
		dacqConfiguration.setProperty(ArduinoUnoDACQConfigurationProperties.REVISION, ArduinoUnoDACQConfigurationProperties.REVISION_PMC);
		ArduinoUnoBoardChannels.update(dacqConfiguration);
		ArduinoUnoDigInOutModule module = getDigitalModule(dacqConfiguration);
		// No I2C, no inputs or outputs library initialization
		assertEquals("", module.getCodeSegment(ArduinoUnoCodeSegmentProperties.DECLARATION));
		assertEquals("", module.getCodeSegment(ArduinoUnoCodeSegmentProperties.INITIALIZATION));
		assertEquals("", module.getCodeSegment(ArduinoUnoCodeSegmentProperties.ACQUISITION));
	}
	
	@Test
	public void outputsOnlyOfThePortentaMachineControl() throws Exception {
		ArduinoUnoDACQConfiguration dacqConfiguration = new ArduinoUnoDACQConfiguration();
		dacqConfiguration.setProperty(ArduinoUnoDACQConfigurationProperties.REVISION, ArduinoUnoDACQConfigurationProperties.REVISION_PMC);
		ArduinoUnoBoardChannels.update(dacqConfiguration);
		ArduinoUnoDigInOutModule module = getDigitalModule(dacqConfiguration);
		use(module, "DO7", null);
		assertFalse(ArduinoUnoBoardChannels.hasUsedPMCDigitalInput(dacqConfiguration));
		String initialization = module.getCodeSegment(ArduinoUnoCodeSegmentProperties.INITIALIZATION);
		// The inputs (I2C bus) are not initialized
		assertFalse(initialization.contains("Wire"));
		assertFalse(initialization.contains("MachineControl_DigitalInputs"));
		assertTrue(initialization.contains("MachineControl_DigitalOutputs.begin(true);"));
		assertFalse(module.getCodeSegment(ArduinoUnoCodeSegmentProperties.ACQUISITION).contains("readAll()"));
	}
	
	@Test
	public void unoIsUnchanged() throws Exception {
		ArduinoUnoDACQConfiguration dacqConfiguration = new ArduinoUnoDACQConfiguration();
		dacqConfiguration.setProperty(ArduinoUnoDACQConfigurationProperties.REVISION, ArduinoUnoDACQConfigurationProperties.REVISION_R3);
		ArduinoUnoDigInOutModule module = getDigitalModule(dacqConfiguration);
		Channel input = use(module, "DIGITAL2", "1");
		input.setProperty(ArduinoUnoDigInOutChannelProperties.IN_OUT, ArduinoUnoDigInOutChannelProperties.INPUT);
		Channel output = use(module, "DIGITAL4", null);
		output.setProperty(ArduinoUnoDigInOutChannelProperties.IN_OUT, ArduinoUnoDigInOutChannelProperties.OUTPUT);
		String initialization = module.getCodeSegment(ArduinoUnoCodeSegmentProperties.INITIALIZATION);
		assertTrue(initialization.contains("pinMode(2, INPUT);"));
		assertTrue(initialization.contains("pinMode(4, OUTPUT);"));
		assertFalse(initialization.contains("Machine"));
		String acquisition = module.getCodeSegment(ArduinoUnoCodeSegmentProperties.ACQUISITION);
		assertTrue(acquisition.contains("DIGITAL2 = digitalRead(2);"));
		assertTrue(acquisition.contains("transferInteger(\"1:\", DIGITAL2);"));
		assertFalse(acquisition.contains("readAll"));
		assertTrue(module.getCodeSegment(ArduinoUnoCodeSegmentProperties.GENERATION).contains("digitalWrite(4, DIGITAL4);"));
	}

}
