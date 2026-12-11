/*
 * ======================================================================================
 * Blockchain-Based IoT Carbon Credit Trading Platform — ESP32 Firmware
 * Version: 2.1 (Review-corrected build)
 * ======================================================================================
 * Hardware Configuration:
 *   - Microcontroller: ESP32 DevKit V1 (ESP32-WROOM-32)
 *   - Gas Sensor:      MQ-135 Gas / Air-Quality Sensor
 *   - Analog Pin:      GPIO 34 (D34, ADC1 Channel 6, input-only, no internal pull-up)
 *   - Input Protection: Voltage Divider
 *       R1 = 22 kΩ  (between MQ-135 AOUT and GPIO34)
 *       R2 = 10 kΩ  (between GPIO34 and GND)
 *       V_pin    = V_sensor × (10 / (22 + 10)) = V_sensor / 3.20
 *       V_sensor = V_pin   × ((22 + 10) / 10)  = V_pin   × 3.20
 *       The divider protects the ESP32 3.3 V ADC input from the MQ-135's 5 V output.
 *
 * Sensor Measurement Policy (read before changing):
 *   ┌─────────────────────────────────────────────────────────────────────────────┐
 *   │  PROTOTYPE ESTIMATE — NOT REGULATORY-GRADE CO₂                             │
 *   │                                                                             │
 *   │  The MQ-135 is a metal-oxide (SnO₂) semiconductor sensor, NOT a certified  │
 *   │  NDIR CO₂ instrument. Its resistance changes with many gases simultaneously.│
 *   │  The voltage-to-ppm formula below is an UNCALIBRATED PROTOTYPE ESTIMATE     │
 *   │  derived from typical ambient air behaviour. It is intentionally labelled   │
 *   │  "co2EstimateUncalibrated" throughout this firmware.                        │
 *   │                                                                             │
 *   │  The estimate is transmitted as the "co2Ppm" JSON field because the backend │
 *   │  API accepts that field. The backend NEVER derives CO₂ from raw telemetry;  │
 *   │  co2Ppm must always be explicitly supplied by the firmware.                 │
 *   │                                                                             │
 *   │  Authoritative emission mass calculations (kg CO₂ / carbon credits) are     │
 *   │  performed exclusively on the Spring Boot backend using the registered       │
 *   │  device flow rate — never computed here.                                    │
 *   └─────────────────────────────────────────────────────────────────────────────┘
 *
 * Offline Buffer Limitations (read before relying on buffering):
 *   ┌─────────────────────────────────────────────────────────────────────────────┐
 *   │  LIMITATION: The offline ring buffer is RAM-only (heap/BSS).               │
 *   │  ALL buffered readings are LOST on ESP32 restart or power loss.             │
 *   │  If persistence across restarts is required, persist to SPIFFS or an SD     │
 *   │  card instead of this buffer.                                               │
 *   └─────────────────────────────────────────────────────────────────────────────┘
 *
 * NTP / Timestamp Policy:
 *   ┌─────────────────────────────────────────────────────────────────────────────┐
 *   │  Readings are ONLY transmitted (or buffered for later transmission) when    │
 *   │  NTP time is synchronized. If NTP fails, sensor readings are sampled and    │
 *   │  printed to Serial but are NOT enqueued or transmitted. The backend rejects │
 *   │  fake timestamps, so we do not generate them.                               │
 *   └─────────────────────────────────────────────────────────────────────────────┘
 * ======================================================================================
 */

#include <HTTPClient.h>
#include <WiFi.h>
#include <time.h>

// ---------------------------------------------------------------------------
// Configuration: include user-specific config.h (never committed to Git).
// If config.h does not exist, fall back to config.example.h as a build guard.
// ---------------------------------------------------------------------------
#if __has_include("config.h")
#include "config.h"
#else
#include "config.example.h"
#warning "Using config.example.h — copy it to config.h and fill in your credentials."
#endif

// ---------------------------------------------------------------------------
// Compile-time defaults (overridden by config.h values)
// ---------------------------------------------------------------------------
#ifndef SENSOR_PIN
#define SENSOR_PIN 34
#endif

#ifndef READING_INTERVAL_MS
#define READING_INTERVAL_MS 30000UL   // 30 seconds
#endif

#ifndef SENSOR_ADC_SAMPLES
#define SENSOR_ADC_SAMPLES 20         // Oversampling count to reduce ADC noise
#endif

#ifndef VOLTAGE_DIVIDER_RATIO
// R1=22kΩ, R2=10kΩ → ratio = (22+10)/10 = 3.20
#define VOLTAGE_DIVIDER_RATIO 3.20f
#endif

#ifndef OFFLINE_BUFFER_CAPACITY
#define OFFLINE_BUFFER_CAPACITY 100   // Max readings held in RAM before oldest is dropped
#endif

#ifndef RETRY_MAX_BACKOFF_MS
#define RETRY_MAX_BACKOFF_MS 60000UL  // Cap exponential backoff at 60 seconds
#endif

#ifndef NTP_SERVER_1
#define NTP_SERVER_1 "pool.ntp.org"
#endif

#ifndef NTP_SERVER_2
#define NTP_SERVER_2 "time.nist.gov"
#endif

// ---------------------------------------------------------------------------
// Data structure for one sensor reading
// ---------------------------------------------------------------------------
struct SensorReading {
  int   rawAdc;                   // Raw 12-bit ADC count (0 – 4095)
  int   voltageMv;                // Sensor output voltage in mV (divider-compensated)
  float co2EstimateUncalibrated;  // !! UNCALIBRATED PROTOTYPE ESTIMATE ONLY !!
                                  // Transmitted as JSON "co2Ppm" to satisfy the
                                  // backend API contract, but this value is NOT
                                  // scientific or regulatory-grade CO₂ ppm.
  char  timestamp[32];            // ISO-8601 UTC (e.g. "2026-11-15T06:30:00Z")
  bool  timestampValid;           // false → NTP not synced; reading must NOT be transmitted
};

// ---------------------------------------------------------------------------
// Offline ring buffer (RAM-only — lost on restart)
// ---------------------------------------------------------------------------
static SensorReading readingBuffer[OFFLINE_BUFFER_CAPACITY];
static int  bufferHead  = 0;
static int  bufferTail  = 0;
static int  bufferCount = 0;

// ---------------------------------------------------------------------------
// Timing state
// ---------------------------------------------------------------------------
static unsigned long lastSampleTime          = 0;
static unsigned long lastWifiReconnectAttempt = 0;
static unsigned long lastDrainAttempt        = 0;
static unsigned long currentBackoffMs        = 5000UL;
static bool          ntpSynchronized         = false;

// Auth-failure latch: once a 401 is received, halt ALL further transmission
// until the device is power-cycled. The secret cannot change at runtime.
static bool authFailureLatched = false;

// ---------------------------------------------------------------------------
// Forward declarations
// ---------------------------------------------------------------------------
void          connectToWiFi();
bool          synchronizeNTP();
bool          getISOTimestamp(char *buf, size_t maxLen);
SensorReading takeSensorReading();
bool          sendReadingToBackend(const SensorReading &reading);
bool          enqueueReading(const SensorReading &reading);
bool          dequeueReading(SensorReading &out);
void          drainOfflineBuffer();

// ===========================================================================
// setup()
// ===========================================================================
void setup() {
  Serial.begin(115200);
  delay(1500);

  Serial.println();
  Serial.println("==============================================================");
  Serial.println("  CARBON CREDIT PLATFORM — ESP32 + MQ-135 TELEMETRY NODE     ");
  Serial.println("==============================================================");
  Serial.printf("Device ID:           %s\n",     DEVICE_ID);
  Serial.printf("Backend Endpoint:    %s\n",     BACKEND_URL);
  Serial.printf("Sensor Analog Pin:   GPIO %d\n", SENSOR_PIN);
  Serial.printf("Divider Ratio:       %.2fx  (R1=22kΩ, R2=10kΩ)\n", VOLTAGE_DIVIDER_RATIO);
  Serial.printf("Sampling Interval:   %lu ms\n", (unsigned long)READING_INTERVAL_MS);
  Serial.printf("Buffer Capacity:     %d readings (RAM-only, lost on restart)\n",
                OFFLINE_BUFFER_CAPACITY);
  Serial.println("--------------------------------------------------------------");
  Serial.println("NOTICE: MQ-135 output is a PROTOTYPE ESTIMATE. Scientific /");
  Serial.println("regulatory-grade CO2 measurement is NOT claimed.");
  Serial.println("==============================================================");

  // ---- Guard: reject localhost / loopback backend URLs at boot ----
  {
    String url = String(BACKEND_URL);
    if (url.indexOf("localhost") >= 0 || url.indexOf("127.0.0.1") >= 0) {
      Serial.println();
      Serial.println("╔══════════════════════════════════════════════════════════════╗");
      Serial.println("║ CONFIG ERROR: BACKEND_URL must be a LAN IP address,         ║");
      Serial.println("║ not 'localhost' or '127.0.0.1'.                              ║");
      Serial.println("║ Update config.h with your machine's local network IP and    ║");
      Serial.println("║ re-flash the firmware.                                       ║");
      Serial.println("╚══════════════════════════════════════════════════════════════╝");
      // Halt permanently — do not proceed with a misconfigured endpoint.
      while (true) { delay(1000); }
    }
  }

  // ADC configuration
  analogReadResolution(12);       // 12-bit: 0 – 4095
#if defined(ADC_11db)
  analogSetPinAttenuation(SENSOR_PIN, ADC_11db); // 0 – ~3.3 V full-scale range
#elif defined(ADC_ATTEN_DB_11)
  analogSetPinAttenuation(SENSOR_PIN, ADC_ATTEN_DB_11);
#endif

  // Wi-Fi
  connectToWiFi();

  // NTP (requires Wi-Fi)
  if (WiFi.status() == WL_CONNECTED) {
    synchronizeNTP();
  }

  Serial.println("\n[SYSTEM] Entering main sampling loop...\n");
}

// ===========================================================================
// loop()
// ===========================================================================
void loop() {
  unsigned long now = millis();

  // ---- 1. Wi-Fi health check (non-blocking) ----
  if (WiFi.status() != WL_CONNECTED) {
    if (now - lastWifiReconnectAttempt >= 10000UL) {
      lastWifiReconnectAttempt = now;
      Serial.println("[WIFI] Connection lost. Attempting background reconnect...");
      WiFi.reconnect();
    }
  } else {
    // Re-attempt NTP if not yet synced
    if (!ntpSynchronized) {
      synchronizeNTP();
    }

    // Drain offline backlog (respects exponential backoff and auth-failure latch)
    if (!authFailureLatched && bufferCount > 0 &&
        (now - lastDrainAttempt >= currentBackoffMs)) {
      lastDrainAttempt = now;
      drainOfflineBuffer();
    }
  }

  // ---- 2. Periodic sensor sampling (every 30 s) ----
  if (now - lastSampleTime >= READING_INTERVAL_MS || lastSampleTime == 0) {
    lastSampleTime = now;

    SensorReading current = takeSensorReading();

    // --- NTP timestamp guard ---
    if (!current.timestampValid) {
      Serial.println("[SKIP] NTP not synchronized — reading NOT queued or transmitted.");
      Serial.println("       Fake timestamps are never generated.");
      Serial.println("       Waiting for NTP sync before accepting readings.");
      delay(10);
      return;
    }

    // --- Auth-failure latch guard ---
    if (authFailureLatched) {
      Serial.println("[SKIP] Auth failure latched (401). Re-flash firmware with correct credentials.");
      delay(10);
      return;
    }

    // Attempt direct transmission when Wi-Fi is available and buffer is empty
    bool sentDirectly = false;
    if (WiFi.status() == WL_CONNECTED && bufferCount == 0) {
      sentDirectly = sendReadingToBackend(current);
    }

    // If not sent, enqueue for later delivery
    if (!sentDirectly) {
      if (!authFailureLatched) {   // Re-check: sendReadingToBackend may have latched
        enqueueReading(current);
      }
    }
  }

  delay(10); // Yield to RTOS / watchdog
}

// ===========================================================================
// Sensor Sampling — MQ-135 on GPIO34 via 22kΩ / 10kΩ voltage divider
// ===========================================================================
SensorReading takeSensorReading() {
  SensorReading r;
  r.timestampValid          = false;
  r.co2EstimateUncalibrated = 0.0f;
  r.rawAdc                  = 0;
  r.voltageMv               = 0;
  r.timestamp[0]            = '\0';

  // ---- 1. Oversample to reduce ADC noise ----
  long rawSum = 0;
  for (int i = 0; i < SENSOR_ADC_SAMPLES; i++) {
    rawSum += analogRead(SENSOR_PIN);
    delay(5);
  }
  r.rawAdc = (int)(rawSum / SENSOR_ADC_SAMPLES);

  // ---- 2. Pin voltage (factory eFuse-calibrated when available) ----
  uint32_t pinMv = analogReadMilliVolts(SENSOR_PIN);
  if (pinMv == 0 && r.rawAdc > 0) {
    // Fallback: linear approximation when eFuse calibration is unavailable
    pinMv = (uint32_t)((r.rawAdc * 3300.0f) / 4095.0f);
  }

  // ---- 3. Compensate for voltage divider: V_sensor = V_pin × 3.20 ----
  //         R1 = 22 kΩ (series), R2 = 10 kΩ (shunt to GND)
  //         Ratio = (R1 + R2) / R2 = 32 / 10 = 3.20
  r.voltageMv = (int)(pinMv * VOLTAGE_DIVIDER_RATIO);

  // ---- 4. PROTOTYPE ESTIMATE (not calibrated CO₂ ppm) ----
  //   Formula: estimate = 400 + (V_sensor − V_baseline) × slope
  //   This is a simplified linear approximation based on typical MQ-135 ambient
  //   air behaviour. It has NOT been validated against reference CO₂ instruments.
  //   The backend stores this as "co2Ppm" but it is clearly an estimate.
  //   Bounds: clamped to [350, 2500] ppm — safely within the backend's [300, 10000].
  const float BASELINE_SENSOR_MV = 500.0f;
  float est = 400.0f;
  if (r.voltageMv > BASELINE_SENSOR_MV) {
    est = 400.0f + (r.voltageMv - BASELINE_SENSOR_MV) * 0.45f;
  } else {
    est = 400.0f - (BASELINE_SENSOR_MV - r.voltageMv) * 0.10f;
  }
  if (est < 350.0f) est = 350.0f;
  if (est > 2500.0f) est = 2500.0f;
  r.co2EstimateUncalibrated = est;

  // ---- 5. UTC timestamp from NTP ----
  //   POLICY: If NTP is not synchronized we do NOT fabricate a timestamp.
  //   r.timestampValid remains false; the caller must skip transmission.
  r.timestampValid = getISOTimestamp(r.timestamp, sizeof(r.timestamp));

  // ---- Serial output ----
  Serial.println("--------------------------------------------------------------");
  if (r.timestampValid) {
    Serial.printf("[SENSOR] Time:        %s\n", r.timestamp);
  } else {
    Serial.println("[SENSOR] Time:        *** NTP NOT SYNCED — timestamp unavailable ***");
  }
  Serial.printf("[SENSOR] Pin D34:     Raw ADC = %d / 4095 | Pin = %u mV\n",
                r.rawAdc, pinMv);
  Serial.printf("[SENSOR] Sensor out:  %d mV  (divider compensated, ratio=%.2f)\n",
                r.voltageMv, VOLTAGE_DIVIDER_RATIO);
  Serial.printf("[SENSOR] CO₂ est.:   %.2f ppm  !! PROTOTYPE ESTIMATE — NOT calibrated CO₂ !!\n",
                r.co2EstimateUncalibrated);

  return r;
}

// ===========================================================================
// HTTP POST to Spring Boot backend
// Returns:
//   true  → backend accepted the reading (HTTP 200)
//   false → transmission failed or backend rejected (see HTTP code handling)
//
// IMPORTANT: Side-effects on auth failure:
//   HTTP 401 sets authFailureLatched = true. The caller must NOT re-enqueue
//   the reading — the credential is wrong for every reading in the buffer too.
// ===========================================================================
bool sendReadingToBackend(const SensorReading &reading) {
  if (WiFi.status() != WL_CONNECTED) {
    Serial.println("[HTTP] Skipped: Wi-Fi disconnected.");
    return false;
  }

  if (authFailureLatched) {
    Serial.println("[HTTP] Skipped: auth failure latched (device credential rejected by backend).");
    return false;
  }

  if (!reading.timestampValid) {
    Serial.println("[HTTP] Skipped: timestamp not valid (NTP not synced).");
    return false;
  }

  HTTPClient http;
  http.begin(BACKEND_URL);
  http.addHeader("Content-Type", "application/json");
  http.setTimeout(8000);

  // JSON payload — matches IoTReadingRequest schema exactly:
  // {
  //   "deviceId":     "ESP32-GT-001",
  //   "deviceSecret": "secret-gt-001",
  //   "rawAdc":       1320,
  //   "voltageMv":    1056,
  //   "co2Ppm":       462.50,          ← uncalibrated prototype estimate from firmware
  //   "timestamp":    "2026-11-15T06:30:00Z"
  // }
  char payload[280];
  snprintf(payload, sizeof(payload),
           "{\"deviceId\":\"%s\",\"deviceSecret\":\"%s\","
           "\"rawAdc\":%d,\"voltageMv\":%d,"
           "\"co2Ppm\":%.2f,\"timestamp\":\"%s\"}",
           DEVICE_ID, DEVICE_SECRET,
           reading.rawAdc, reading.voltageMv,
           reading.co2EstimateUncalibrated,
           reading.timestamp);

  Serial.printf("[HTTP] POST %s\n", BACKEND_URL);
  Serial.printf("[HTTP] Payload: %s\n", payload);

  int  httpCode = http.POST(payload);
  bool accepted = false;

  if (httpCode > 0) {
    String body = http.getString();
    Serial.printf("[HTTP] Response %d: %s\n", httpCode, body.c_str());

    switch (httpCode) {
      case 200: {
        // Inspect backend JSON payload outcome:
        // Response schema: {"readingId":..., "deviceId":"...", "validationStatus":"VALID"|"INVALID"|"DUPLICATE"|"SUSPICIOUS", ...}
        if (body.indexOf("\"validationStatus\":\"VALID\"") >= 0) {
          Serial.println("[BACKEND] ✓ Reading validated as VALID and stored in MySQL.");
          accepted = true;
        } else if (body.indexOf("\"validationStatus\":\"DUPLICATE\"") >= 0) {
          Serial.println("[BACKEND] ℹ Reading acknowledged as DUPLICATE (already recorded in MySQL).");
          accepted = true;
        } else if (body.indexOf("\"validationStatus\":\"SUSPICIOUS\"") >= 0) {
          Serial.println("[BACKEND] ⚠ Reading flagged as SUSPICIOUS (anomaly recorded in MySQL).");
          accepted = true;
        } else if (body.indexOf("\"validationStatus\":\"INVALID\"") >= 0) {
          Serial.println("[BACKEND] ⚠ Reading flagged as INVALID by validation rules (recorded in MySQL).");
          accepted = true;
        } else {
          Serial.println("[BACKEND] ⚠ Unrecognized 200 response body format. Keeping in buffer.");
          accepted = false;
        }
        if (accepted) {
          currentBackoffMs = 5000UL;
        }
        break;
      }

      case 401:
        // Wrong deviceId or deviceSecret — will never succeed; latch and halt
        Serial.println("[BACKEND] ✗ 401 UNAUTHORIZED: device credentials rejected.");
        Serial.println("           Check DEVICE_ID and DEVICE_SECRET in config.h,");
        Serial.println("           confirm device is ACTIVE in MySQL iot_devices table.");
        Serial.println("           Latching auth-failure flag — re-flash to recover.");
        authFailureLatched = true;
        accepted = false;
        break;

      case 400:
        // Malformed payload or backend validation failure (INVALID / bad timestamp)
        // The backend has seen this reading and explicitly rejected it.
        // For 400, we treat the reading as permanently rejected — do not retry.
        Serial.println("[BACKEND] ✗ 400 BAD REQUEST: permanently rejected by backend schema/timestamp validation.");
        accepted = true; // Consumed — permanently rejected; advance buffer
        break;

      case 409:
        // Duplicate reading (backend deduplication key already seen)
        Serial.println("[BACKEND] ✗ 409 CONFLICT: duplicate reading (already stored).");
        accepted = true; // Consumed — advance buffer past this duplicate
        break;

      default:
        Serial.printf("[BACKEND] ✗ Unexpected HTTP %d — will retry later.\n", httpCode);
        accepted = false;
        currentBackoffMs = (unsigned long)min((unsigned long)(currentBackoffMs * 2), (unsigned long)RETRY_MAX_BACKOFF_MS);
        break;
    }
  } else {
    // Network-level failure (timeout, DNS, TCP reset, etc.)
    Serial.printf("[HTTP] ✗ Connection failed: %s\n",
                  http.errorToString(httpCode).c_str());
    accepted = false;
    currentBackoffMs = (unsigned long)min((unsigned long)(currentBackoffMs * 2), (unsigned long)RETRY_MAX_BACKOFF_MS);
  }

  http.end();
  return accepted;
}

// ===========================================================================
// Offline ring buffer — RAM-only, LOST on restart
// ===========================================================================
bool enqueueReading(const SensorReading &reading) {
  if (!reading.timestampValid) {
    Serial.println("[BUFFER] Rejected enqueue: timestamp invalid (NTP not synced).");
    return false;
  }
  if (bufferCount >= OFFLINE_BUFFER_CAPACITY) {
    // Buffer full: silently drop oldest reading to preserve timeline continuity
    bufferTail = (bufferTail + 1) % OFFLINE_BUFFER_CAPACITY;
    bufferCount--;
    Serial.println("[BUFFER] WARNING: Buffer full — oldest reading dropped.");
  }

  readingBuffer[bufferHead] = reading;
  bufferHead = (bufferHead + 1) % OFFLINE_BUFFER_CAPACITY;
  bufferCount++;
  Serial.printf("[BUFFER] Queued. Backlog: %d / %d\n", bufferCount, OFFLINE_BUFFER_CAPACITY);
  return true;
}

bool dequeueReading(SensorReading &out) {
  if (bufferCount == 0) return false;
  out      = readingBuffer[bufferTail];
  bufferTail = (bufferTail + 1) % OFFLINE_BUFFER_CAPACITY;
  bufferCount--;
  return true;
}

// ---------------------------------------------------------------------------
// drainOfflineBuffer — sends buffered readings to the backend one at a time.
//
// Removal policy (critical correctness requirement):
//   A reading is removed from the buffer ONLY when sendReadingToBackend()
//   returns true, meaning the backend has either:
//     (a) accepted and stored the reading (HTTP 200), OR
//     (b) explicitly and permanently rejected it (HTTP 400 / 409).
//   Network failures (httpCode < 0) or server errors (5xx) return false and
//   leave the reading at the head of the queue for the next drain cycle.
//
// Auth-failure (HTTP 401):
//   authFailureLatched is set inside sendReadingToBackend(). drainOfflineBuffer
//   checks the latch before every iteration and stops immediately.
//   There is NO point retrying buffered readings with a wrong credential.
// ---------------------------------------------------------------------------
void drainOfflineBuffer() {
  Serial.printf("[BUFFER] Draining %d buffered reading(s)...\n", bufferCount);

  while (bufferCount > 0 && WiFi.status() == WL_CONNECTED && !authFailureLatched) {
    // Inspect oldest reading without removing it yet
    SensorReading &candidate = readingBuffer[bufferTail];

    bool consumed = sendReadingToBackend(candidate);

    if (consumed) {
      // Backend accepted or permanently rejected: advance the queue
      SensorReading discarded;
      dequeueReading(discarded);
      delay(200); // Brief gap between consecutive POSTs
    } else {
      // Transient failure: leave reading in buffer, stop draining
      Serial.println("[BUFFER] Drain paused — backend unavailable or backoff active.");
      break;
    }
  }

  if (authFailureLatched) {
    Serial.println("[BUFFER] Drain halted permanently: auth failure (401).");
    Serial.printf("[BUFFER] %d undeliverable readings remain in buffer.\n", bufferCount);
  }
}

// ===========================================================================
// Wi-Fi connection (blocking on boot, non-blocking reconnects in loop())
// ===========================================================================
void connectToWiFi() {
  Serial.printf("[WIFI] Connecting to SSID '%s'", WIFI_SSID);
  WiFi.mode(WIFI_STA);
  WiFi.setAutoReconnect(true);
  WiFi.persistent(true);
  WiFi.begin(WIFI_SSID, WIFI_PASSWORD);

  unsigned long start = millis();
  while (WiFi.status() != WL_CONNECTED && millis() - start < 15000UL) {
    delay(500);
    Serial.print(".");
  }

  if (WiFi.status() == WL_CONNECTED) {
    Serial.println(" CONNECTED");
    Serial.printf("[WIFI] IP: %s | RSSI: %d dBm\n",
                  WiFi.localIP().toString().c_str(), WiFi.RSSI());
  } else {
    Serial.println(" TIMEOUT");
    Serial.println("[WIFI] Running in offline-buffer mode — will retry in background.");
  }
}

// ===========================================================================
// NTP synchronization
// ===========================================================================
bool synchronizeNTP() {
  Serial.println("[NTP] Synchronizing UTC time...");
  configTime(0, 0, NTP_SERVER_1, NTP_SERVER_2); // Always UTC (offset = 0)

  time_t now = time(nullptr);
  int retries = 0;
  // Unix epoch 1700000000 = 2023-11-14 — any real timestamp must exceed this
  while (now < 1700000000 && retries < 10) {
    delay(500);
    now = time(nullptr);
    retries++;
  }

  if (now >= 1700000000) {
    struct tm ti;
    gmtime_r(&now, &ti);
    char buf[48];
    strftime(buf, sizeof(buf), "%Y-%m-%d %H:%M:%S UTC", &ti);
    Serial.printf("[NTP] Synchronized: %s\n", buf);
    ntpSynchronized = true;
    return true;
  } else {
    Serial.println("[NTP] Failed — will retry when Wi-Fi is connected.");
    ntpSynchronized = false;
    return false;
  }
}

// ---------------------------------------------------------------------------
// getISOTimestamp — writes an ISO-8601 UTC string into buffer.
// Returns false if the system clock is not yet set (NTP not synced).
// NEVER generates a fabricated/uptime-based timestamp.
// ---------------------------------------------------------------------------
bool getISOTimestamp(char *buffer, size_t maxLen) {
  time_t now = time(nullptr);
  if (now < 1700000000) {
    // Clock not set — do not fabricate a timestamp
    return false;
  }
  struct tm ti;
  gmtime_r(&now, &ti);
  strftime(buffer, maxLen, "%Y-%m-%dT%H:%M:%SZ", &ti);
  return true;
}
