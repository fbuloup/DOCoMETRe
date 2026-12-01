MENU_TITLE = Acquire digital input value
DESCRIPTION =  Acquire digital input value asynchronously (immediate)
MENU_TITLE_FR = Acquérir une entrée digitale
MENU_TITLE_PL = Akwizycja wartości wejścia cyfrowego
DESCRIPTION_FR = Acquérir une entrée digitale de manière asynchrone (immédiat)
DESCRIPTION_PL = Akwizycja wartości wejścia cyfrowego w trybie asynchronicznym (natychmiastowym)
# Several segments are available in ArduinoUno code :
# INCLUDE, DEFINE, DECLARATION, INITIALIZATION, ACQUISITION, RECOVERY, LOOP, TRANSFER, GENERATION, FUNCTION, FINALIZE
# The Arduino function code you need to add in segment INITIALIZATION, LOOP or FINALIZE may require contributions to any other segment.
# If you need to contribute to any of these segments, you must create a property key which prefix is the name of that segment
# and an optional suffix which is the concatenation of system type and CPU type separated by "_" char, when
# Arduino code depends on sytem and cpu types. 
# Finally the property key FUNCTION_CODE (and optionally FUNCTION_CODE_SYSTEMTYPE_CPUTYPE) contains the effective ArduinoUno function code which will be added to
# any of segments INITIALIZATION, LOOP or FINALIZE depending on the actual function position.
# Take care of the fact that each key must be upper case !
FUNCTION_CODE = channelName = digitalRead(channelNumber);

# Portenta Machine Control : FUNCTION_CODE_PMC replaces FUNCTION_CODE : its digital inputs DI0 to DI7 are read and its outputs DO0
# to DO7 written with the Arduino_PortentaMachineControl library (inputs : I2C expander, DIN_READ_CH_PIN_00 to DIN_READ_CH_PIN_07)
FUNCTION_CODE_PMC = channelName = MachineControl_DigitalInputs.read(DIN_READ_CH_PIN_0channelNumber);
