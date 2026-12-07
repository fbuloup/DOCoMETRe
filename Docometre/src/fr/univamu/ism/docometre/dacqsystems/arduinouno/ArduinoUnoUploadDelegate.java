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
 *  - Frank Buloup - frank.buloup@univ-amu.fr - initial API and implementation [11/11/2026]
 ******************************************************************************/
package fr.univamu.ism.docometre.dacqsystems.arduinouno;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.eclipse.core.runtime.Platform;

import fr.univamu.ism.docometre.Activator;
import fr.univamu.ism.docometre.dacqsystems.DACQConfiguration;

/**
 * Upload of a compiled sketch on the Arduino Uno board, with avrdude or arduino-cli as configured
 * in the DACQ configuration : used to load the acquisition processes and the calibration firmware.
 */
public final class ArduinoUnoUploadDelegate {
	
	private ArduinoUnoUploadDelegate() {
	}
	
	/**
	 * @param dacqConfiguration the DACQ configuration (upload tool and its path, revision of the board)
	 * @param devicePath the serial port of the board
	 * @param binaryFilePath the file to upload : .hex file (R3), .bin file (R4 WiFi and Portenta Machine Control,
	 * arduino-cli only)
	 * @return the upload command line
	 */
	public static String getUploadCommand(DACQConfiguration dacqConfiguration, String devicePath, String binaryFilePath) {
		String arduinoUnoRelease = dacqConfiguration.getProperty(ArduinoUnoDACQConfigurationProperties.REVISION);
		boolean useCLI = "true".equals(dacqConfiguration.getProperty(ArduinoUnoDACQConfigurationProperties.USE_ARDUINOCLI));
		// ARM boards (Uno R4 WiFi, Uno R4 Minima, Portenta Machine Control) : arduino-cli only (avrdude uploads to the
		// ATmega328P of the Uno R3)
		if(!useCLI && !ArduinoUnoDACQConfigurationProperties.isARM(arduinoUnoRelease)) {
			String avrDudePath = dacqConfiguration.getProperty(ArduinoUnoDACQConfigurationProperties.AVRDUDE_PATH);
			String confFilePath = "";
			if(Platform.getOS().equals(Platform.OS_WIN32)) confFilePath = avrDudePath.replaceAll("avrdude.exe$", "");
			else confFilePath = avrDudePath.replaceAll("avrdude$", "");
			confFilePath = confFilePath + ".." + File.separator + "etc" + File.separator + "avrdude.conf";
			if(Platform.getOS().equals(Platform.OS_WIN32)) confFilePath = "\"" + confFilePath + "\"";
			return avrDudePath + " -C " + confFilePath +  " -p m328p -c arduino -P " + devicePath + " -U flash:w:" + binaryFilePath + ":i"; 
		}
		String fullQualifiedBoardName = ArduinoUnoDACQConfigurationProperties.getFullyQualifiedBoardName(arduinoUnoRelease);
		String arduinoCLIPATH = dacqConfiguration.getProperty(ArduinoUnoDACQConfigurationProperties.ARDUINOCLI_PATH);
		String command = arduinoCLIPATH + " upload -p " + devicePath + " --fqbn " + fullQualifiedBoardName + " -i " + binaryFilePath;
		// Native USB boards (Uno R4 Minima, Portenta Machine Control) : uploaded with dfu-util, which refuses to upload
		// when several DFU capable devices are connected ("More than one DFU capable USB device found!"), for instance a
		// second board of the same model used by another software (PsychoPy...) : the board is then given by its serial
		// number
		if(ArduinoUnoDACQConfigurationProperties.isNativeUSB(arduinoUnoRelease)) {
			String serialNumberProperty = getDFUSerialNumberUploadProperty(arduinoCLIPATH, devicePath);
			if(serialNumberProperty != null) command = command + " " + serialNumberProperty;
		}
		return command;
	}

	/*
	 * Alternate setting of the DFU interface of the native USB boards (upload.interface in boards.txt of the cores
	 * arduino:renesas_uno and arduino:mbed_portenta)
	 */
	private static final String DFU_INTERFACE = "0";

	/*
	 * First version of arduino-cli with the --upload-property option of upload
	 */
	private static final int[] UPLOAD_PROPERTY_MIN_VERSION = {1, 1, 0};

	/*
	 * Maximum duration of the commands of arduino-cli run to find the serial number of the board
	 */
	private static final long CLI_COMMAND_TIMEOUT_MS = 20000;

	/**
	 * Serial port detected by arduino-cli (board list --format json)
	 */
	public static final class DetectedPort {
		private final String address;
		private final String vid;
		private final String pid;
		private final String serialNumber;

		public DetectedPort(String address, String vid, String pid, String serialNumber) {
			this.address = address;
			this.vid = vid;
			this.pid = pid;
			this.serialNumber = serialNumber;
		}

		public String getAddress() {
			return address;
		}

		public String getVid() {
			return vid;
		}

		public String getPid() {
			return pid;
		}

		public String getSerialNumber() {
			return serialNumber;
		}

		/**
		 * @return true if the port is the device path : on macOS, /dev/tty.xxx and /dev/cu.xxx are the same device, on
		 * Windows the case of COMx is not significant
		 */
		public boolean isDevice(String devicePath) {
			if(address == null || devicePath == null) return false;
			return normalizeAddress(address).equalsIgnoreCase(normalizeAddress(devicePath.trim()));
		}

		/**
		 * @return true if the other port has the same USB vendor and product ids : same model of board
		 */
		public boolean isSameModel(DetectedPort otherPort) {
			if(vid == null || pid == null) return false;
			return vid.equalsIgnoreCase(otherPort.vid) && pid.equalsIgnoreCase(otherPort.pid);
		}

		private static String normalizeAddress(String address) {
			return address.replaceFirst("^/dev/(tty|cu)\\.", "/dev/");
		}
	}

	/**
	 * @param boardListJSON output of "arduino-cli board list --format json" (array of the ports for arduino-cli older
	 * than 1.0, object with a detected_ports array since 1.0)
	 * @return the serial ports with their address, vendor id, product id and serial number (null when unknown)
	 */
	public static List<DetectedPort> parseDetectedPorts(String boardListJSON) {
		List<DetectedPort> detectedPorts = new ArrayList<>();
		if(boardListJSON == null) return detectedPorts;
		// Each "port" object holds address, protocol, properties (vid, pid, serialNumber) : the matching boards (name,
		// fqbn) next to it have none of these keys
		String[] portsParts = boardListJSON.split("\"port\"\\s*:");
		for (int i = 1; i < portsParts.length; i++) {
			String portPart = portsParts[i];
			String address = getJSONString(portPart, "address");
			if(address == null) continue;
			detectedPorts.add(new DetectedPort(address, getJSONString(portPart, "vid"), getJSONString(portPart, "pid"), getJSONString(portPart, "serialNumber")));
		}
		return detectedPorts;
	}

	private static String getJSONString(String json, String key) {
		Matcher matcher = Pattern.compile("\"" + key + "\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").matcher(json);
		if(!matcher.find()) return null;
		return matcher.group(1).replaceAll("\\\\(.)", "$1");
	}

	/**
	 * @param versionJSON output of "arduino-cli version --format json"
	 * @return true if this version of arduino-cli has the --upload-property option of upload (1.1.0 or later), false
	 * if it is older or unknown
	 */
	public static boolean hasUploadPropertyOption(String versionJSON) {
		String version = getJSONString(versionJSON == null ? "" : versionJSON, "VersionString");
		if(version == null) return false;
		Matcher matcher = Pattern.compile("^(\\d+)\\.(\\d+)\\.(\\d+)").matcher(version.trim());
		if(!matcher.find()) return false;
		for (int i = 0; i < UPLOAD_PROPERTY_MIN_VERSION.length; i++) {
			int number = Integer.parseInt(matcher.group(i + 1));
			if(number != UPLOAD_PROPERTY_MIN_VERSION[i]) return number > UPLOAD_PROPERTY_MIN_VERSION[i];
		}
		return true;
	}

	/**
	 * @param serialNumber the serial number of the board
	 * @return the option of arduino-cli upload which gives the serial number of the board to dfu-util : -S
	 * serialNumber, (serial number of the board in run time mode, running its sketch, any serial number in DFU mode :
	 * the bootloader can have another one), added to the alternate setting -a{upload.interface} of the upload
	 * pattern of the core, which is kept as it is
	 */
	public static String getDFUSerialNumberOption(String serialNumber) {
		return "--upload-property \"upload.interface=" + DFU_INTERFACE + " -S " + serialNumber + ",\"";
	}

	/*
	 * The option which gives the serial number of the board to dfu-util, only when another board of the same model is
	 * connected (dfu-util would find two DFU capable devices), null when it is not needed or when the serial number
	 * can not be found (upload as before)
	 */
	private static String getDFUSerialNumberUploadProperty(String arduinoCLIPath, String devicePath) {
		try {
			List<DetectedPort> detectedPorts = parseDetectedPorts(runCLICommand(arduinoCLIPath, "board", "list", "--format", "json"));
			DetectedPort boardPort = null;
			for (DetectedPort detectedPort : detectedPorts) {
				if(detectedPort.isDevice(devicePath)) boardPort = detectedPort;
			}
			if(boardPort == null) return null;
			boolean otherBoard = false;
			for (DetectedPort detectedPort : detectedPorts) {
				if(detectedPort != boardPort && boardPort.isSameModel(detectedPort)) otherBoard = true;
			}
			if(!otherBoard) return null;
			String serialNumber = boardPort.getSerialNumber();
			// Serial number written in the upload script : letters and digits only
			if(serialNumber == null || !serialNumber.matches("[A-Za-z0-9]+")) {
				Activator.logWarningMessage("Several boards of the same model are connected but the serial number of the board on " + devicePath + " is unknown : dfu-util may not be able to upload");
				return null;
			}
			if(!hasUploadPropertyOption(runCLICommand(arduinoCLIPath, "version", "--format", "json"))) {
				Activator.logWarningMessage("Several boards of the same model are connected : arduino-cli 1.1.0 or later is needed to give the serial number of the board on " + devicePath + " (" + serialNumber + ") to dfu-util. Update arduino-cli or disconnect the other boards");
				return null;
			}
			Activator.logInfoMessage("Several boards of the same model are connected : upload to the board on " + devicePath + " (serial number " + serialNumber + ")", ArduinoUnoUploadDelegate.class);
			return getDFUSerialNumberOption(serialNumber);
		} catch (IOException | InterruptedException | RuntimeException e) {
			Activator.logWarningMessage("Serial number of the board on " + devicePath + " not found : " + e.getMessage());
			return null;
		}
	}

	/*
	 * Runs arduino-cli with the arguments : its standard output
	 */
	private static String runCLICommand(String arduinoCLIPath, String... arguments) throws IOException, InterruptedException {
		List<String> command = new ArrayList<>();
		command.add(arduinoCLIPath.trim().replaceAll("^\"|\"$", ""));
		command.addAll(Arrays.asList(arguments));
		ProcessBuilder processBuilder = new ProcessBuilder(command);
		processBuilder.redirectError(ProcessBuilder.Redirect.DISCARD);
		java.lang.Process process = processBuilder.start();
		StringBuilder output = new StringBuilder();
		Thread outputReader = new Thread(() -> {
			try (BufferedReader input = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
				String line;
				while((line = input.readLine()) != null) {
					synchronized (output) {
						output.append(line).append("\n");
					}
				}
			} catch (IOException e) {
				// Stream closed : arduino-cli has been stopped
			}
		}, "arduino-cli output");
		outputReader.setDaemon(true);
		outputReader.start();
		if(!process.waitFor(CLI_COMMAND_TIMEOUT_MS, TimeUnit.MILLISECONDS)) {
			process.descendants().forEach(ProcessHandle::destroyForcibly);
			process.destroyForcibly();
			throw new IOException("arduino-cli " + String.join(" ", arguments) + " stopped after " + CLI_COMMAND_TIMEOUT_MS/1000 + " s");
		}
		outputReader.join(1000);
		synchronized (output) {
			return output.toString();
		}
	}
	
	/**
	 * Writes the upload command in an executable script (uploadSketch.bat or uploadSketch.sh)
	 * @param folder the folder of the script
	 * @return the path of the script
	 */
	public static String createUploadScript(String folder, String command) throws IOException, InterruptedException {
		// We need to create a bash file in order to launch Arduino uno's upload
		String bashFilePath = folder + File.separator;
		if(Platform.getOS().equals(Platform.OS_WIN32)) bashFilePath = bashFilePath + "uploadSketch.bat";
		if(Platform.getOS().equals(Platform.OS_MACOSX)) bashFilePath = bashFilePath + "uploadSketch.sh";
		if(Platform.getOS().equals(Platform.OS_LINUX)) bashFilePath = bashFilePath + "uploadSketch.sh";
		final File bashFile = new File(bashFilePath);
		if(bashFile.exists()) bashFile.delete();
		FileWriter fileWriter = new FileWriter(bashFile);
		fileWriter.write(command);
		fileWriter.close();
		if(!Platform.getOS().equals(Platform.OS_WIN32)) {
			// This bash file must be executable 
			java.lang.Process process = Runtime.getRuntime().exec(new String[]{"chmod", "777", bashFilePath});
			process.waitFor();
		}
		return bashFilePath;
	}
	
	/**
	 * Maximum duration of an upload : the upload tool is stopped after it
	 */
	public static final long UPLOAD_TIMEOUT_MS = 120000;
	
	/**
	 * Result of an upload script : exit code of the script (exit code of the upload tool), error output of the upload
	 * tool, and whether the upload has been stopped because it lasted too long
	 */
	public static final class UploadResult {
		private final int exitCode;
		private final String errorOutput;
		private final boolean timedOut;
		
		public UploadResult(int exitCode, String errorOutput, boolean timedOut) {
			this.exitCode = exitCode;
			this.errorOutput = errorOutput;
			this.timedOut = timedOut;
		}
		
		public int getExitCode() {
			return exitCode;
		}
		
		public String getErrorOutput() {
			return errorOutput;
		}
		
		public boolean isTimedOut() {
			return timedOut;
		}
		
		/**
		 * @param exitCodeOnly true if the error output is not used : dfu-util (Portenta Machine Control) writes "Error
		 * during download get_status" when the board restarts at the end of a successful upload
		 * @return true if the upload failed : time out, exit code not 0 or, if not exitCodeOnly, "error" in the error output
		 */
		public boolean hasFailed(boolean exitCodeOnly) {
			if(timedOut || exitCode != 0) return true;
			return !exitCodeOnly && ArduinoUnoUploadDelegate.hasFailed(errorOutput);
		}
	}
	
	/**
	 * Runs an upload script (see {@link #createUploadScript(String, String)}). The standard output of the upload tool
	 * (progress of dfu-util, bossac...) is written in uploadOutput.txt, next to the script, and its error output is read
	 * while it runs : a full pipe, never read, would block the tool. The tool is stopped after timeOutMs.
	 */
	public static UploadResult runUpload(String scriptPath, long timeOutMs) throws IOException, InterruptedException {
		ProcessBuilder processBuilder = new ProcessBuilder(scriptPath);
		processBuilder.redirectOutput(new File(new File(scriptPath).getParentFile(), "uploadOutput.txt"));
		java.lang.Process process = processBuilder.start();
		StringBuilder message = new StringBuilder();
		Thread errorReader = new Thread(() -> {
			try (BufferedReader error = new BufferedReader(new InputStreamReader(process.getErrorStream()))) {
				String line;
				while((line = error.readLine()) != null) {
					synchronized (message) {
						message.append(line).append("\n");
					}
				}
			} catch (IOException e) {
				// Stream closed : the tool has been stopped
			}
		}, "Upload error output");
		errorReader.setDaemon(true);
		errorReader.start();
		boolean finished = process.waitFor(timeOutMs, TimeUnit.MILLISECONDS);
		if(!finished) {
			// The script runs the upload tool (arduino-cli, avrdude) : both are stopped
			process.descendants().forEach(ProcessHandle::destroyForcibly);
			process.destroyForcibly();
		}
		errorReader.join(1000);
		synchronized (message) {
			return new UploadResult(finished ? process.exitValue() : -1, message.toString(), !finished);
		}
	}
	
	/**
	 * Runs an upload script (see {@link #runUpload(String, long)}, time out of {@link #UPLOAD_TIMEOUT_MS})
	 * @return the error output of the upload tool, empty if there is none
	 */
	public static String runUploadScript(String scriptPath) throws IOException, InterruptedException {
		return runUpload(scriptPath, UPLOAD_TIMEOUT_MS).getErrorOutput();
	}
	
	/**
	 * @param errorOutput the error output of the upload tool
	 * @return true if the upload failed
	 */
	public static boolean hasFailed(String errorOutput) {
		return errorOutput.toLowerCase().contains("error");
	}

}
