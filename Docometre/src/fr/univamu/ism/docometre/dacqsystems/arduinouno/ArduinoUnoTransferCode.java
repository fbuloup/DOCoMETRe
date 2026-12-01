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

/**
 * Generated code of the transfers to the PC : one line per value, "transferNumber:value\n", written without sprintf()
 * (its format is interpreted at each call : costly in the real time loop, above all on the Uno R3) :
 * <ul>
 * <li>transferFloat(prefix, value) : IEEE 754 bits of the float in hexadecimal (8 characters), decoded by
 * ArduinoUnoProcess (see ArduinoUnoDACQConfiguration#isFloatTransfer) : same characters as
 * sprintf("%d:%08lX") ;</li>
 * <li>transferInteger(prefix, value) : signed decimal integer, same characters as sprintf("%d:%ld").</li>
 * </ul>
 * The prefix, transfer number and ':', is a constant written by the code generation (see {@link #getPrefix(String)}).
 * The line is sent with Serial.write() on the Uno R3 (in the real time loop interrupt : Serial.write() sends the
 * bytes itself when its buffer is full, the end of the line is sent after the interrupt) and added to the messages
 * sent by loop() on the ARM boards (globalSerialMessage.append()).
 */
public final class ArduinoUnoTransferCode {

	private ArduinoUnoTransferCode() {
	}

	/**
	 * @return the delay (us) after each transfer, preference of the Arduino Uno system (0 : no delay), 0 outside the
	 * application (Docometre plug-in not started, e.g. unit tests of the code generation)
	 */
	public static int getDelayAfterTransfer() {
		fr.univamu.ism.docometre.Activator activator = fr.univamu.ism.docometre.Activator.getDefault();
		if(activator == null) return 0;
		return activator.getPreferenceStore().getInt(fr.univamu.ism.docometre.preferences.GeneralPreferenceConstants.ARDUINO_DELAY_TIME_AFTER_SERIAL_PRINT);
	}
	
	/**
	 * @param transferNumber transfer number of a channel
	 * @return the C string literal of the prefix of its messages : "transferNumber:"
	 */
	public static String getPrefix(String transferNumber) {
		return "\"" + transferNumber + ":\"";
	}

	/**
	 * @param arm true for the ARM boards (Uno R4 WiFi, Uno R4 Minima, Portenta Machine Control) : messages added to
	 * globalSerialMessage, false for the Uno R3 : messages sent with Serial.write()
	 * @return the code of the transfer functions (FUNCTION segment)
	 */
	public static String getFunctionsCode(boolean arm) {
		String code = "";
		code = code + "// ******** Transfers to the PC : \"transferNumber:value\\n\", written without sprintf() (format interpreted\n";
		code = code + "// at each call, costly in the real time loop). The prefix \"transferNumber:\" is a constant.\n";
		code = code + "static const char TRANSFER_HEX_DIGITS[] = \"0123456789ABCDEF\";\n\n";
		code = code + "// Copies text at p : returns the end\n";
		code = code + "char* appendText(char* p, const char* text) {\n";
		code = code + "\t\twhile(*text) *p++ = *text++;\n";
		code = code + "\t\treturn p;\n";
		code = code + "}\n\n";
		code = code + "// Unsigned decimal integer at p : returns the end (16 bits divisions when the value fits in 16 bits)\n";
		code = code + "char* appendUnsigned(char* p, unsigned long value) {\n";
		code = code + "\t\tchar digits[10];\n";
		code = code + "\t\tbyte n = 0;\n";
		code = code + "\t\tif(value <= 0xFFFFUL) {\n";
		code = code + "\t\t\t\tuint16_t value16 = (uint16_t)value;\n";
		code = code + "\t\t\t\tdo {\n";
		code = code + "\t\t\t\t\t\tdigits[n++] = '0' + value16 % 10;\n";
		code = code + "\t\t\t\t\t\tvalue16 /= 10;\n";
		code = code + "\t\t\t\t} while(value16 > 0);\n";
		code = code + "\t\t} else {\n";
		code = code + "\t\t\t\tdo {\n";
		code = code + "\t\t\t\t\t\tdigits[n++] = '0' + value % 10;\n";
		code = code + "\t\t\t\t\t\tvalue /= 10;\n";
		code = code + "\t\t\t\t} while(value > 0);\n";
		code = code + "\t\t}\n";
		code = code + "\t\twhile(n > 0) *p++ = digits[--n];\n";
		code = code + "\t\treturn p;\n";
		code = code + "}\n\n";
		code = code + "// Ends the message which ends at p ('\\n') and sends it\n";
		code = code + "void sendTransfer(char* p) {\n";
		code = code + "\t\t*p++ = '\\n';\n";
		if(arm) {
			code = code + "\t\t// Sent by loop()\n";
			code = code + "\t\tglobalSerialMessage.append(serialMessage, p - serialMessage);\n";
		} else {
			code = code + "\t\t// In the real time loop interrupt, Serial.write() sends the bytes itself when its buffer is full\n";
			code = code + "\t\tSerial.write((const uint8_t*)serialMessage, p - serialMessage);\n";
		}
		code = code + "}\n\n";
		code = code + "// prefix then IEEE 754 bits of the float in hexadecimal (8 characters) : exact value, decoded by DOCoMETRe\n";
		code = code + "void transferFloat(const char* prefix, float value) {\n";
		code = code + "\t\tuint32_t bits;\n";
		code = code + "\t\tmemcpy(&bits, &value, sizeof(bits));\n";
		code = code + "\t\tchar* p = appendText(serialMessage, prefix);\n";
		code = code + "\t\tfor(int8_t shift = 28; shift >= 0; shift -= 4) *p++ = TRANSFER_HEX_DIGITS[(bits >> shift) & 0xF];\n";
		code = code + "\t\tsendTransfer(p);\n";
		code = code + "}\n\n";
		code = code + "// prefix then signed decimal integer\n";
		code = code + "void transferInteger(const char* prefix, long value) {\n";
		code = code + "\t\tchar* p = appendText(serialMessage, prefix);\n";
		code = code + "\t\tunsigned long magnitude = (unsigned long)value;\n";
		code = code + "\t\tif(value < 0) {\n";
		code = code + "\t\t\t\t*p++ = '-';\n";
		code = code + "\t\t\t\tmagnitude = 0UL - magnitude;\n";
		code = code + "\t\t}\n";
		code = code + "\t\tsendTransfer(appendUnsigned(p, magnitude));\n";
		code = code + "}\n\n";
		code = code + "// Time (us) and workload (%) : \"0:time:workload\\n\"\n";
		code = code + "void transferTimeWorkload(unsigned long timeMicros, byte workloadPercent) {\n";
		code = code + "\t\tchar* p = appendText(serialMessage, \"0:\");\n";
		code = code + "\t\tp = appendUnsigned(p, timeMicros);\n";
		code = code + "\t\t*p++ = ':';\n";
		code = code + "\t\tsendTransfer(appendUnsigned(p, workloadPercent));\n";
		code = code + "}\n\n";
		return code;
	}

}
