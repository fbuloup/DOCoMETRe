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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

import org.junit.jupiter.api.Test;

/**
 * Code of the board in the functions files of the Arduino Uno blocks (Libraries/includes/ArduinoUnoFunctions, see
 * GenericFunction.getArduinoProperty()) : FUNCTION_CODE_PMC for the Portenta Machine Control (its library, not analogRead() or
 * digitalRead()), FUNCTION_CODE_R3 for the Uno R3 (no globalSerialMessage, which exists on the ARM boards only).
 * Plain JUnit 5 tests : the files are searched from the working directory.
 */
public class ArduinoUnoFunctionsFilesTest {
	
	private static final String FUNCTIONS_FOLDER = "Libraries/includes/ArduinoUnoFunctions";
	
	private static Properties load(String fileName) throws Exception {
		Path folder = Paths.get("").toAbsolutePath();
		Path file = null;
		while (folder != null && file == null) {
			Path candidate = folder.resolve(FUNCTIONS_FOLDER).resolve(fileName);
			if(Files.isRegularFile(candidate)) file = candidate;
			folder = folder.getParent();
		}
		assumeTrue(file != null, FUNCTIONS_FOLDER + "/" + fileName + " not found");
		Properties properties = new Properties();
		try (InputStream input = Files.newInputStream(file)) {
			properties.load(input);
		}
		return properties;
	}
	
	@Test
	public void analogBlocksOfThePortentaMachineControl() throws Exception {
		for (String fileName : new String[] {"ANALOG_INPUT.FUN", "ANALOG_WAIT.FUN"}) {
			Properties properties = load(fileName);
			String pmc = properties.getProperty("FUNCTION_CODE_PMC");
			assertNotNull(pmc, fileName);
			assertTrue(pmc.contains("MachineControl_AnalogIn.read(channelNumber)"), fileName);
			assertTrue(pmc.contains("physicalValue"), fileName);
			assertFalse(pmc.contains("analogRead"), fileName);
		}
	}
	
	@Test
	public void digitalBlocksOfThePortentaMachineControl() throws Exception {
		String input = load("DIGITAL_INPUT.FUN").getProperty("FUNCTION_CODE_PMC");
		assertNotNull(input);
		assertTrue(input.contains("MachineControl_DigitalInputs.read(DIN_READ_CH_PIN_0channelNumber)"));
		String output = load("DIGITAL_OUTPUT.FUN").getProperty("FUNCTION_CODE_PMC");
		assertNotNull(output);
		assertTrue(output.contains("MachineControl_DigitalOutputs.write(channelNumber, channelName ? HIGH : LOW)"));
		String waitPMC = load("DIGITAL_WAIT.FUN").getProperty("FUNCTION_CODE_PMC");
		assertNotNull(waitPMC);
		assertTrue(waitPMC.contains("MachineControl_DigitalInputs.read(DIN_READ_CH_PIN_0channelNumber)"));
		for (String code : new String[] {input, output, waitPMC}) {
			assertFalse(code.contains("digitalRead"));
			assertFalse(code.contains("digitalWrite"));
		}
	}
	
	@Test
	public void waitBlocksSendTheirMessagesWithSerialOnR3() throws Exception {
		for (String fileName : new String[] {"ANALOG_WAIT.FUN", "DIGITAL_WAIT.FUN"}) {
			Properties properties = load(fileName);
			// ARM boards : message added to the messages sent by loop()
			assertTrue(properties.getProperty("FUNCTION_CODE").contains("globalSerialMessage.send()"), fileName);
			// Uno R3 : no globalSerialMessage
			String r3 = properties.getProperty("FUNCTION_CODE_R3");
			assertNotNull(r3, fileName);
			assertFalse(r3.contains("globalSerialMessage"), fileName);
			assertTrue(r3.contains("Serial.println(serialMessage)"), fileName);
		}
	}

}
