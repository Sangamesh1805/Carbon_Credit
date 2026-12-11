# IoT Simulator

## Overview

The IoT Simulator submits mock sensor readings to the Spring Boot backend
through the **exact same REST API** and payload schema that the physical ESP32 device uses.

There is **no separate simulator-only backend endpoint**. Both the simulator and the physical
hardware send data to:

```http
POST /api/iot/readings
Content-Type: application/json
```

---

## Payload Format

```json
{
  "deviceId": "ESP32-001",
  "deviceSecret": "your_device_secret",
  "co2Ppm": 450.25,
  "timestamp": "2026-09-07T10:30:00Z"
}
```

### Protocol Constraints
- `companyId`, `flowRate`, and `estimatedKgCo2` are **rejected / ignored** if supplied. The backend resolves company and authoritative flowRate from MySQL.
- Reading interval is nominally **30 seconds**.
- Timestamps must be in UTC (`Instant`).
- Device authentication uses `deviceId` and `deviceSecret` validated against BCrypt hash in MySQL.

---

## Usage Example (Python)

```bash
# Example invocation
python simulator.py \
  --device-id ESP32-001 \
  --device-secret secret123 \
  --api-url http://localhost:8080/api/iot/readings \
  --interval 30
```
