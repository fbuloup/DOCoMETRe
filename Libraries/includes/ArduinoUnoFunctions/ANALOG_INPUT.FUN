MENU_TITLE = Acquire analog input
DESCRIPTION = Acquire analog input asynchronously (immediate)
MENU_TITLE_FR = Acquérir une entrée analogique
MENU_TITLE_PL = Akwizycja wejścia analogowego
DESCRIPTION_FR = Acquière la valeur courante de l'entrée analogique de manière asynchrone (immédiat)
DESCRIPTION_PL = Akwizycja bieżącej wartości wejścia analogowego w trybie asynchronicznym (natychmiastowym)
# Several segments are available in ArduinoUno code :
# INCLUDE, DEFINE, DECLARATION, INITIALIZATION, ACQUISITION, RECOVERY, LOOP, TRANSFER, GENERATION, FUNCTION, FINALIZE
# The Arduino function code you need to add in segment INITIALIZATION, LOOP or FINALIZE may require contributions to any other segment.
# If you need to contribute to any of these segments, you must create a property key which prefix is the name of that segment
# and an optional suffix which is the concatenation of system type and CPU type separated by "_" char, when
# Arduino code depends on sytem and cpu types. 
# Finally the property key FUNCTION_CODE (and optionally FUNCTION_CODE_SYSTEMTYPE_CPUTYPE) contains the effective ArduinoUno function code which will be added to
# any of segments INITIALIZATION, LOOP or FINALIZE depending on the actual function position.
# Take care of the fact that each key must be upper case !
FUNCTION_CODE = // First read discarded : memory effect of the sample-and-hold\n\
analogRead(channelNumber);\n\
channelName = physicalValue;
# Portenta Machine Control : FUNCTION_CODE_PMC (and optionally DECLARATION_PMC...), when defined, replaces FUNCTION_CODE :
# its inputs are read with the Arduino_PortentaMachineControl library (physicalValue : calibration of
# MachineControl_AnalogIn.read(channelNumber), see AnalogInputFunction).
FUNCTION_CODE_PMC = // First read discarded : memory effect of the sample-and-hold\n\
MachineControl_AnalogIn.read(channelNumber);\n\
channelName = physicalValue;
