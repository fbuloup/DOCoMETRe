MENU_TITLE = Digital Wait
DESCRIPTION =  Wait as long as a digital input has the given value
MENU_TITLE_FR = Attente digitale
MENU_TITLE_PL = Oczekiwanie cyfrowe
DESCRIPTION_FR = Attendre tant qu'une entrée digitale a la valeur donnée
DESCRIPTION_PL = Czekaj, dopóki wejście cyfrowe ma zadaną wartość
# Several segments are available in ArduinoUno code :
# INCLUDE, DEFINE, DECLARATION, INITIALIZATION, ACQUISITION, RECOVERY, LOOP, TRANSFER, GENERATION, FINALIZE, FUNCTION
# The Arduino function code you need to add in segment INITIALIZATION, LOOP or FINALIZE may require contributions to any other segment.
# If you need to contribute to any of these segments, you must create a property key which prefix is the name of that segment
# and an optional suffix which is the concatenation of system type and CPU type separated by "_" char, when
# Arduino code depends on sytem and cpu types. 
# Finally the property key FUNCTION_CODE (and optionally FUNCTION_CODE_SYSTEMTYPE_CPUTYPE) contains the effective ArduinoUno function code which will be added to
# any of segments INITIALIZATION, LOOP or FINALIZE depending on the actual function position.
# Take care of the fact that each key must be upper case !

DECLARATION = unsigned long dWaitTime_HashCode; 

FUNCTION_CODE = dWaitTime_HashCode = 0;\n\
do {\n\
	if(millis() - dWaitTime_HashCode > 1000) {\n\
		sprintf(serialMessage, "%d:%lu:%d", 0, 0, 100);\n\
		globalSerialMessage = serialMessage;\n\
		globalSerialMessage += "\\n";\n\
		globalSerialMessage.send();\n\
		dWaitTime_HashCode = millis();\n\
	}\n\
} while(digitalRead(channelNumber) == channelValue);

# Uno R3 : FUNCTION_CODE_R3 replaces FUNCTION_CODE : no globalSerialMessage (ARM boards only), the message is sent
# with Serial (the real time loop is not running : the initialization segment is run with interrupts enabled)
FUNCTION_CODE_R3 = dWaitTime_HashCode = 0;\n\
do {\n\
	if(millis() - dWaitTime_HashCode > 1000) {\n\
		sprintf(serialMessage, "%d:%lu:%d", 0, 0, 100);\n\
		Serial.println(serialMessage);\n\
		Serial.flush();\n\
		dWaitTime_HashCode = millis();\n\
	}\n\
} while(digitalRead(channelNumber) == channelValue);

# Portenta Machine Control : FUNCTION_CODE_PMC replaces FUNCTION_CODE : its digital inputs DI0 to DI7 are read and its outputs DO0
# to DO7 written with the Arduino_PortentaMachineControl library (inputs : I2C expander, DIN_READ_CH_PIN_00 to DIN_READ_CH_PIN_07)
FUNCTION_CODE_PMC = dWaitTime_HashCode = 0;\n\
do {\n\
	if(millis() - dWaitTime_HashCode > 1000) {\n\
		sprintf(serialMessage, "%d:%lu:%d", 0, 0, 100);\n\
		globalSerialMessage = serialMessage;\n\
		globalSerialMessage += "\\n";\n\
		globalSerialMessage.send();\n\
		dWaitTime_HashCode = millis();\n\
	}\n\
} while(MachineControl_DigitalInputs.read(DIN_READ_CH_PIN_0channelNumber) == channelValue);
