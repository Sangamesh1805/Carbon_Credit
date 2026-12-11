// =============================================================
// ESP32 + MQ-135 Configuration Template
// =============================================================
// Copy this file to config.h and fill in your actual values.
// config.h is gitignored to protect your Wi-Fi & device credentials.
//
// Hardware Wiring:
//   MQ-135 VCC  --> 5V (ESP32 VIN or external regulated 5V)
//   MQ-135 GND  --> ESP32 GND
//   MQ-135 AOUT --> R1 (22kΩ) --> ESP32 GPIO 34 (D34)
//                                   |
//                                 R2 (10kΩ)
//                                   |
//                                  GND
//
// Voltage Divider:
//   V_pin = V_sensor * (10k / (22k + 10k)) = V_sensor * (10 / 32)
//   V_sensor = V_pin * (32 / 10) = V_pin * 3.2
//   Protects ESP32 ADC (max 3.3V) when MQ-135 outputs up to 5.0V.
// =============================================================

#ifndef CONFIG_H
#define CONFIG_H

// --- Wi-Fi Credentials ---
#define WIFI_SSID             "your_wifi_ssid"
#define WIFI_PASSWORD         "your_wifi_password"

// --- Backend API Endpoint ---
// Note: When testing from ESP32 on the same LAN, use your workstation's LAN IP
// (e.g. http://192.168.1.X:8080/api/iot/readings), NOT localhost.
#define BACKEND_URL           "http://192.168.1.100:8080/api/iot/readings"

// --- Registered Device Credentials ---
// Pre-seeded demo device for GreenTech Industries:
//   DEVICE_ID: "ESP32-GT-001"
//   DEVICE_SECRET: "secret-gt-001"
#define DEVICE_ID             "ESP32-GT-001"
#define DEVICE_SECRET         "secret-gt-001"

// --- Hardware & Sensor Sampling ---
#define SENSOR_PIN            34           // ESP32 ADC1 channel (GPIO 34 / D34)
#define READING_INTERVAL_MS   30000        // 30 seconds transmission interval
#define SENSOR_ADC_SAMPLES    20           // Oversampling count to filter analog noise

// --- Voltage Divider Parameters (22kΩ + 10kΩ) ---
#define R1_DIVIDER_OHMS       22000.0f     // Resistor between sensor AOUT and GPIO 34
#define R2_DIVIDER_OHMS       10000.0f     // Resistor between GPIO 34 and GND
#define VOLTAGE_DIVIDER_RATIO ((R1_DIVIDER_OHMS + R2_DIVIDER_OHMS) / R2_DIVIDER_OHMS) // 3.20x

// --- Offline Resilient Buffer ---
#define OFFLINE_BUFFER_CAPACITY 100        // Capacity for ~50 minutes of readings during outage
#define RETRY_MAX_BACKOFF_MS    60000UL    // Max backoff retry interval (60 seconds)

// --- NTP Time Synchronization (UTC) ---
#define NTP_SERVER_1          "pool.ntp.org"
#define NTP_SERVER_2          "time.nist.gov"
#define UTC_OFFSET_SEC        0            // 0 = UTC
#define DAYLIGHT_OFFSET_SEC   0            // UTC has no DST

#endif // CONFIG_H
