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
 *  - Frank Buloup - frank.buloup@univ-amu.fr - initial API and implementation [07/12/2026]
 ******************************************************************************/
package fr.univamu.ism.docometre.dacqsystems.arduinouno;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import fr.univamu.ism.docometre.dacqsystems.arduinouno.ArduinoUnoUploadDelegate.DetectedPort;

/**
 * Tests of the selection of the board by its serial number when several boards are connected (dfu-util : "More than
 * one DFU capable USB device found!"), without Eclipse : run them as plain JUnit 5 tests.
 */
public class ArduinoUnoUploadDelegateTest {
	
	// arduino-cli 1.x : two Portenta Machine Control and a port without USB properties
	private static final String BOARD_LIST_1_X = 
			"{\n" + 
			"  \"detected_ports\": [\n" + 
			"    {\n" + 
			"      \"matching_boards\": [\n" + 
			"        {\n" + 
			"          \"name\": \"Arduino Portenta Machine Control\",\n" + 
			"          \"fqbn\": \"arduino:mbed_portenta:envie_m7\"\n" + 
			"        }\n" + 
			"      ],\n" + 
			"      \"port\": {\n" + 
			"        \"address\": \"COM5\",\n" + 
			"        \"label\": \"COM5\",\n" + 
			"        \"protocol\": \"serial\",\n" + 
			"        \"protocol_label\": \"Serial Port (USB)\",\n" + 
			"        \"properties\": {\n" + 
			"          \"pid\": \"0x025B\",\n" + 
			"          \"serialNumber\": \"003C00413132510A33393438\",\n" + 
			"          \"vid\": \"0x2341\"\n" + 
			"        },\n" + 
			"        \"hardware_id\": \"003C00413132510A33393438\"\n" + 
			"      }\n" + 
			"    },\n" + 
			"    {\n" + 
			"      \"matching_boards\": [\n" + 
			"        {\n" + 
			"          \"name\": \"Arduino Portenta Machine Control\",\n" + 
			"          \"fqbn\": \"arduino:mbed_portenta:envie_m7\"\n" + 
			"        }\n" + 
			"      ],\n" + 
			"      \"port\": {\n" + 
			"        \"address\": \"COM7\",\n" + 
			"        \"label\": \"COM7\",\n" + 
			"        \"protocol\": \"serial\",\n" + 
			"        \"protocol_label\": \"Serial Port (USB)\",\n" + 
			"        \"properties\": {\n" + 
			"          \"pid\": \"0x025b\",\n" + 
			"          \"serialNumber\": \"0021003E3132510A33393438\",\n" + 
			"          \"vid\": \"0x2341\"\n" + 
			"        },\n" + 
			"        \"hardware_id\": \"0021003E3132510A33393438\"\n" + 
			"      }\n" + 
			"    },\n" + 
			"    {\n" + 
			"      \"port\": {\n" + 
			"        \"address\": \"COM1\",\n" + 
			"        \"label\": \"COM1\",\n" + 
			"        \"protocol\": \"serial\",\n" + 
			"        \"protocol_label\": \"Serial Port\"\n" + 
			"      }\n" + 
			"    }\n" + 
			"  ]\n" + 
			"}\n";
	
	// arduino-cli older than 1.0 : array of the ports, macOS addresses
	private static final String BOARD_LIST_0_X = 
			"[{\"port\":{\"address\":\"/dev/cu.usbmodem14101\",\"label\":\"/dev/cu.usbmodem14101\",\"protocol\":\"serial\"," + 
			"\"protocol_label\":\"Serial Port (USB)\",\"properties\":{\"pid\":\"0x0069\",\"serialNumber\":\"383539303535\",\"vid\":\"0x2341\"}}," + 
			"\"matching_boards\":[{\"name\":\"Arduino UNO R4 Minima\",\"fqbn\":\"arduino:renesas_uno:minima\"}]}]";
	
	@Test
	public void portsOfArduinoCLI1() {
		List<DetectedPort> ports = ArduinoUnoUploadDelegate.parseDetectedPorts(BOARD_LIST_1_X);
		assertEquals(3, ports.size());
		assertEquals("COM5", ports.get(0).getAddress());
		assertEquals("0x2341", ports.get(0).getVid());
		assertEquals("0x025B", ports.get(0).getPid());
		assertEquals("003C00413132510A33393438", ports.get(0).getSerialNumber());
		assertEquals("0021003E3132510A33393438", ports.get(1).getSerialNumber());
		assertEquals("COM1", ports.get(2).getAddress());
		assertNull(ports.get(2).getSerialNumber());
		assertNull(ports.get(2).getVid());
	}
	
	@Test
	public void portsOfArduinoCLI0() {
		List<DetectedPort> ports = ArduinoUnoUploadDelegate.parseDetectedPorts(BOARD_LIST_0_X);
		assertEquals(1, ports.size());
		assertEquals("/dev/cu.usbmodem14101", ports.get(0).getAddress());
		assertEquals("383539303535", ports.get(0).getSerialNumber());
	}
	
	@Test
	public void noPort() {
		assertTrue(ArduinoUnoUploadDelegate.parseDetectedPorts("{}\n").isEmpty());
		assertTrue(ArduinoUnoUploadDelegate.parseDetectedPorts("").isEmpty());
		assertTrue(ArduinoUnoUploadDelegate.parseDetectedPorts(null).isEmpty());
	}
	
	@Test
	public void deviceAndModel() {
		List<DetectedPort> ports = ArduinoUnoUploadDelegate.parseDetectedPorts(BOARD_LIST_1_X);
		assertTrue(ports.get(0).isDevice("COM5"));
		assertTrue(ports.get(0).isDevice("com5"));
		assertFalse(ports.get(0).isDevice("COM7"));
		// Same vendor and product ids (case of the hexadecimal digits not significant)
		assertTrue(ports.get(0).isSameModel(ports.get(1)));
		assertFalse(ports.get(0).isSameModel(ports.get(2)));
		assertFalse(ports.get(2).isSameModel(ports.get(0)));
		// macOS : /dev/tty.xxx (DOCoMETRe) and /dev/cu.xxx (arduino-cli) are the same device
		DetectedPort macPort = ArduinoUnoUploadDelegate.parseDetectedPorts(BOARD_LIST_0_X).get(0);
		assertTrue(macPort.isDevice("/dev/tty.usbmodem14101"));
		assertTrue(macPort.isDevice("/dev/cu.usbmodem14101"));
		assertFalse(macPort.isDevice("/dev/tty.usbmodem14201"));
	}
	
	@Test
	public void uploadPropertyOption() {
		assertFalse(ArduinoUnoUploadDelegate.hasUploadPropertyOption("{\"Application\":\"arduino-cli\",\"VersionString\":\"0.35.3\",\"Commit\":\"95cfd654\"}"));
		assertFalse(ArduinoUnoUploadDelegate.hasUploadPropertyOption("{\"Application\":\"arduino-cli\",\"VersionString\":\"1.0.4\"}"));
		assertTrue(ArduinoUnoUploadDelegate.hasUploadPropertyOption("{\"Application\":\"arduino-cli\",\"VersionString\":\"1.1.0\"}"));
		assertTrue(ArduinoUnoUploadDelegate.hasUploadPropertyOption("{\"Application\":\"arduino-cli\",\"VersionString\":\"1.3.1\"}"));
		assertTrue(ArduinoUnoUploadDelegate.hasUploadPropertyOption("{\"Application\":\"arduino-cli\",\"VersionString\":\"2.0.0\"}"));
		assertFalse(ArduinoUnoUploadDelegate.hasUploadPropertyOption("{\"Application\":\"arduino-cli\",\"VersionString\":\"git-snapshot\"}"));
		assertFalse(ArduinoUnoUploadDelegate.hasUploadPropertyOption(""));
		assertFalse(ArduinoUnoUploadDelegate.hasUploadPropertyOption(null));
	}
	
	@Test
	public void serialNumberOption() {
		// -S serialNumber, : serial number in run time mode only, added to the alternate setting -a0 of the core pattern
		assertEquals("--upload-property \"upload.interface=0 -S 003C00413132510A33393438,\"", ArduinoUnoUploadDelegate.getDFUSerialNumberOption("003C00413132510A33393438"));
	}

}
