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
 *  - Frank Buloup - frank.buloup@univ-amu.fr - initial API and implementation [19/11/2026]
 ******************************************************************************/
package fr.univamu.ism.docometre.dacqsystems.arduinouno;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import fr.univamu.ism.docometre.Activator;

/**
 * Boards and system displayed to the user : the revisions and the system type saved with the DACQ configurations
 * do not change.
 */
public class ArduinoUnoRevisionsLabelsTest {

	@Test
	public void eachRevisionHasALabel() {
		assertEquals(ArduinoUnoDACQConfigurationProperties.REVISIONS.length, ArduinoUnoDACQConfigurationProperties.REVISIONS_LABELS.length);
		assertEquals("Uno R3", ArduinoUnoDACQConfigurationProperties.getRevisionLabel("R3"));
		assertEquals("Uno R4 WiFi", ArduinoUnoDACQConfigurationProperties.getRevisionLabel("R4_WIFI"));
		assertEquals("Uno R4 Minima", ArduinoUnoDACQConfigurationProperties.getRevisionLabel("R4_MINIMA"));
		assertEquals("Portenta Machine Control", ArduinoUnoDACQConfigurationProperties.getRevisionLabel("PMC"));
	}
	
	@Test
	public void eachRevisionIsValid() {
		for (String revision : ArduinoUnoDACQConfigurationProperties.REVISIONS) 
			assertTrue(revision.matches(ArduinoUnoDACQConfigurationProperties.REVISION.getRegExp()), revision);
		assertArrayEquals(ArduinoUnoDACQConfigurationProperties.REVISIONS, ArduinoUnoDACQConfigurationProperties.REVISION.getAvailableValues());
	}
	
	@Test
	public void boardOfEachRevision() {
		assertEquals("arduino:avr:uno", ArduinoUnoDACQConfigurationProperties.getFullyQualifiedBoardName("R3"));
		assertEquals("arduino:renesas_uno:unor4wifi", ArduinoUnoDACQConfigurationProperties.getFullyQualifiedBoardName("R4_WIFI"));
		assertEquals("arduino:renesas_uno:minima", ArduinoUnoDACQConfigurationProperties.getFullyQualifiedBoardName("R4_MINIMA"));
		assertEquals("arduino:mbed_portenta:envie_m7", ArduinoUnoDACQConfigurationProperties.getFullyQualifiedBoardName("PMC"));
		// Uno R3 by default (revision not specified)
		assertEquals("arduino:avr:uno", ArduinoUnoDACQConfigurationProperties.getFullyQualifiedBoardName(null));
		assertFalse(ArduinoUnoDACQConfigurationProperties.isARM("R3"));
		assertTrue(ArduinoUnoDACQConfigurationProperties.isARM("R4_WIFI"));
		assertTrue(ArduinoUnoDACQConfigurationProperties.isARM("R4_MINIMA"));
		assertTrue(ArduinoUnoDACQConfigurationProperties.isARM("PMC"));
		assertFalse(ArduinoUnoDACQConfigurationProperties.isUploadedAsBinFile("R3"));
		assertTrue(ArduinoUnoDACQConfigurationProperties.isUploadedAsBinFile("R4_MINIMA"));
		assertTrue(ArduinoUnoDACQConfigurationProperties.isUploadedAsBinFile("PMC"));
		// Native USB (dfu-util upload, port created again after the upload, no 1200 bauds) : Uno R4 Minima and PMC
		assertTrue(ArduinoUnoDACQConfigurationProperties.isNativeUSB("R4_MINIMA"));
		assertTrue(ArduinoUnoDACQConfigurationProperties.isNativeUSB("PMC"));
		assertFalse(ArduinoUnoDACQConfigurationProperties.isNativeUSB("R4_WIFI"));
		assertFalse(ArduinoUnoDACQConfigurationProperties.isNativeUSB("R3"));
		assertTrue(ArduinoUnoDACQConfigurationProperties.isPMC("PMC"));
		assertFalse(ArduinoUnoDACQConfigurationProperties.isPMC("R4_WIFI"));
	}

	@Test
	public void labelIsConvertedBackToTheSavedRevision() {
		for (int i = 0; i < ArduinoUnoDACQConfigurationProperties.REVISIONS.length; i++) {
			String revision = ArduinoUnoDACQConfigurationProperties.REVISIONS[i];
			assertEquals(revision, ArduinoUnoDACQConfigurationProperties.getRevision(ArduinoUnoDACQConfigurationProperties.getRevisionLabel(revision)));
		}
	}

	@Test
	public void unknownValuesAreKept() {
		assertEquals("", ArduinoUnoDACQConfigurationProperties.getRevisionLabel(""));
		assertEquals("R5", ArduinoUnoDACQConfigurationProperties.getRevisionLabel("R5"));
		// A revision is not a displayed board : kept, so that preferences saved before still work
		assertEquals("R3", ArduinoUnoDACQConfigurationProperties.getRevision("R3"));
	}

	@Test
	public void arduinoSystemIsDisplayedAsArduino() {
		assertEquals("Arduino UNO", Activator.ARDUINO_UNO_SYSTEM);
		assertEquals("Arduino", Activator.getSystemLabel(Activator.ARDUINO_UNO_SYSTEM));
		assertEquals(Activator.ADWIN_SYSTEM, Activator.getSystemLabel(Activator.ADWIN_SYSTEM));
		assertEquals(Activator.SYSTEMS.length, Activator.SYSTEMS_LABELS.length);
	}

}
