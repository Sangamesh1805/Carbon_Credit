const API_BASE = 'http://localhost:8080/api';

async function runIoTTests() {
  console.log('====================================================');
  console.log('Section 12: IoT Ingestion End-to-End Test Suite');
  console.log('====================================================\n');

  let passed = 0;
  let total = 0;

  function assert(name, condition, details = '') {
    total++;
    if (condition) {
      passed++;
      console.log(`✅ [PASS] ${name} ${details ? '(' + details + ')' : ''}`);
    } else {
      console.error(`❌ [FAIL] ${name} ${details ? '(' + details + ')' : ''}`);
    }
  }

  // Generate dynamic timestamps advancing monotonically within acceptable clock-skew limits (<= 60s future)
  const now = Date.now();
  const validTimestamp = new Date(now + 1000).toISOString();
  const nextTimestamp = new Date(now + 2000).toISOString();

  // 1. Valid Reading (with hardware telemetry fields: rawAdc and voltageMv)
  try {
    const res = await fetch(`${API_BASE}/iot/readings`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        deviceId: 'ESP32-GT-001',
        deviceSecret: 'secret-gt-001',
        rawAdc: 1395,
        voltageMv: 1116,
        co2Ppm: 510.0,
        timestamp: validTimestamp
      })
    });
    const data = await res.json();
    assert(
      '12.1 Valid IoT Reading Ingestion',
      res.status === 200 && (data.validationStatus === 'VALID' || data.validationStatus === 'SUSPICIOUS' || data.validationStatus === 'DUPLICATE'),
      `ID: ${data.readingId}, Status: ${data.validationStatus}, EstKg: ${data.estimatedKgCo2}, rawAdc: ${data.rawAdc}`
    );
  } catch (err) {
    assert('12.1 Valid IoT Reading Ingestion', false, err.message);
  }

  // 2. Duplicate Reading (Exact same deviceId & timestamp)
  try {
    const res = await fetch(`${API_BASE}/iot/readings`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        deviceId: 'ESP32-GT-001',
        deviceSecret: 'secret-gt-001',
        rawAdc: 1395,
        voltageMv: 1116,
        co2Ppm: 510.0,
        timestamp: validTimestamp
      })
    });
    const data = await res.json();
    assert(
      '12.2 Duplicate IoT Reading Handling',
      res.status === 200 && data.validationStatus === 'DUPLICATE',
      `Status: ${data.validationStatus}, Reason: ${data.validationReason}`
    );
  } catch (err) {
    assert('12.2 Duplicate IoT Reading Handling', false, err.message);
  }

  // 3. Invalid CO2 Reading (< 300 ppm or > 10,000 ppm)
  try {
    const res = await fetch(`${API_BASE}/iot/readings`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        deviceId: 'ESP32-GT-001',
        deviceSecret: 'secret-gt-001',
        rawAdc: 120,
        voltageMv: 96,
        co2Ppm: 50.0, // Below 300 ppm threshold
        timestamp: nextTimestamp
      })
    });
    const data = await res.json();
    assert(
      '12.3 Invalid CO2 Reading Validation',
      res.status === 200 && data.validationStatus === 'INVALID',
      `Status: ${data.validationStatus}, Reason: ${data.validationReason}`
    );
  } catch (err) {
    assert('12.3 Invalid CO2 Reading Validation', false, err.message);
  }

  // 4. Unauthorized Device (Bad device secret)
  try {
    const res = await fetch(`${API_BASE}/iot/readings`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        deviceId: 'ESP32-GT-001',
        deviceSecret: 'wrong_secret_123',
        co2Ppm: 450.0,
        timestamp: new Date().toISOString()
      })
    });
    const data = await res.json().catch(() => ({}));
    assert(
      '12.4 Unauthorized Device Rejection',
      res.status === 401,
      `Status HTTP ${res.status} (${data.message || 'Unauthorized'})`
    );
  } catch (err) {
    assert('12.4 Unauthorized Device Rejection', false, err.message);
  }

  // 5. Malformed Request (Missing required fields)
  try {
    const res = await fetch(`${API_BASE}/iot/readings`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        deviceId: 'ESP32-GT-001'
        // missing secret, co2Ppm, timestamp
      })
    });
    assert(
      '12.5 Malformed Request Rejection',
      res.status >= 400,
      `Status HTTP ${res.status}`
    );
  } catch (err) {
    assert('12.5 Malformed Request Rejection', false, err.message);
  }

  // 6. Hardware Telemetry & Voltage Divider Verification
  try {
    const hwTimestamp = new Date(now + 3000).toISOString();
    const res = await fetch(`${API_BASE}/iot/readings`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        deviceId: 'ESP32-GT-001',
        deviceSecret: 'secret-gt-001',
        rawAdc: 1350,
        voltageMv: 1080,
        co2Ppm: 455.0,
        timestamp: hwTimestamp
      })
    });
    const data = await res.json();
    assert(
      '12.6 Hardware Telemetry Ingestion (rawAdc + voltageMv)',
      res.status === 200 && data.rawAdc === 1350 && data.voltageMv === 1080,
      `rawAdc: ${data.rawAdc}, voltageMv: ${data.voltageMv}, status: ${data.validationStatus}`
    );
  } catch (err) {
    assert('12.6 Hardware Telemetry Ingestion (rawAdc + voltageMv)', false, err.message);
  }

  console.log(`\nIoT End-to-End Results: ${passed} / ${total} passed.\n`);
  if (passed !== total) process.exit(1);
}

runIoTTests().catch(err => {
  console.error('Fatal error running IoT tests:', err);
  process.exit(1);
});
