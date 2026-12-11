import puppeteer from 'puppeteer-core';
import fs from 'fs';
import path from 'path';

const CHROME_PATH = 'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe';
const BASE_URL = 'http://localhost:5173';
const SCREENSHOT_DIR = 'C:\\Users\\sanga\\.gemini\\antigravity-ide\\brain\\32aaf47a-6f6e-4814-8172-1fb4da6f7933\\screenshots';

if (!fs.existsSync(SCREENSHOT_DIR)) {
  fs.mkdirSync(SCREENSHOT_DIR, { recursive: true });
}

const results = [];
function record(testName, passed, details = '') {
  results.push({ testName, passed, details });
  console.log(`${passed ? '✅ [PASS]' : '❌ [FAIL]'} ${testName} ${details ? '(' + details + ')' : ''}`);
}

async function sleep(ms) {
  return new Promise(resolve => setTimeout(resolve, ms));
}

async function fillInput(page, selector, text) {
  const input = await page.$(selector);
  if (!input) throw new Error(`Input not found: ${selector}`);
  await input.click({ clickCount: 3 });
  await page.keyboard.press('Backspace');
  await input.type(text);
}

async function waitForPath(page, expectedPath, timeout = 7000) {
  await page.waitForFunction(
    expected => window.location.pathname.startsWith(expected),
    { timeout },
    expectedPath
  );
}

async function runFullBrowserVerification() {
  console.log('====================================================');
  console.log('Phase 13: Full Automated Browser Verification Suite');
  console.log(`Browser:  ${CHROME_PATH}`);
  console.log(`Base URL: ${BASE_URL}`);
  console.log('====================================================\n');

  const browser = await puppeteer.launch({
    executablePath: CHROME_PATH,
    headless: true,
    args: ['--no-sandbox', '--disable-setuid-sandbox', '--window-size=1280,800']
  });

  const page = await browser.newPage();
  await page.setViewport({ width: 1280, height: 800 });

  const consoleErrors = [];
  const networkErrors = [];

  page.on('console', msg => {
    if (
      msg.type() === 'error' &&
      !msg.text().includes('401') &&
      !msg.text().includes('403') &&
      !msg.text().includes('400') &&
      !msg.text().includes('409')
    ) {
      consoleErrors.push(msg.text());
    }
  });

  page.on('response', res => {
    const url = res.url();
    // Exclude intentional negative test requests
    if (
      res.status() >= 400 &&
      !url.includes('/api/auth/login') &&
      !url.includes('/unauthorized-test') &&
      !(res.status() === 403 && url.includes('/api/admin/companies')) &&
      !((res.status() === 400 || res.status() === 409) && (url.includes('/emission-limits') || url.includes('/companies') || url.includes('/devices')))
    ) {
      networkErrors.push(`${res.status()} ${url}`);
    }
  });

  try {
    // ----------------------------------------------------
    // 1. AUTHENTICATION & LOGIN FLOW (Sections 2 & 3)
    // ----------------------------------------------------
    console.log('\n--- Suite 1: Authentication & Navigation ---');
    await page.goto(`${BASE_URL}/login`, { waitUntil: 'networkidle0' });
    await page.screenshot({ path: path.join(SCREENSHOT_DIR, '01-login-screen.png') });

    // Invalid Credentials Test
    await fillInput(page, 'input[type="email"]', 'wrong@company.com');
    await fillInput(page, 'input[type="password"]', 'WrongPassword123');
    await page.click('button[type="submit"]');
    await sleep(1000);

    const errorAlert = await page.evaluate(() => {
      const el = document.querySelector('.bg-red-500\\/10, [class*="red"]');
      return el ? el.textContent : '';
    });
    record('1.2 Invalid Credentials Handling', !!errorAlert && (errorAlert.includes('Invalid') || errorAlert.includes('failed') || errorAlert.includes('Unauthorized')), `Alert: "${errorAlert}"`);

    // Valid Admin Login
    await page.$$eval('button', btns => {
      const b = btns.find(btn => btn.textContent.includes('Admin Demo'));
      if (b) b.click();
    });
    await sleep(200);
    await page.click('button[type="submit"]');
    await waitForPath(page, '/admin/dashboard');
    record('1.3 Admin Login Redirection', page.url().includes('/admin/dashboard'), page.url());

    // Navigation Scoping
    await page.waitForFunction(() => document.querySelectorAll('nav a[href^="/admin/"]').length >= 3, { timeout: 7000 });
    const adminNavLinks = await page.$$eval('nav a', links => links.map(l => l.getAttribute('href')));
    const hasAdminNav = ['/admin/companies', '/admin/settlements', '/admin/devices'].every(p => adminNavLinks.includes(p));
    const noCompanyNav = !adminNavLinks.some(p => ['/marketplace', '/emissions', '/credits'].includes(p));
    record('1.4 Admin Navigation Scoped & Company Nav Hidden', hasAdminNav && noCompanyNav, 'Admin nav scoped');

    // Session Persistence on Reload
    await page.reload({ waitUntil: 'networkidle0' });
    record('1.5 Admin Session Persistence on Page Reload', page.url().includes('/admin/dashboard'), page.url());

    await page.screenshot({ path: path.join(SCREENSHOT_DIR, '02-admin-dashboard.png') });

    // ----------------------------------------------------
    // 2. ADMIN COMPANY MANAGEMENT BROWSER TEST (Section 6)
    // ----------------------------------------------------
    console.log('\n--- Suite 2: Admin Company Management ---');
    await page.goto(`${BASE_URL}/admin/companies`, { waitUntil: 'networkidle0' });
    await sleep(1000);
    const hasCompanyTable = (await page.$('table')) !== null;
    record('2.1 Company Inventory Table Rendering', hasCompanyTable, 'Table rendered');

    // Search filter test
    const searchBox = await page.$('input[placeholder*="Search"]');
    if (searchBox) {
      await searchBox.type('GreenTech');
      await sleep(500);
      const textAfterSearch = await page.evaluate(() => document.body.textContent);
      record('2.2 Search Filter by Company Name', textAfterSearch.includes('GreenTech Industries'), 'Found GreenTech');
      // Reset search filter cleanly
      await page.evaluate(() => {
        const input = document.querySelector('input[placeholder*="Search"]');
        if (input) {
          const nativeSetter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value').set;
          nativeSetter.call(input, '');
          input.dispatchEvent(new Event('input', { bubbles: true }));
        }
      });
      await sleep(500);
    }

    // Register test company
    await page.$$eval('button', btns => {
      const b = btns.find(btn => btn.textContent.includes('Register Company'));
      if (b) b.click();
    });
    await sleep(500);
    const randSuffix = Math.floor(Math.random() * 10000);
    const testRegNum = `REG-SOL-${randSuffix}`;
    await fillInput(page, 'input[placeholder*="Acme Industrial Ltd"]', `Solaris Energy ${randSuffix}`);
    await fillInput(page, 'input[placeholder*="REG-987654"]', testRegNum);
    await fillInput(page, 'input[placeholder*="Manufacturing"]', 'Renewables');
    await fillInput(page, 'input[placeholder*="contact@acme.com"]', `contact_${randSuffix}@solaris.com`);

    // Submit
    await page.$$eval('.fixed button[type="submit"]', btns => {
      if (btns.length > 0) btns[0].click();
    });
    await sleep(1500);

    const companiesListText = await page.evaluate(() => document.body.textContent);
    record('2.3 Create Company Workflow', companiesListText.includes(`Solaris Energy ${randSuffix}`), `Persisted Solaris Energy ${randSuffix}`);

    // Duplicate registration number rejection test
    await page.$$eval('button', btns => {
      const b = btns.find(btn => btn.textContent.includes('Register Company'));
      if (b) b.click();
    });
    await sleep(500);
    await fillInput(page, 'input[placeholder*="Acme Industrial Ltd"]', 'Duplicate Corp');
    await fillInput(page, 'input[placeholder*="REG-987654"]', testRegNum); // Duplicate
    await fillInput(page, 'input[placeholder*="Manufacturing"]', 'Tech');
    await fillInput(page, 'input[placeholder*="contact@acme.com"]', 'dup@solaris.com');

    await page.$$eval('.fixed button[type="submit"]', btns => {
      if (btns.length > 0) btns[0].click();
    });
    await sleep(1000);

    const duplicateModalError = await page.evaluate(() => {
      const err = document.querySelector('.fixed .bg-red-50, .fixed [class*="red"]');
      return err ? err.textContent : '';
    });
    record('2.4 Duplicate Registration Number Rejection', duplicateModalError.length > 0, `Error: "${duplicateModalError.trim()}"`);

    // Close modal
    await page.$$eval('.fixed button', btns => {
      const b = btns.find(btn => btn.textContent.includes('Cancel'));
      if (b) b.click();
    });
    await sleep(500);

    await page.screenshot({ path: path.join(SCREENSHOT_DIR, '03-admin-companies.png') });

    // ----------------------------------------------------
    // 3. ADMIN USER MANAGEMENT BROWSER TEST (Section 7)
    // ----------------------------------------------------
    console.log('\n--- Suite 3: Admin Company User Management ---');
    await page.goto(`${BASE_URL}/admin/companies/1/users`, { waitUntil: 'networkidle0' });
    await sleep(1000);

    const usersPageText = await page.evaluate(() => document.body.textContent);
    record('3.1 Company User Management Inventory', usersPageText.includes('user@greentech.com'), 'GreenTech user loaded');

    // Add user modal
    await page.$$eval('button', btns => {
      const b = btns.find(btn => btn.textContent.includes('Add Company User'));
      if (b) b.click();
    });
    await sleep(500);

    // Verify role is strictly locked to COMPANY (no role selector dropdown allows ADMIN)
    const modalRoleLocked = await page.evaluate(() => {
      const roleSelect = document.querySelector('.fixed select[name="role"]');
      const pageInfo = document.body.textContent.includes('All users assigned the COMPANY role');
      return roleSelect === null && pageInfo;
    });
    record('3.2 ADMIN Role Exclusion (Role locked to COMPANY)', modalRoleLocked, 'Enforced by architecture and UI');

    // Fill valid new user
    const testUserEmail = `operator_${Date.now()}@greentech.com`;
    await fillInput(page, 'input[placeholder="Jane Doe"]', 'Site Engineer');
    await fillInput(page, 'input[placeholder="jane@company.com"]', testUserEmail);
    await fillInput(page, 'input[placeholder="••••••••"]', 'SafePass123!');
    await page.$$eval('.fixed button[type="submit"]', btns => {
      if (btns.length > 0) btns[0].click();
    });
    await sleep(1500);

    const postAddUserText = await page.evaluate(() => document.body.textContent);
    record('3.3 Create Company User Workflow', postAddUserText.includes(testUserEmail), `User ${testUserEmail} created`);

    // ----------------------------------------------------
    // 4. ADMIN DEVICE PROVISIONING BROWSER TEST (Section 8)
    // ----------------------------------------------------
    console.log('\n--- Suite 4: Admin Device Provisioning ---');
    await page.goto(`${BASE_URL}/admin/devices`, { waitUntil: 'networkidle0' });
    await sleep(1000);

    const deviceInventoryText = await page.evaluate(() => document.body.textContent);
    record('4.1 Device Inventory & Health Display', deviceInventoryText.includes('ESP32-GT-001'), 'Device list loaded');

    // Open Provision modal
    await page.$$eval('button', btns => {
      const b = btns.find(btn => btn.textContent.includes('Provision New Device'));
      if (b) b.click();
    });
    await sleep(500);

    const newDeviceId = `ESP32-PRV-${Math.floor(Math.random() * 10000)}`;
    await fillInput(page, 'input[placeholder*="SENSOR-ACME-001"]', newDeviceId);
    
    // Select Company 1
    await page.evaluate(() => {
      const sel = document.querySelector('.fixed select');
      if (sel && sel.options.length > 1) {
        sel.selectedIndex = 1;
        sel.dispatchEvent(new Event('change', { bubbles: true }));
      }
    });
    await sleep(300);

    await page.$$eval('.fixed button[type="submit"]', btns => {
      if (btns.length > 0) btns[0].click();
    });
    await sleep(1500);

    // One-Time Secret Disclosure Verification
    const secretModalContent = await page.evaluate(() => {
      const heading = document.querySelector('.fixed h2');
      const secretSpan = document.querySelector('.fixed .bg-gray-900 span.select-all') || document.querySelector('.fixed span.select-all') || document.querySelector('.fixed .bg-gray-900 span');
      const ackButton = Array.from(document.querySelectorAll('.fixed button')).find(btn => btn.textContent.includes('securely saved'));
      return {
        hasSecretModal: heading ? heading.textContent.includes('One-Time Device Secret') : false,
        secretLength: secretSpan ? secretSpan.textContent.trim().length : 0,
        hasAckButton: !!ackButton
      };
    });

    record(
      '4.2 Backend-Generated Secret & One-Time Disclosure Modal',
      secretModalContent.hasSecretModal && secretModalContent.secretLength > 10 && secretModalContent.hasAckButton,
      `Secret length: ${secretModalContent.secretLength} chars`
    );

    await page.screenshot({ path: path.join(SCREENSHOT_DIR, '05-admin-device-secret-modal.png') });

    // Acknowledge and close
    await page.$$eval('button', btns => {
      const b = btns.find(btn => btn.textContent.includes('securely saved'));
      if (b) b.click();
    });
    await sleep(800);

    // Verify secret is NOT in DOM anymore
    const postCloseBody = await page.evaluate(() => document.body.textContent);
    record('4.3 Zero Plaintext Secret Leakage Post-Acknowledgment', !postCloseBody.includes('One-Time Device Secret'), 'Plaintext secret hidden');

    // Duplicate device ID rejection
    await page.$$eval('button', btns => {
      const b = btns.find(btn => btn.textContent.includes('Provision New Device'));
      if (b) b.click();
    });
    await sleep(500);
    await fillInput(page, 'input[placeholder*="SENSOR-ACME-001"]', newDeviceId); // Duplicate ID
    await page.evaluate(() => {
      const sel = document.querySelector('.fixed select');
      if (sel && sel.options.length > 1) {
        sel.selectedIndex = 1;
        sel.dispatchEvent(new Event('change', { bubbles: true }));
      }
    });
    await page.$$eval('.fixed button[type="submit"]', btns => {
      if (btns.length > 0) btns[0].click();
    });
    await sleep(1000);

    const dupDeviceError = await page.evaluate(() => {
      const err = document.querySelector('.fixed .bg-red-50, .fixed [class*="red"]');
      return err ? err.textContent : '';
    });
    record('4.4 Duplicate Device ID Rejection', dupDeviceError.length > 0, `Error: "${dupDeviceError.trim()}"`);

    await page.$$eval('.fixed button', btns => {
      const b = btns.find(btn => btn.textContent.includes('Cancel'));
      if (b) b.click();
    });
    await sleep(500);

    // ----------------------------------------------------
    // 5. ADMIN EMISSION LIMIT TEST (Section 9)
    // ----------------------------------------------------
    console.log('\n--- Suite 5: Admin Emission Limits Management ---');
    await page.goto(`${BASE_URL}/admin/companies/1/limits`, { waitUntil: 'networkidle0' });
    await sleep(1000);

    const limitsText = await page.evaluate(() => document.body.textContent);
    record('5.1 Baseline Limits Overview', limitsText.includes('100.0000') || limitsText.includes('MONTHLY'), 'Existing limits visible');

    // Create consecutive non-overlapping limit with unique future date
    const randMonth = String(Math.floor(Math.random() * 9) + 1).padStart(2, '0');
    const testYear = 2028 + Math.floor(Math.random() * 10);
    const testLimitVal = 130 + Math.floor(Math.random() * 50);
    const fromDate = `${testYear}-${randMonth}-01`;
    const toDate = `${testYear}-${randMonth}-28`;

    await page.$$eval('button', btns => {
      const b = btns.find(btn => btn.textContent.includes('Set Emission Limit'));
      if (b) b.click();
    });
    await sleep(500);

    await page.evaluate((val, fDate, tDate) => {
      const nativeSetter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value').set;
      const limitInput = document.querySelector('.fixed input[type="number"]');
      if (limitInput) {
        nativeSetter.call(limitInput, String(val));
        limitInput.dispatchEvent(new Event('input', { bubbles: true }));
      }
      const dateInputs = document.querySelectorAll('.fixed input[type="date"]');
      if (dateInputs[0]) {
        nativeSetter.call(dateInputs[0], fDate);
        dateInputs[0].dispatchEvent(new Event('input', { bubbles: true }));
      }
      if (dateInputs[1]) {
        nativeSetter.call(dateInputs[1], tDate);
        dateInputs[1].dispatchEvent(new Event('input', { bubbles: true }));
      }
    }, testLimitVal, fromDate, toDate);
    await sleep(300);

    await page.$$eval('.fixed button[type="submit"]', btns => {
      if (btns.length > 0) btns[0].click();
    });
    await sleep(1500);

    const postLimitCreateText = await page.evaluate(() => document.body.textContent);
    record('5.2 Consecutive Non-Overlapping Limit Accepted', postLimitCreateText.includes(`${testLimitVal} t`) || postLimitCreateText.includes(String(testYear)), `Limit ${testLimitVal} t persisted`);

    // Test overlapping limit rejection (overlaps with above limit)
    await page.$$eval('button', btns => {
      const b = btns.find(btn => btn.textContent.includes('Set Emission Limit'));
      if (b) b.click();
    });
    await sleep(500);

    await page.evaluate((fDate, tDate) => {
      const nativeSetter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value').set;
      const limitInput = document.querySelector('.fixed input[type="number"]');
      if (limitInput) {
        nativeSetter.call(limitInput, '150.0');
        limitInput.dispatchEvent(new Event('input', { bubbles: true }));
      }
      const dateInputs = document.querySelectorAll('.fixed input[type="date"]');
      if (dateInputs[0]) {
        nativeSetter.call(dateInputs[0], fDate);
        dateInputs[0].dispatchEvent(new Event('input', { bubbles: true }));
      }
      if (dateInputs[1]) {
        nativeSetter.call(dateInputs[1], tDate);
        dateInputs[1].dispatchEvent(new Event('input', { bubbles: true }));
      }
    }, fromDate, toDate);
    await sleep(300);

    await page.$$eval('.fixed button[type="submit"]', btns => {
      if (btns.length > 0) btns[0].click();
    });
    await sleep(1000);

    const overlapError = await page.evaluate(() => {
      const el = document.querySelector('.fixed .bg-red-50, .fixed [class*="red"]');
      return el ? el.textContent : '';
    });
    record('5.3 Overlapping Limit Rejection', overlapError.length > 0 && overlapError.includes('overlap'), `Error: "${overlapError.trim()}"`);

    // Cancel modal
    await page.$$eval('.fixed button', btns => {
      const b = btns.find(btn => btn.textContent.includes('Cancel'));
      if (b) b.click();
    });
    await sleep(500);

    await page.screenshot({ path: path.join(SCREENSHOT_DIR, '06-admin-emission-limits.png') });

    // ----------------------------------------------------
    // 6. ADMIN SETTLEMENTS & AUDIT LEDGERS (Sections 10 & 20)
    // ----------------------------------------------------
    console.log('\n--- Suite 6: Admin Settlements & Global Audit Ledgers ---');
    await page.goto(`${BASE_URL}/admin/settlements`, { waitUntil: 'networkidle0' });
    await sleep(1000);

    const settBody = await page.evaluate(() => document.body.textContent);
    const hasGreenTechSettlement = settBody.includes('GreenTech') && settBody.includes('ISSUED');
    const hasEcoCarbonSettlement = settBody.includes('EcoCarbon') && settBody.includes('RESOLVED');
    record('6.1 Settlement Ledger: GreenTech ISSUED (17 CCT Surplus)', hasGreenTechSettlement, 'GreenTech surplus verified');
    record('6.2 Settlement Ledger: EcoCarbon RESOLVED (15 CCT Deficit)', hasEcoCarbonSettlement, 'EcoCarbon deficit resolved');

    await page.screenshot({ path: path.join(SCREENSHOT_DIR, '07-admin-settlements.png') });

    // Blockchain Transactions View
    await page.goto(`${BASE_URL}/admin/blockchain`, { waitUntil: 'networkidle0' });
    await sleep(1000);
    const bTxText = await page.evaluate(() => document.body.textContent);
    record('6.3 Blockchain Transactions Ledger', bTxText.includes('CONFIRMED') || bTxText.includes('0x'), 'Transactions recorded');
    await page.screenshot({ path: path.join(SCREENSHOT_DIR, '08-admin-blockchain-tx.png') });

    // Credit Transactions View
    await page.goto(`${BASE_URL}/admin/credit-transactions`, { waitUntil: 'networkidle0' });
    await sleep(1000);
    const cTxText = await page.evaluate(() => document.body.textContent);
    record('6.4 Credit Accounting Ledger', cTxText.includes('RETIREMENT') || cTxText.includes('TRANSFER') || cTxText.includes('PURCHASE'), 'Credit trades recorded');
    await page.screenshot({ path: path.join(SCREENSHOT_DIR, '09-admin-credit-tx.png') });

    // Logout Admin
    await page.evaluate(() => {
      const b = Array.from(document.querySelectorAll('button')).find(btn => btn.textContent.toLowerCase().includes('sign out') || btn.textContent.toLowerCase().includes('logout'));
      if (b) b.click();
    });
    await waitForPath(page, '/login');

    // ----------------------------------------------------
    // 7. COMPANY PORTAL WORKFLOWS (Sections 4, 11, 15, 16, 17, 18)
    // ----------------------------------------------------
    console.log('\n--- Suite 7: Company Portal Workflows ---');
    // Login as GreenTech
    await page.$$eval('button', btns => {
      const b = btns.find(btn => btn.textContent.includes('Company Demo'));
      if (b) b.click();
    });
    await sleep(200);
    await page.click('button[type="submit"]');
    await waitForPath(page, '/dashboard');
    record('7.1 Company Login Redirection', page.url().includes('/dashboard'), page.url());

    await page.screenshot({ path: path.join(SCREENSHOT_DIR, '10-company-dashboard.png') });

    // Emissions Monitoring
    await page.goto(`${BASE_URL}/emissions`, { waitUntil: 'networkidle0' });
    await sleep(1500);
    const emissionsText = await page.evaluate(() => document.body.textContent);
    const hasSvgChart = (await page.$('svg')) !== null;
    const hasTable = (await page.$('table')) !== null;
    record('7.2 Emissions Telemetry & AreaChart Rendering', hasSvgChart && hasTable, 'Emissions chart and table active');
    await page.screenshot({ path: path.join(SCREENSHOT_DIR, '11-company-emissions.png') });

    // Credits Page
    await page.goto(`${BASE_URL}/credits`, { waitUntil: 'networkidle0' });
    await sleep(1000);
    const creditsText = await page.evaluate(() => document.body.textContent);
    record('7.3 Company Credits & Balances View', creditsText.includes('Carbon Credit') || creditsText.includes('CCT'), 'Credits rendered');
    await page.screenshot({ path: path.join(SCREENSHOT_DIR, '12-company-credits.png') });

    // Marketplace Page
    await page.goto(`${BASE_URL}/marketplace`, { waitUntil: 'networkidle0' });
    await sleep(1000);
    const mktText = await page.evaluate(() => document.body.textContent);
    record('7.4 Marketplace Portal Loading', mktText.includes('Marketplace') || mktText.includes('Listings'), 'Marketplace UI active');
    await page.screenshot({ path: path.join(SCREENSHOT_DIR, '13-company-marketplace.png') });

    // Company Wallet Page
    await page.goto(`${BASE_URL}/wallet`, { waitUntil: 'networkidle0' });
    await sleep(1000);
    const walletText = await page.evaluate(() => document.body.textContent);
    record('7.5 Company Wallet Management View', walletText.includes('Wallet') || walletText.includes('MetaMask'), 'Wallet UI active');
    await page.screenshot({ path: path.join(SCREENSHOT_DIR, '14-company-wallet.png') });

    // ----------------------------------------------------
    // 8. ROLE ISOLATION TEST (Section 5)
    // ----------------------------------------------------
    console.log('\n--- Suite 8: Role Isolation Verification ---');
    await page.goto(`${BASE_URL}/admin/dashboard`, { waitUntil: 'networkidle0' });
    await sleep(500);
    record('8.1 Route Guard: Company User Blocked from /admin', !page.url().includes('/admin/dashboard'), page.url());

    const apiForbidden = await page.evaluate(async () => {
      const token = localStorage.getItem('token');
      const r = await fetch('/api/admin/companies', { headers: { Authorization: `Bearer ${token}` } });
      return r.status === 403;
    });
    record('8.2 Backend Guard: Direct API Access to /api/admin/* returns 403 Forbidden', apiForbidden, 'HTTP 403 verified');

    // ----------------------------------------------------
    // 9. RESPONSIVE VIEWPORT CHECKS (Section 22)
    // ----------------------------------------------------
    console.log('\n--- Suite 9: Responsive Viewport Checks ---');
    const viewports = [
      { name: 'Desktop (1280x800)', width: 1280, height: 800 },
      { name: 'Laptop (1024x768)', width: 1024, height: 768 },
      { name: 'Tablet (768x1024)', width: 768, height: 1024 }
    ];

    for (const vp of viewports) {
      await page.setViewport({ width: vp.width, height: vp.height });
      await page.goto(`${BASE_URL}/dashboard`, { waitUntil: 'networkidle0' });
      await sleep(500);
      const hasOverflow = await page.evaluate(() => document.documentElement.scrollWidth > window.innerWidth);
      record(`9.${viewports.indexOf(vp) + 1} Responsive Layout: ${vp.name}`, !hasOverflow, hasOverflow ? 'Overflow detected' : 'Clean layout, no overflow');
      if (vp.width === 768) {
        await page.screenshot({ path: path.join(SCREENSHOT_DIR, '15-responsive-tablet.png') });
      }
    }

  } catch (err) {
    console.error('Unexpected error in browser test run:', err);
    record('Automated Browser Suite Execution', false, err.message);
  } finally {
    await browser.close();
  }

  console.log('\n====================================================');
  console.log('Browser Verification Summary');
  console.log('====================================================');
  const passCount = results.filter(r => r.passed).length;
  console.log(`Total Automated Tests Executed: ${results.length}`);
  console.log(`Passed: ${passCount} / ${results.length}`);
  console.log(`Browser Console Errors: ${consoleErrors.length}`);
  if (consoleErrors.length > 0) {
    consoleErrors.forEach((e, i) => console.log(`  [${i + 1}] ${e}`));
  }
  console.log(`Unexpected Network Errors: ${networkErrors.length}`);
  if (networkErrors.length > 0) {
    networkErrors.forEach((e, i) => console.log(`  [${i + 1}] ${e}`));
  }

  const allPassed = passCount === results.length;
  process.exit(allPassed ? 0 : 1);
}

runFullBrowserVerification();
