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
/*
 * Generic calibration and monitoring firmware for Arduino Uno R3, R4 WiFi, R4 Minima and
 * Portenta Machine Control, precompiled and uploaded by DOCoMETRe (Calibration, monitoring
 * dialog of the Arduino DACQ configurations). See CalibrationProtocol.h for the serial
 * protocol and README.txt to compile it again.
 */
#include <Wire.h>
#if defined(ARDUINO_PORTENTA_H7_M7)
// Portenta Machine Control : its inputs and outputs, no ADS1115 module
#include <Arduino_PortentaMachineControl.h>
#define CAL_PMC
#else
#include "ADS1X15.h"
#endif
#include "CalibrationProtocol.h"

// Fixed baud rate : the firmware is precompiled
#define CAL_BAUD_RATE 115200

#if defined(CAL_PMC)
// Started when the first input or output of their type is added, as in the acquisition processes (see
// ArduinoUnoDigInOutModule, ArduinoUnoAnInModule, ArduinoUnoAnOutModule)
static bool pmcDigitalInputsStarted = false;
static bool pmcDigitalOutputsStarted = false;
static bool pmcAnalogOutputsStarted = false;

// Digital inputs and outputs : expander TCA6424A and outputs driver on the I2C bus (400 kHz)
static void pmcStartI2C() {
	if(!pmcDigitalInputsStarted && !pmcDigitalOutputsStarted) Wire.begin();
}

static void pmcStartDigitalInputs() {
	if(pmcDigitalInputsStarted) return;
	pmcStartI2C();
	MachineControl_DigitalInputs.begin();
	Wire.setClock(400000);
	pmcDigitalInputsStarted = true;
}

static void pmcStartDigitalOutputs() {
	if(pmcDigitalOutputsStarted) return;
	pmcStartI2C();
	// Latch : an output in overload stays off until it is written again
	MachineControl_DigitalOutputs.begin(true);
	Wire.setClock(400000);
	pmcDigitalOutputsStarted = true;
}
#else
static ADS1115 ads0(0x48);
static ADS1115 ads1(0x49);
static ADS1115 ads2(0x4A);
static ADS1115 ads3(0x4B);
static ADS1115* ads[CAL_MAX_ADS] = {&ads0, &ads1, &ads2, &ads3};
static bool wireStarted = false;
#endif

const char* calBoardName() {
#if defined(CAL_PMC)
	return "PMC";
#elif defined(ARDUINO_ARCH_RENESAS)
	return "R4";
#else
	return "R3";
#endif
}

/*
 * Analog reference given by its name in the DACQ configuration : DEFAULT, INTERNAL or
 * EXTERNAL on R3, AR_DEFAULT, AR_INTERNAL or AR_EXTERNAL on R4 WiFi and Minima
 */
bool calAnalogReference(const char* name) {
#if defined(CAL_PMC)
	// Sensor type of the three analog inputs (common to them), ADC on 16 bits as in the acquisition processes
	if(strcmp(name, "V_0_10") == 0) MachineControl_AnalogIn.begin(SensorType::V_0_10, 16);
	else if(strcmp(name, "MA_4_20") == 0) MachineControl_AnalogIn.begin(SensorType::MA_4_20, 16);
	else if(strcmp(name, "NTC") == 0) MachineControl_AnalogIn.begin(SensorType::NTC, 16);
	else return false;
#elif defined(ARDUINO_ARCH_RENESAS)
	if(strcmp(name, "AR_DEFAULT") == 0) analogReference(AR_DEFAULT);
	else if(strcmp(name, "AR_INTERNAL") == 0) analogReference(AR_INTERNAL);
	else if(strcmp(name, "AR_EXTERNAL") == 0) analogReference(AR_EXTERNAL);
	else return false;
#else
	if(strcmp(name, "DEFAULT") == 0) analogReference(DEFAULT);
	else if(strcmp(name, "INTERNAL") == 0) analogReference(INTERNAL);
	else if(strcmp(name, "EXTERNAL") == 0) analogReference(EXTERNAL);
	else return false;
#endif
	return true;
}

#if defined(ARDUINO_ARCH_RENESAS) && !defined(CAL_PMC)
// Uno R4 : sampling time of the ADC (states of its clock) when the memory effect is reduced, as in the acquisition
// processes (ArduinoUnoAnInModuleProperties.R4_SAMPLING_STATES), and by default
#define CAL_R4_SAMPLING_STATES 160 // 160 clock cycles : 3.33us at 48MHz
#define CAL_R4_DEFAULT_SAMPLING_STATES 13 // 13 clock cycles : 0.271us at 48MHz

// Sampling time of all the channels of the ADC, as in the acquisition processes (see ArduinoUnoAnInModule)
static void r4SetSamplingStates(uint8_t states) {
	for(int i = 0; i < 16; i++) R_ADC0->ADSSTR[i] = states; // Sampling time for the first 16 inputs
	R_ADC0->ADSSTRL = states; // Same sampling time for all the others (after input 16...)
}

static bool r4HasSamplingStates(uint8_t states) {
	for(int i = 0; i < 16; i++) if(R_ADC0->ADSSTR[i] != states) return false;
	return R_ADC0->ADSSTRL == states;
}

// True when the sampling time has been lengthened : the default one is written again when the option is unchecked
static bool r4SamplingStatesChanged = false;
#endif

/*
 * Raw value of an analog input. reduceMemoryEffect : memory effect of the sample-and-hold of the converter reduced, as in
 * the acquisition processes (see ArduinoUnoAnInModuleProperties.REDUCE_MEMORY_EFFECT) : the capacitor of the
 * sample-and-hold keeps part of the voltage of the input converted just before
 */
long calAnalogRead(uint8_t pin, bool reduceMemoryEffect) {
#if defined(CAL_PMC)
	// AI0 to AI2 only. Memory effect reduced : read twice, only the second value is kept (AI0 and AI1 share the same
	// converter)
	if(pin > 2) return 0;
	if(reduceMemoryEffect) MachineControl_AnalogIn.read(pin);
	return MachineControl_AnalogIn.read(pin);
#elif defined(ARDUINO_ARCH_RENESAS)
	// Memory effect reduced : sampling time of CAL_R4_SAMPLING_STATES states instead of 13. Written after the opening of the
	// ADC by analogRead() (which keeps it afterwards) : the input is read again when the sampling time had to be written
	long value = analogRead(pin);
	uint8_t states = 0;
	if(reduceMemoryEffect) states = CAL_R4_SAMPLING_STATES;
	else if(r4SamplingStatesChanged) states = CAL_R4_DEFAULT_SAMPLING_STATES;
	if(states != 0 && !r4HasSamplingStates(states)) {
		r4SetSamplingStates(states);
		r4SamplingStatesChanged = reduceMemoryEffect;
		value = analogRead(pin);
	}
	return value;
#else
	// Memory effect reduced : read twice, only the second value is kept
	if(reduceMemoryEffect) analogRead(pin);
	return analogRead(pin);
#endif
}

bool calADSBegin(uint8_t index, uint8_t address, uint8_t dataRate) {
	(void)address;
#if defined(CAL_PMC)
	// No ADS1115 module with the Portenta Machine Control
	(void)index;
	(void)dataRate;
	return false;
#else
	if(!wireStarted) {
		Wire.begin();
		wireStarted = true;
	}
	if(!ads[index]->begin()) return false;
	// Single shot : inputs of a module are read one after the other
	ads[index]->setMode(1);
	ads[index]->setDataRate(dataRate);
	return true;
#endif
}

long calADSRead(uint8_t index, uint8_t channel, uint8_t gain) {
#if defined(CAL_PMC)
	(void)index;
	(void)channel;
	(void)gain;
	return 0;
#else
	ads[index]->setGain(gain);
	return ads[index]->readADC(channel);
#endif
}

int calDigitalRead(uint8_t pin) {
#if defined(CAL_PMC)
	// DI0 to DI7 : pins of the expander, as in the acquisition processes (see ArduinoUnoDigInOutModule)
	static const int pmcDigitalInputPins[8] = {DIN_READ_CH_PIN_00, DIN_READ_CH_PIN_01, DIN_READ_CH_PIN_02, DIN_READ_CH_PIN_03,
											   DIN_READ_CH_PIN_04, DIN_READ_CH_PIN_05, DIN_READ_CH_PIN_06, DIN_READ_CH_PIN_07};
	if(pin > 7) return 0;
	return MachineControl_DigitalInputs.read(pmcDigitalInputPins[pin]) ? 1 : 0;
#else
	return digitalRead(pin);
#endif
}

void calPinModeInput(uint8_t pin, bool pullUp) {
#if defined(CAL_PMC)
	// Fixed direction, no pull up resistor
	(void)pin;
	(void)pullUp;
	pmcStartDigitalInputs();
#else
	pinMode(pin, pullUp ? INPUT_PULLUP : INPUT);
#endif
}

void calPinModeOutput(uint8_t pin, bool analog) {
#if defined(CAL_PMC)
	(void)pin;
	if(analog) {
		// PWM of the analog outputs, period 2 ms as in the acquisition processes
		if(!pmcAnalogOutputsStarted) MachineControl_AnalogOut.begin();
		pmcAnalogOutputsStarted = true;
	} else pmcStartDigitalOutputs();
#else
	(void)analog;
	pinMode(pin, OUTPUT);
#endif
}

void calReleaseDigitalOutput(uint8_t pin) {
#if defined(CAL_PMC)
	// Fixed direction : the output stays LOW (written by calResetOutputs())
	(void)pin;
#else
	pinMode(pin, INPUT);
#endif
}

void calDigitalWrite(uint8_t pin, uint8_t value) {
#if defined(CAL_PMC)
	// DO0 to DO7
	if(pin <= 7) MachineControl_DigitalOutputs.write(pin, value ? HIGH : LOW);
#else
	digitalWrite(pin, value ? HIGH : LOW);
#endif
}

void calAnalogWrite(uint8_t pin, int value) {
#if defined(CAL_PMC)
	// AO0 to AO3, value in millivolts (0 to 10500)
	if(pin <= 3) MachineControl_AnalogOut.write(pin, value / 1000.0f);
	return;
#elif defined(ARDUINO_ARCH_RENESAS)
	if(pin == DAC) {
		// DAC (pin A0) : 12 bits, the resolution is common to all the analog outputs (PWM outputs stay 8 bits)
		analogWriteResolution(12);
		analogWrite(pin, value);
		analogWriteResolution(8);
		return;
	}
#endif
	analogWrite(pin, value);
}

void calPrintLine(const char* line) {
	Serial.println(line);
}

unsigned long calMillis() {
	return millis();
}

void setup() {
#if defined(ARDUINO_ARCH_RENESAS)
	// Same resolution as the acquisition processes
	analogReadResolution(14);
#endif
	Serial.begin(CAL_BAUD_RATE);
	// Identification, also sent when the board restarts (R3 restarts when the serial port is opened)
	calExecute("I");
}

void loop() {
	while(Serial.available() > 0) calReceive((char)Serial.read());
	calUpdate();
}
