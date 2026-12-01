// Host test of the generated transfer code (see ArduinoUnoTransferCodeTest) : Serial (Uno R3) or globalSerialMessage
// (ARM boards, -DARM) is mocked. The messages are compared to the ones of sprintf(). Exit code is the number of failures.
#include <cstdio>
#include <cstring>
#include <cstdint>
#include <cmath>
#include <climits>
#include <string>
typedef unsigned char byte;
char serialMessage[64];
#ifdef ARM
struct MockMessages {
	std::string output;
	void append(const char* text, size_t length) { output.append(text, length); }
} globalSerialMessage;
#define OUTPUT globalSerialMessage.output
#else
struct MockSerial {
	std::string output;
	size_t write(const uint8_t* buffer, size_t size) { output.append((const char*)buffer, size); return size; }
} Serial;
#define OUTPUT Serial.output
#endif
#include "generated.inc"
#define CHECK(c, value) do { if(!(c)) { printf("FAIL line %d : %s (%s)\n", __LINE__, #c, value); failures++; } } while(0)
int main() {
	int failures = 0;
	char expected[64];
	// Floats : IEEE 754 bits in hexadecimal, as sprintf("%d:%08lX")
	const float floats[] = {0.0f, -0.0f, 1.0f, -1.0f, 3.3f, -2.5f, 4.995117f, 1e-38f, 1e-45f, 3.4e38f, -3.4e38f, INFINITY, -INFINITY, NAN};
	const char* prefixes[] = {"1:", "12:", "255:"};
	const int numbers[] = {1, 12, 255};
	for(int n = 0; n < 3; n++) {
		for(float value : floats) {
			uint32_t bits;
			memcpy(&bits, &value, sizeof(bits));
			OUTPUT.clear();
			transferFloat(prefixes[n], value);
			snprintf(expected, sizeof(expected), "%d:%08lX\n", numbers[n], (unsigned long)bits);
			CHECK(OUTPUT == expected, expected);
		}
	}
	// Integers : signed decimal, as sprintf("%d:%ld") (values of a long of 32 bits, as on the Arduino boards)
	const long integers[] = {0, 1, 9, 10, 99, 100, 255, 4095, 9999, 10000, 32767, 32768, 65535, 65536, 65537, 123456,
							 2147483647L, -1, -9, -10, -255, -32768, -32769, -65535, -65536, -2147483647L, -2147483647L - 1};
	for(long value : integers) {
		OUTPUT.clear();
		transferInteger("7:", value);
		snprintf(expected, sizeof(expected), "%d:%ld\n", 7, value);
		CHECK(OUTPUT == expected, expected);
	}
	// Time and workload, as sprintf("%d:%lu:%d")
	const unsigned long times[] = {0, 100000, 1000000, 65535, 65536, 4294967295UL};
	const byte workloads[] = {0, 5, 55, 100, 200};
	for(unsigned long time : times) {
		for(byte workload : workloads) {
			OUTPUT.clear();
			transferTimeWorkload(time, workload);
			snprintf(expected, sizeof(expected), "%d:%lu:%d\n", 0, time, workload);
			CHECK(OUTPUT == expected, expected);
		}
	}
	// Several messages are added one after the other
	OUTPUT.clear();
	transferInteger("8:", 1);
	transferFloat("2:", 1.0f);
	CHECK(OUTPUT == "8:1\n2:3F800000\n", OUTPUT.c_str());
	printf("%d failure(s)\n", failures);
	return failures;
}
