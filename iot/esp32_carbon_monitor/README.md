# ESP32 Firmware — Carbon Emission Monitor (MQ-135 + ESP32-WROOM-32)

## Overview

This directory contains the production Arduino firmware for the **ESP32 DevKit V1** integrated with the **MQ-135 gas/air-quality sensor**. The firmware periodically samples the analog sensor output, synchronizes UTC timestamps via NTP, buffers readings locally during network outages, and transmits telemetry packets to the existing Spring Boot backend API via HTTP REST.

> **Important Sensor Notice:**
> The MQ-135 is a general-purpose semiconductor gas/air-quality sensor (SnO₂).
> In this prototype, its output is treated as a **calibrated/prototype-estimated reading**,
> **NOT** as a regulatory-grade or laboratory-grade scientific measurement.
> It is **not** an NDIR sensor, and no regulatory certification is claimed.
> Raw ADC counts and measured millivolts are preserved as raw hardware telemetry.
> Mass emission calculations (kg and tonnes CO₂) are authoritatively performed on the Spring Boot backend using MySQL-configured company flow rates.

---

## Hardware Architecture & Circuit Schematic

| Component | Pin / Connection | Notes |
|-----------|------------------|-------|
| **ESP32 DevKit V1** | Pin D34 (GPIO 34) | ADC1 channel 6 (input-only, low-noise analog pin) |
| **MQ-135 VCC** | 5V (ESP32 VIN or External 5V) | Sensor heater requires stable 5.0V supply |
| **MQ-135 GND** | ESP32 GND (Common ground) | Common reference ground |
| **MQ-135 AOUT** | Connected to 22kΩ resistor | Analog gas concentration output (0V – 5.0V) |
| **Voltage Divider (R1)** | 22kΩ resistor | Placed between MQ-135 AOUT and ESP32 Pin D34 |
| **Voltage Divider (R2)** | 10kΩ resistor | Placed between ESP32 Pin D34 and GND |

### Voltage Divider Calculation
Because the MQ-135 sensor outputs up to 5.0V and the ESP32 ADC maximum safe input is 3.3V, the 22kΩ / 10kΩ voltage divider protects the ADC:

$$\text{Divider Ratio} = \frac{R_1 + R_2}{R_2} = \frac{22\,\text{k}\Omega + 10\,\text{k}\Omega}{10\,\text{k}\Omega} = \frac{32}{10} = 3.20$$

$$V_{\text{pin}} = V_{\text{sensor}} \times \frac{10}{32} = V_{\text{sensor}} \times 0.3125$$
$$V_{\text{sensor}} = V_{\text{pin}} \times 3.20$$

When the sensor outputs its maximum 5.0V, pin D34 sees only:
$$5.0\text{V} \times 0.3125 = 1.5625\text{V}$$
This is well within the 3.3V maximum rating of the ESP32 ADC.

---

## Transmission Protocol & API Contract

Readings are transmitted automatically every **30 seconds** via HTTP POST to the backend endpoint:

```http
POST /api/iot/readings
Content-Type: application/json

{
  "deviceId": "ESP32-GT-001",
  "deviceSecret": "secret-gt-001",
  "rawAdc": 1320,
  "voltageMv": 1056,
  "co2Ppm": 462.50,
  "timestamp": "2026-11-15T06:30:00Z"
}
```

### Backend Response Format
```json
{
  "readingId": 42,
  "deviceId": "ESP32-GT-001",
  "timestamp": "2026-11-15T06:30:00Z",
  "validationStatus": "VALID",
  "estimatedKgCo2": 7.497000,
  "validationReason": null,
  "rawAdc": 1320,
  "voltageMv": 1056
}
```

### Protocol Invariants
- **Authoritative Flow Rate**: The device never sends `flowRate`. Authoritative flow rate is resolved from MySQL on the backend.
- **Authoritative Emission Calculation**: The device never calculates or sends emissions in kg or tonnes.
- **Company Resolution**: The backend derives the company ownership from the authenticated `deviceId`. Never trust a client-supplied `companyId`.
- **NTP UTC Timestamps**: Timestamps are ISO-8601 UTC strings synchronized via NTP (`pool.ntp.org`).

---

## Offline Buffering & Resilience

When the backend REST API is unreachable (e.g. Wi-Fi outage or network glitch):
1. **Local Ring Buffer**: Circular buffer with capacity for **100 readings** (~50 minutes of data at 30-second intervals).
2. **Non-blocking Sensor Sampling**: Sensor sampling continues uninterrupted even when offline.
3. **Automatic Drain on Reconnection**: When Wi-Fi / backend connectivity is restored, the buffered readings are transmitted in chronological FIFO order.
4. **Duplicate Protection**: Backend idempotency ensures replayed or retried readings with identical timestamps are safely recognized as `DUPLICATE` without double-counting emissions.

---

## How to Configure and Flash the Firmware

1. Open Arduino IDE (v2.x recommended).
2. Install the ESP32 board package:
   - Go to **Tools → Board → Boards Manager**, search for `esp32` by Espressif Systems, and install.
   - Select **ESP32 Dev Module** under **Tools → Board → esp32**.
3. Copy `config.example.h` to `config.h`:
   ```bash
   cp iot/esp32/config.example.h iot/esp32/config.h
   ```
4. Edit `iot/esp32/config.h`:
   - Set `WIFI_SSID` and `WIFI_PASSWORD` for your Wi-Fi network.
   - Set `BACKEND_URL` to your workstation's LAN IP (e.g. `http://192.168.1.150:8080/api/iot/readings`).
   - Set `DEVICE_ID` and `DEVICE_SECRET` (e.g. `ESP32-GT-001` and `secret-gt-001`).
5. Open `esp32_carbon_monitor.ino` in Arduino IDE.
6. Connect the ESP32 via USB and select the appropriate COM port.
7. Click **Upload**.
8. Open the Serial Monitor at **115200 baud** to view real-time transmission logs.
