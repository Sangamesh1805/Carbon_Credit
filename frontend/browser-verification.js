import puppeteer from "puppeteer-core";

const CHROME_PATH =
  "C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe";
const BASE_URL = "http://localhost:5173";

const results = [];
function record(testName, passed, details = "") {
  results.push({ testName, passed, details });
  console.log(
    `${passed ? "✅ [PASS]" : "❌ [FAIL]"} ${testName} ${details ? "(" + details + ")" : ""}`,
  );
}

async function sleep(ms) {
  return new Promise((resolve) => setTimeout(resolve, ms));
}

async function fillInput(page, selector, text) {
  const input = await page.$(selector);
  if (!input) throw new Error(`Input not found: ${selector}`);
  await input.click({ clickCount: 3 });
  await page.keyboard.press("Backspace");
  await input.type(text);
}

async function waitForPath(page, expectedPath, timeout = 7000) {
  await page.waitForFunction(
    (expected) => window.location.pathname.startsWith(expected),
    { timeout },
    expectedPath,
  );
}

async function runBrowserVerification() {
  console.log("====================================================");
  console.log("Starting Comprehensive Browser End-to-End Verification");
  console.log(`Browser Executable: ${CHROME_PATH}`);
  console.log(`Frontend URL:       ${BASE_URL}`);
  console.log("====================================================\n");

  const browser = await puppeteer.launch({
    executablePath: CHROME_PATH,
    headless: true,
    args: [
      "--no-sandbox",
      "--disable-setuid-sandbox",
      "--window-size=1280,800",
    ],
  });

  const page = await browser.newPage();
  await page.setViewport({ width: 1280, height: 800 });

  const consoleErrors = [];
  const networkErrors = [];

  page.on("console", (msg) => {
    if (
      msg.type() === "error" &&
      !msg.text().includes("401 (Unauthorized)") &&
      !msg.text().includes("403 (Forbidden)")
    ) {
      consoleErrors.push(msg.text());
    }
  });

  page.on("response", (res) => {
    const url = res.url();
    // Exclude deliberate negative tests (e.g. invalid password 401, or deliberate 403 test)
    if (
      res.status() >= 400 &&
      !url.includes("/api/auth/login") &&
      !url.includes("/unauthorized-test") &&
      !(res.status() === 403 && url.includes("/api/admin/companies"))
    ) {
      networkErrors.push(`${res.status()} ${url}`);
    }
  });

  try {
    // ----------------------------------------------------
    // 1. ADMIN LOGIN & AUTHENTICATION TESTS (Section 3)
    // ----------------------------------------------------
    console.log("--- Test Suite 1: Admin Authentication & Route Guards ---");
    await page.goto(`${BASE_URL}/login`, { waitUntil: "networkidle0" });
    const hasLoginCard = (await page.$("form")) !== null;
    record("1.1 Login Page Rendering", hasLoginCard, "Form rendered");

    // Test Invalid Login
    await fillInput(page, 'input[type="email"]', "admin@platform.com");
    await fillInput(page, 'input[type="password"]', "WrongPassword123!");
    await page.click('button[type="submit"]');
    await sleep(1000);

    const errorAlert = await page.evaluate(() => {
      const candidates = Array.from(
        document.querySelectorAll('[role="alert"], [class*="red"]'),
      );
      return (
        candidates
          .map((element) => element.textContent.trim())
          .find((text) => text) || null
      );
    });
    record(
      "1.2 Invalid Credentials Handling",
      !!errorAlert && errorAlert.includes("Invalid"),
      `Alert: "${errorAlert}"`,
    );

    // Test Valid Admin Login via Quick Button
    await page.$$eval("button", (buttons) => {
      const button = buttons.find((candidate) =>
        candidate.textContent.includes("Admin Demo"),
      );
      if (!button) throw new Error("Admin Demo button not found");
      button.click();
    });
    await sleep(300);
    await page.click('button[type="submit"]');

    await waitForPath(page, "/admin/dashboard");
    const adminUrl = page.url();
    record(
      "1.3 Admin Login Redirection",
      adminUrl.includes("/admin/dashboard"),
      `Current URL: ${adminUrl}`,
    );

    // Verify Admin Navigation scope
    await page.waitForFunction(
      () => document.querySelectorAll('nav a[href^="/admin/"]').length >= 3,
      { timeout: 7000 },
    );
    const adminLinks = await page.$$eval("nav a", (links) =>
      links.map((link) => link.getAttribute("href")),
    );
    const hasAdminLinks = [
      "/admin/companies",
      "/admin/settlements",
      "/admin/devices",
    ].every((path) => adminLinks.includes(path));
    const noCompanyNav = !adminLinks.some((path) =>
      ["/marketplace", "/emissions", "/credits"].includes(path),
    );
    record(
      "1.4 Admin Navigation Scoped & Company Nav Hidden",
      hasAdminLinks && noCompanyNav,
      "Admin navigation verified",
    );

    // Verify Admin Dashboard Cards
    await sleep(1000);
    const cardCount = await page.evaluate(
      () => document.querySelectorAll(".grid > div").length,
    );
    record(
      "1.5 Admin Dashboard Metrics Rendering",
      cardCount >= 4,
      `Found ${cardCount} dashboard metric cards`,
    );

    // Refresh Persistence Check
    await page.reload({ waitUntil: "networkidle0" });
    const postRefreshUrl = page.url();
    record(
      "1.6 Admin Session Persistence on Reload",
      postRefreshUrl.includes("/admin/dashboard"),
      `URL after reload: ${postRefreshUrl}`,
    );

    // Logout Workflow
    await page.evaluate(() => {
      const btns = Array.from(document.querySelectorAll("button"));
      const b = btns.find(
        (btn) =>
          btn.textContent.toLowerCase().includes("sign out") ||
          btn.textContent.toLowerCase().includes("logout"),
      );
      if (b) b.click();
    });
    await waitForPath(page, "/login");
    record(
      "1.7 Admin Logout Workflow",
      page.url().includes("/login"),
      "Redirected to login",
    );

    // Protected Route Guard when logged out
    await page.goto(`${BASE_URL}/admin/dashboard`, {
      waitUntil: "networkidle0",
    });
    await waitForPath(page, "/login");
    record(
      "1.8 Protected Route Guard (Unauthenticated)",
      page.url().includes("/login"),
      "Redirected to /login",
    );

    // ----------------------------------------------------
    // 2. COMPANY LOGIN & ROLE ISOLATION (Sections 4 & 5)
    // ----------------------------------------------------
    console.log(
      "\n--- Test Suite 2: Company Authentication & Role Isolation ---",
    );
    await page.goto(`${BASE_URL}/login`, { waitUntil: "networkidle0" });
    await page.$$eval("button", (buttons) => {
      const button = buttons.find((candidate) =>
        candidate.textContent.includes("Company Demo"),
      );
      if (!button) throw new Error("Company Demo button not found");
      button.click();
    });
    await sleep(300);
    await page.click('button[type="submit"]');

    await waitForPath(page, "/dashboard");
    const companyUrl = page.url();
    record(
      "2.1 Company Login Redirection",
      companyUrl.includes("/dashboard"),
      `Current URL: ${companyUrl}`,
    );

    const compNavText = await page.evaluate(
      () => document.querySelector("nav")?.textContent || "",
    );
    const hasCompNav =
      compNavText.includes("Emissions") &&
      compNavText.includes("Settlements") &&
      compNavText.includes("Credits");
    const noAdminNav =
      !compNavText.includes("All Companies") &&
      !compNavText.includes("Device Fleet");
    record(
      "2.2 Company Navigation Bar Scope",
      hasCompNav && noAdminNav,
      "Company-specific navigation bar verified",
    );

    // Company Dashboard Content Check
    await sleep(1000);
    const compBodyText = await page.evaluate(() => document.body.textContent);
    const hasAllowance =
      compBodyText.includes("Allowance") ||
      compBodyText.includes("Emission") ||
      compBodyText.includes("GreenTech");
    record(
      "2.3 Company Dashboard Operational Overview",
      hasAllowance,
      "Company metrics and allowance loaded",
    );

    // Role Isolation Test (Frontend Route Guard): Company user attempting /admin access
    await page.goto(`${BASE_URL}/admin/dashboard`, {
      waitUntil: "networkidle0",
    });
    await sleep(500);
    const blockedAdminUrl = page.url();
    record(
      "2.4 Role Isolation: Route Guard Blocks /admin Access",
      !blockedAdminUrl.includes("/admin/dashboard"),
      `Redirected to: ${blockedAdminUrl}`,
    );

    await page.goto(`${BASE_URL}/admin/companies`, {
      waitUntil: "networkidle0",
    });
    await sleep(500);
    const blockedCompUrl = page.url();
    record(
      "2.5 Role Isolation: Route Guard Blocks /admin/companies Access",
      !blockedCompUrl.includes("/admin/companies"),
      `Redirected to: ${blockedCompUrl}`,
    );

    // Backend Role Isolation Test (Direct API request with Company JWT)
    const apiIsolationPassed = await page.evaluate(async () => {
      const token = localStorage.getItem("token");
      try {
        const res = await fetch("/api/admin/companies", {
          headers: { Authorization: `Bearer ${token}` },
        });
        return res.status === 403;
      } catch {
        return false;
      }
    });
    record(
      "2.6 Backend Role Isolation (API 403 Forbidden)",
      apiIsolationPassed,
      "Company token calling /api/admin/companies returned 403",
    );

    // ----------------------------------------------------
    // 3. COMPANY EMISSION MONITORING (Section 11)
    // ----------------------------------------------------
    console.log("\n--- Test Suite 3: Company Emission Monitoring ---");
    await page.goto(`${BASE_URL}/emissions`, { waitUntil: "networkidle0" });
    await sleep(1500);

    const emissionsText = await page.evaluate(() => document.body.textContent);
    const hasEmissionsData =
      emissionsText.includes("CO2") ||
      emissionsText.includes("Readings") ||
      emissionsText.includes("Status");
    const hasTable = (await page.$("table")) !== null;
    record(
      "3.1 Emissions Telemetry & Table Rendering",
      hasEmissionsData && hasTable,
      "Table and telemetry loaded",
    );

    const hasSvgChart = (await page.$("svg")) !== null;
    record(
      "3.2 Emissions Time-Series Chart Rendering",
      hasSvgChart,
      "SVG AreaChart rendered",
    );

    // ----------------------------------------------------
    // 4. COMPANY CREDITS & MARKETPLACE (Sections 15, 16, 17, 18)
    // ----------------------------------------------------
    console.log("\n--- Test Suite 4: Company Credits & Marketplace UI ---");
    await page.goto(`${BASE_URL}/credits`, { waitUntil: "networkidle0" });
    await sleep(1000);
    const creditsText = await page.evaluate(() => document.body.textContent);
    record(
      "4.1 Credits Page Loading",
      creditsText.includes("Carbon Credit") || creditsText.includes("CCT"),
      "Credits overview rendered",
    );

    await page.goto(`${BASE_URL}/marketplace`, { waitUntil: "networkidle0" });
    await sleep(1000);
    const mktText = await page.evaluate(() => document.body.textContent);
    record(
      "4.2 Marketplace Page Loading",
      mktText.includes("Marketplace") || mktText.includes("Listings"),
      "Marketplace UI rendered",
    );

    await page.goto(`${BASE_URL}/wallet`, { waitUntil: "networkidle0" });
    await sleep(1000);
    const walletText = await page.evaluate(() => document.body.textContent);
    record(
      "4.3 Wallet Verification UI Loading",
      walletText.includes("Wallet") || walletText.includes("MetaMask"),
      "Wallet management UI rendered",
    );

    // Logout Company user
    await page.evaluate(() => {
      const btns = Array.from(document.querySelectorAll("button"));
      const b = btns.find(
        (btn) =>
          btn.textContent.toLowerCase().includes("sign out") ||
          btn.textContent.toLowerCase().includes("logout"),
      );
      if (b) b.click();
    });
    await waitForPath(page, "/login");

    // ----------------------------------------------------
    // 5. ADMIN MANAGEMENT WORKFLOWS (Sections 6, 7, 8, 9, 10)
    // ----------------------------------------------------
    console.log("\n--- Test Suite 5: Admin Management Workflows ---");
    await page.goto(`${BASE_URL}/login`, { waitUntil: "networkidle0" });
    await page.$$eval("button", (buttons) => {
      const button = buttons.find((candidate) =>
        candidate.textContent.includes("Admin Demo"),
      );
      if (!button) throw new Error("Admin Demo button not found");
      button.click();
    });
    await sleep(300);
    await page.click('button[type="submit"]');
    await waitForPath(page, "/admin/dashboard");

    // 5.1 Admin Companies Inventory & Search
    await page.goto(`${BASE_URL}/admin/companies`, {
      waitUntil: "networkidle0",
    });
    await sleep(1000);
    const companiesText = await page.evaluate(() => document.body.textContent);
    const hasGreenTech = companiesText.includes("GreenTech Industries");
    const hasEcoCarbon = companiesText.includes("EcoCarbon Corp");
    record(
      "5.1 Admin Companies Inventory",
      hasGreenTech && hasEcoCarbon,
      "GreenTech and EcoCarbon loaded",
    );

    // Search filter test
    const searchInput = await page.$(
      'input[placeholder*="Search"], input[type="text"]',
    );
    if (searchInput) {
      await searchInput.type("GreenTech");
      await sleep(500);
      const filteredText = await page.evaluate(() => document.body.textContent);
      record(
        "5.2 Admin Companies Search Filter",
        filteredText.includes("GreenTech Industries"),
        "Filter matched correctly",
      );
    }

    // 5.3 Admin IoT Devices view
    await page.goto(`${BASE_URL}/admin/devices`, { waitUntil: "networkidle0" });
    await sleep(1000);
    const devicesText = await page.evaluate(() => document.body.textContent);
    const hasDev1 = devicesText.includes("ESP32-GT-001");
    const hasDev2 = devicesText.includes("ESP32-EC-001");
    record(
      "5.3 Admin IoT Device Fleet Overview",
      hasDev1 && hasDev2,
      "Device inventory with health displayed",
    );

    // 5.4 Admin Emission Limits view
    await page.goto(`${BASE_URL}/admin/companies/1/limits`, {
      waitUntil: "networkidle0",
    });
    await sleep(1000);
    const limitsText = await page.evaluate(() => document.body.textContent);
    record(
      "5.4 Admin Emission Limits Management",
      limitsText.includes("100") || limitsText.includes("MONTHLY"),
      "Baseline limits displayed",
    );

    // 5.5 Admin Settlements Console
    await page.goto(`${BASE_URL}/admin/settlements`, {
      waitUntil: "networkidle0",
    });
    await sleep(1000);
    const settText = await page.evaluate(() => document.body.textContent);
    record(
      "5.5 Admin Settlements Management Console",
      settText.includes("Settlement") || settText.includes("Trigger"),
      "Settlement console rendered",
    );

    // ----------------------------------------------------
    // 6. RESPONSIVE VIEWPORT CHECKS (Section 22)
    // ----------------------------------------------------
    console.log("\n--- Test Suite 6: Responsive Viewport Checks ---");
    const viewports = [
      { name: "Desktop (1280x800)", width: 1280, height: 800 },
      { name: "Laptop (1024x768)", width: 1024, height: 768 },
      { name: "Tablet (768x1024)", width: 768, height: 1024 },
    ];

    for (const vp of viewports) {
      await page.setViewport({ width: vp.width, height: vp.height });
      await page.goto(`${BASE_URL}/admin/dashboard`, {
        waitUntil: "networkidle0",
      });
      const hasHorizontalScroll = await page.evaluate(
        () => document.documentElement.scrollWidth > window.innerWidth,
      );
      record(
        `6.${viewports.indexOf(vp) + 1} Responsive Layout: ${vp.name}`,
        !hasHorizontalScroll,
        hasHorizontalScroll
          ? "Has horizontal overflow"
          : "Clean layout, no overflow",
      );
    }
  } catch (err) {
    console.error("Test run encountered an unexpected exception:", err);
    record("Browser Test Suite Execution", false, err.message);
  } finally {
    await browser.close();
  }

  // ----------------------------------------------------
  // CONSOLE AND NETWORK AUDIT (Sections 21 & 23)
  // ----------------------------------------------------
  console.log("\n====================================================");
  console.log("Browser Audit Results Summary");
  console.log("====================================================");
  const passCount = results.filter((r) => r.passed).length;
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

runBrowserVerification();
