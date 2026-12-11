# Carbon Credit Trading Platform

> Blockchain-enabled IoT carbon-emission monitoring and carbon-credit trading prototype.

A final-year engineering project that integrates IoT sensor data, a Spring Boot backend, blockchain-based carbon credit tokens (ERC-20), and a React frontend to create a prototype carbon emission monitoring and trading platform.

---

## Architecture Overview

```
MQ-135 (Gas/Air-Quality Sensor)
   ↓ analog
ESP32 (Microcontroller)
   ↓ HTTP REST
Spring Boot (Backend API)
   ↓ JDBC                ↓ Web3j
MySQL (Off-chain)    Blockchain (Hardhat)
                         ↑ ethers.js + MetaMask
                     React (Frontend)
```

### Component Responsibilities

| Component                 | Responsibility                                                             |
| ------------------------- | -------------------------------------------------------------------------- |
| **MQ-135**                | Prototype/calibrated CO₂-related air-quality measurement                   |
| **ESP32**                 | Sensor reading, NTP timestamping, validation, buffering, HTTP transmission |
| **Spring Boot**           | Trusted business logic, emission calculations, settlement, marketplace     |
| **MySQL**                 | Off-chain application data (users, companies, emissions, settlements)      |
| **CarbonCreditToken.sol** | ERC-20 token — CCT ownership, minting, transfer, retirement                |
| **CarbonMarketplace.sol** | Escrow-based marketplace for CCT trading                                   |
| **React**                 | User interface — dashboards, emissions, marketplace, wallet                |
| **MetaMask**              | Company wallet signing for blockchain transactions                         |

> **Note:** MQ-135 is a general-purpose gas/air-quality sensor. This project is a prototype and does NOT provide regulatory-grade CO₂ measurement.

---

## Technology Stack

### Backend

- Java 21, Spring Boot 3.2, Spring Security, JWT (jjwt), BCrypt
- Spring Data JPA, Hibernate, MySQL (canonical runtime database; H2 for test profile only)
- Web3j (blockchain interaction)
- Maven 3.8+

### Frontend

- React 19, Vite, Tailwind CSS v4
- Node.js LTS (v20.x or v22.x)
- React Router, Axios, ethers.js, Recharts

### Blockchain

- Solidity 0.8.24, Hardhat, OpenZeppelin Contracts v5
- ERC-20 (CarbonCreditToken), CarbonMarketplace

### IoT

- ESP32, MQ-135 sensor
- Wi-Fi, HTTP REST, NTP

---

## Repository Structure

```
carbon-credit-platform/
│
├── backend/                  # Spring Boot API
│   ├── pom.xml
│   └── src/
│       └── main/java/com/carboncredit/
│           ├── config/       # Web, CORS configuration
│           ├── controller/   # REST controllers
│           ├── dto/          # Data Transfer Objects
│           ├── entity/       # JPA entities
│           ├── repository/   # Spring Data repositories
│           ├── service/      # Business logic
│           ├── security/     # JWT, Spring Security
│           ├── exception/    # Error handling
│           ├── blockchain/   # Web3j integration
│           └── scheduler/    # Scheduled tasks
│
├── frontend/                 # React + Vite
│   ├── package.json
│   ├── vite.config.js
│   └── src/
│       ├── api/              # Axios client
│       ├── components/       # Shared components
│       └── pages/            # Route pages
│
├── blockchain/               # Hardhat + Solidity
│   ├── package.json
│   ├── hardhat.config.js
│   ├── contracts/            # Solidity smart contracts
│   ├── scripts/              # Deployment scripts
│   └── test/                 # Contract tests
│
├── iot/                      # IoT module
│   ├── esp32/                # ESP32 firmware
│   └── simulator/            # Software simulator
│
├── docs/                     # Documentation
├── .env.example              # Environment template
├── .gitignore
└── README.md
```

---

## Current Implementation Status

### ✅ Phase 1: Foundation (Completed)

- [x] Repository structure
- [x] Backend: Spring Boot application skeleton with package structure
- [x] Frontend: React + Vite with Tailwind CSS, React Router, placeholder pages
- [x] Blockchain: Hardhat project with placeholder Solidity contracts
- [x] IoT: Module structure and documentation
- [x] Environment templates
- [x] README, .gitignore

### ✅ Phase 2: Backend Database + JPA Entities (Completed)

- [x] Local MySQL runtime database configuration (`carbon_credit`)
- [x] 10 finalized JPA entities with JPA constraints and indexes
- [x] 10 Spring Data JPA repositories with query methods
- [x] 10 domain enums
- [x] BigDecimal precision for emissions and prices, integer-compatible whole CCT quantities
- [x] UTC timestamp handling across all temporal fields
- [x] Spring Boot persistence and constraint integration tests (all passing)
- [x] Successful backend startup against local MySQL

### ✅ Phase 3: Authentication & Security (Completed)

- [x] JWT-based stateless authentication with BCrypt password hashing
- [x] Role-based access control (ADMIN, COMPANY_USER)
- [x] Current user service & company isolation

### ✅ Phase 4: IoT Core & Ingestion (Completed)

- [x] HMAC-SHA256 device authentication with clock-skew and nonce validation
- [x] Ingestion pipeline with validation rules & anomaly detection
- [x] Emission calculation (CO2 ppm -> kg -> tonnes)

### ✅ Phase 5: Monthly Emission Settlement Engine (Completed)

- [x] Deterministic monthly settlement engine (NORMAL and DEMO modes)
- [x] Limit checking, surplus (floor) and deficit (ceiling) credit rounding
- [x] Idempotent settlement records with database constraints

### ✅ Phase 6: Smart Contracts (Hardhat Local) (Completed)

- [x] CarbonCreditToken (CCT) ERC-20 with 0 decimals, AccessControl (MINTER_ROLE)
- [x] On-chain duplicate mint protection via `processedSettlements[bytes32]`
- [x] CarbonMarketplace with escrow, partial purchases, cancellations, and expirations
- [x] 64 Hardhat unit & edge-case tests passing

### ✅ Phase 7: Spring Boot Web3j Integration + Transaction Tracking (Completed)

- [x] Web3j RPC integration with Hardhat Local (Chain ID 31337)
- [x] Secure platform issuer wallet configuration (`PLATFORM_PRIVATE_KEY` never stored in DB or logged)
- [x] Deterministic `settlementId` to `bytes32` encoding (`keccak256("settlement:" + id)`)
- [x] CCT contract interaction (`balanceOf`, `decimals`, `totalSupply`, `mint`, `hasRole`, `processedSettlements`)
- [x] BlockchainTransaction lifecycle (`PENDING` -> `CONFIRMED` / `FAILED`) with 1-confirmation prototype rule
- [x] Zero blind retries policy with background restart recovery (`BlockchainTransactionRecoveryService`)
- [x] Surplus settlement minting integration with verified company wallet check
- [x] 142 backend tests passing + live Hardhat integration tests verified

### ✅ Phase 8: Company Wallet Verification + MetaMask Foundation (Completed)

- [x] Hybrid wallet architecture: Backend platform issuer wallet (minting) + Client-side non-custodial company wallets (MetaMask)
- [x] Backend wallet verification challenge endpoint (`POST /api/company/wallet/challenge`) with cryptographically random, single-use 5-minute nonces
- [x] Deterministic signed-message format and EIP-191 personal message signature verification (`POST /api/company/wallet/verify`) via Web3j
- [x] Canonical company wallet address persistence (`Company.walletAddress`) and duplicate wallet conflict prevention
- [x] Safe company profile and wallet retrieval API (`GET /api/company/wallet`, `GET /api/company/profile`) with zero secret leakage
- [x] Reusable frontend `WalletContext` with comprehensive connection and verification state machines
- [x] Chain ID validation (Hardhat Local 31337, Sepolia 11155111) and 1-click network switching
- [x] Account mismatch detection (`ACCOUNT_MISMATCH`) between active MetaMask account and backend verified company wallet
- [x] Rich, gasless wallet verification UI in `Wallet.jsx` with step-by-step progress and cancellation handling
- [x] Company wallet status badge integrated into `CompanyDashboard.jsx`
- [x] 162 backend tests passing + 7 frontend tests passing + 64 Hardhat tests passing

---

## Prerequisites

- **Java 21+** (JDK 21) and **Maven 3.8+**
- **Node.js LTS** (v20.x or v22.x LTS) and **npm 9+**
- **MySQL 8.0+ / 9.0+** (running on localhost:3306 with `carbon_credit` database)
- **MetaMask** browser extension (for blockchain interaction)

---

## Getting Started

### Backend

```bash
cd backend
# Ensure backend/.env is configured from .env.example
mvn spring-boot:run
# Runs on http://localhost:8080 against local MySQL database (carbon_credit)
# Run tests: mvn test
```

### Frontend

```bash
cd frontend
npm install
npm run dev
# Runs on http://localhost:5173
```

### Blockchain

```bash
cd blockchain
npm install
npx hardhat compile
npx hardhat node          # Start local blockchain
npx hardhat test          # Run contract tests
```

### Health Check

```bash
curl http://localhost:8080/api/health
# → {"status":"UP","service":"carbon-credit-platform"}
```

### Reset and Seed the Development Demo

With the existing Hardhat node and Spring Boot application running, execute this from `blockchain/`:

```bash
npm run demo:seed
# Equivalent explicit reset alias:
npm run demo:reset
# After a fresh Hardhat deployment, deploy and seed in one step:
npm run deploy:local:demo
```

This development-only workflow deploys the local contracts, ensures the GreenTech wallet (`0xf93FfCde4E2665EA942884576CbfDf69E93c5762`) has exactly 1000 test ETH, clears stale demo accounting rows, creates the GreenTech surplus settlement, mints 17 CCT on the currently configured CCT contract, verifies the successful receipt and on-chain balance, and then records the confirmed issuance in MySQL. The ETH initialization is idempotent and uses the funded Hardhat Account #0 signer; run `npm run fund:greentech` directly to repeat it. It is DEVELOPMENT/LOCAL-HARDHAT ONLY and never runs against production, mainnet, or a testnet.

The workflow does not reset the blockchain. Run it only against a clean current Hardhat deployment, or rerun it idempotently before any token lifecycle actions. After transfers, marketplace listings/purchases, or retirement, start a fresh Hardhat node and redeploy the local contracts using the normal development procedure before running `npm run demo:reset` again; deleting MySQL rows cannot reverse on-chain token movements. The blockchain remains the source of truth.

### Demo Accounts and Browser Verification

The seeded development accounts are:

| Role    | Email                | Password       |
| ------- | -------------------- | -------------- |
| Admin   | `admin@platform.com` | `Admin123!`    |
| Company | `user@greentech.com` | `Password123!` |

With MySQL, Hardhat, Spring Boot, and Vite running, execute the browser checks with:

```bash
cd frontend
node browser-verification.js
```

The browser verification uses the installed Chrome browser and covers authentication, role isolation, core company/admin pages, settlement views, API error handling, and desktop/tablet responsive layouts. MetaMask signing flows require a locally configured MetaMask wallet and are not automated by this headless check.

---

## Environment Configuration

Copy `.env.example` to `.env` and configure:

| Variable                       | Description                                                                |
| ------------------------------ | -------------------------------------------------------------------------- |
| `DATABASE_URL`                 | MySQL JDBC URL                                                             |
| `DATABASE_USERNAME`            | MySQL username                                                             |
| `DATABASE_PASSWORD`            | MySQL password                                                             |
| `JWT_SECRET`                   | JWT signing key (min 256 bits)                                             |
| `BLOCKCHAIN_RPC_URL`           | Hardhat/blockchain RPC endpoint                                            |
| `BLOCKCHAIN_CHAIN_ID`          | Network chain ID (31337 for Hardhat)                                       |
| `CCT_CONTRACT_ADDRESS`         | Deployed CarbonCreditToken address                                         |
| `MARKETPLACE_CONTRACT_ADDRESS` | Deployed CarbonMarketplace address                                         |
| `PLATFORM_PRIVATE_KEY`         | Platform wallet private key                                                |
| `FRONTEND_API_URL`             | Backend API URL for frontend                                               |
| `VITE_BLOCKCHAIN_CHAIN_ID`     | Frontend expected chain ID (31337 for Hardhat Local, 11155111 for Sepolia) |
| `VITE_CCT_CONTRACT_ADDRESS`    | Deployed CarbonCreditToken address for frontend                            |
| `SETTLEMENT_MODE`              | `manual` or `automatic`                                                    |

> ⚠️ **Security & Non-Custodial Guarantees**:
>
> - **Platform Issuer Wallet**: Server-side configured key used exclusively for automated surplus credit minting (`CCT.mint`).
> - **Company Wallets**: Non-custodial MetaMask-controlled wallets. The backend never receives, generates, or stores company private keys.
> - **Company Transfers & Retirements**: Signed client-side in MetaMask (`cct.transfer` / `cct.retire`) and verified on-chain by the backend.
> - **Deficit Settlement Resolution**: Driven exclusively by permanently retired (burned) credits on-chain, never merely purchased credits.

---

## Company Credits REST APIs

All company credit endpoints require `ROLE_COMPANY`. Company identity is strictly derived from the authenticated JWT session:

| Method | Endpoint                            | Description                                                                         |
| ------ | ----------------------------------- | ----------------------------------------------------------------------------------- |
| `GET`  | `/api/company/credits`              | Retrieves company credit account, statistics, and on-chain balance                  |
| `GET`  | `/api/company/credits/transactions` | Paginated credit transaction history (issuance, transfers, retirements)             |
| `POST` | `/api/company/credits/transfer`     | Submits MetaMask-signed CCT transfer tx hash for backend verification               |
| `POST` | `/api/company/credits/retire`       | Submits MetaMask-signed CCT retirement tx hash to burn credits and resolve deficits |

---

## Phase 10 — Marketplace & CCT Trading

The platform provides a decentralized, on-chain escrow marketplace powered by `CarbonMarketplace.sol`:

### Key Marketplace Architectural Invariants:

1. **Escrow Model**: When a listing is created, CCT tokens are transferred from the seller's wallet directly into the `CarbonMarketplace` smart contract escrow. Escrowed tokens are no longer spendable in the seller's wallet balance.
2. **Native Test Currency Settlement**: Payment uses blockchain native test currency (ETH / Sepolia ETH) with **0% platform fee** (100% of the purchase payment is forwarded directly to the seller).
   > **Note:** Marketplace payments use blockchain test currency only. No real-money payment processing is implemented.
3. **Exact Payment & Whole Numbers**:
   - `1 CCT = 1 tonne CO₂` (ERC-20, `decimals = 0`, fungible, whole numbers only).
   - The contract strictly enforces exact payment (`msg.value == quantity * pricePerCredit`), rejecting any underpayment or overpayment.
4. **Two-Step Listing Creation**:
   - Step 1: `CCT.approve(marketplaceAddress, quantity)` through MetaMask.
   - Step 2: `marketplace.createListing(quantity, pricePerCredit, expiration)` through MetaMask.
   - Frontend sends confirmed transaction hash to the backend; the backend verifies the on-chain receipt and `ListingCreated` event before activating the listing.
5. **Partial Purchases**:
   - Buyers can purchase any whole quantity `1 <= quantity <= remainingQuantity`.
   - Remaining quantity updates atomically; listing moves to `PARTIALLY_SOLD`, or `SOLD_OUT` when fully purchased.
   - Creates a buyer `PURCHASE` `CreditTransaction` and a seller `SALE` `CreditTransaction`.
6. **Cancellation & Expiration**:
   - Sellers can cancel active listings via `marketplace.cancelListing(listingId)`.
   - Expired listings can be closed via `marketplace.expireListing(listingId)`.
   - Both actions release remaining escrowed CCT back to the seller's wallet and reconcile accounts.
7. **Balance & Escrow Semantics**:
   - **On-chain wallet balance**: `CCT.balanceOf(companyWallet)` (excludes escrowed tokens).
   - **Application escrowed balance**: CCT currently locked in active marketplace listings.
   - **Total economic position**: `wallet balance + escrowed balance`.
8. **Crash-Resilient Background Recovery**:
   - `BlockchainTransactionRecoveryService` scans for pending `LISTING_CREATE`, `PURCHASE`, `LISTING_CANCEL`, and `LISTING_EXPIRE` transactions, querying receipts on-chain to achieve eventual consistency idempotently.

### Marketplace REST APIs (`ROLE_COMPANY` required)

| Method | Endpoint                                        | Description                                                                                                                                 |
| ------ | ----------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------- |
| `GET`  | `/api/company/marketplace`                      | Browses active peer CCT listings (paginated; excludes caller's own listings)                                                                |
| `GET`  | `/api/company/marketplace/listings`             | Retrieves authenticated company's own listings with optional status filter (`ACTIVE`, `PARTIALLY_SOLD`, `SOLD_OUT`, `CANCELLED`, `EXPIRED`) |
| `GET`  | `/api/company/marketplace/listings/{id}`        | Retrieves details for a specific listing                                                                                                    |
| `POST` | `/api/company/marketplace/listings`             | Confirms on-chain listing creation and activates database listing                                                                           |
| `POST` | `/api/company/marketplace/purchases/confirm`    | Confirms on-chain CCT purchase, updates balances, and logs audit transactions                                                               |
| `POST` | `/api/company/marketplace/listings/{id}/cancel` | Confirms on-chain cancellation and releases seller escrow                                                                                   |
| `POST` | `/api/company/marketplace/listings/{id}/expire` | Confirms on-chain expiration processing and releases seller escrow                                                                          |

---

## Phase 11 — Admin Management & Operational Control

Phase 11 introduces comprehensive administrative control for managing registered companies, company users, IoT device provisioning, baseline emission limits, and platform-wide monitoring.

### Locked Roles

- **ADMIN**: Platform operators with global access to all management workflows and cross-company audit views.
- **COMPANY**: Authorized corporate representatives with access scoped strictly to their company.
- Note: There is no public company registration workflow; company onboarding is exclusively managed by ADMIN.

### Key Administrative Workflows:

1. **Admin Dashboard**: Aggregates platform-wide metrics (companies, devices, verified emissions, settlements, credit ledger, blockchain transactions).
2. **Company Management**: Full CRUD lifecycle (`ACTIVE`, `PENDING`, `SUSPENDED`, `DEACTIVATED`) with pagination and search.
3. **Company User Management**: Admin provisioning of logins for companies with role strictly locked to `COMPANY`.
4. **IoT Device Provisioning**: Generates cryptographically secure 32-byte device secrets (`SecureRandom`), hashes secrets using BCrypt, and reveals raw secrets **once** during provisioning. Computed health status (`ONLINE` <5m, `STALE` <30m, `OFFLINE` >30m).
5. **Emission Limits Management**: Sets monthly/annual baseline limits (tonnes CO₂) per company with strict date overlap validation.
6. **Settlement Operations**: Cross-company settlement overview with manual calculation execution and guarded DEMO mode execution.
7. **Blockchain & Credit Monitoring**: Real-time audit views of all smart contract transactions and the global CCT credit ledger.

### Admin REST APIs (`ROLE_ADMIN` required)

| Method  | Endpoint                                              | Description                                                              |
| ------- | ----------------------------------------------------- | ------------------------------------------------------------------------ |
| `GET`   | `/api/admin/dashboard`                                | Returns platform-wide operational metrics                                |
| `GET`   | `/api/admin/companies`                                | Paginated company listing with optional status and search filters        |
| `POST`  | `/api/admin/companies`                                | Registers a new company                                                  |
| `GET`   | `/api/admin/companies/{id}`                           | Retrieves company details                                                |
| `PUT`   | `/api/admin/companies/{id}`                           | Updates company profile                                                  |
| `PATCH` | `/api/admin/companies/{id}/status`                    | Updates company status (`ACTIVE`, `PENDING`, `SUSPENDED`, `DEACTIVATED`) |
| `GET`   | `/api/admin/companies/{id}/users`                     | Paginated users for a company                                            |
| `POST`  | `/api/admin/companies/{id}/users`                     | Provisions a new user for a company (forced `COMPANY` role)              |
| `PATCH` | `/api/admin/companies/{id}/users/{userId}/status`     | Enables or disables a company user                                       |
| `GET`   | `/api/admin/devices`                                  | Paginated devices with optional company and status filters               |
| `GET`   | `/api/admin/devices/{id}`                             | Retrieves device details and computed health                             |
| `POST`  | `/api/admin/devices`                                  | Provisions new IoT device, returning raw secret once                     |
| `PATCH` | `/api/admin/devices/{id}/status`                      | Updates device status (`ACTIVE`, `INACTIVE`, `DECOMMISSIONED`)           |
| `GET`   | `/api/admin/companies/{id}/emission-limits`           | Paginated emission limits for a company                                  |
| `POST`  | `/api/admin/companies/{id}/emission-limits`           | Creates a baseline limit with overlap validation                         |
| `PUT`   | `/api/admin/companies/{id}/emission-limits/{limitId}` | Updates an emission limit with overlap validation                        |
| `GET`   | `/api/admin/settlements`                              | Cross-company settlement records with filtering                          |
| `GET`   | `/api/admin/settlements/{id}`                         | Retrieves settlement by ID                                               |
| `POST`  | `/api/admin/settlements/{companyId}/{year}/{month}`   | Manually triggers settlement calculation                                 |
| `POST`  | `/api/admin/settlements/demo`                         | Triggers DEMO settlement (guarded by `SETTLEMENT_MODE=DEMO`)             |
| `GET`   | `/api/admin/blockchain/transactions`                  | Paginated on-chain transaction ledger                                    |
| `GET`   | `/api/admin/blockchain/transactions/{txHash}`         | Retrieves transaction by transaction hash                                |
| `GET`   | `/api/admin/credit-transactions`                      | Paginated global CCT credit transaction ledger                           |
| `GET`   | `/api/admin/credit-transactions/{id}`                 | Retrieves credit transaction details                                     |

---

## Phase 12 — Company & Admin Frontend Completion + Analytics

Phase 12 completes the frontend user experience across both Company and Admin roles, integrating backend telemetry, monthly settlements, Web3 wallet verification, and marketplace trading into responsive, accessible, and high-performance user interfaces.

### Key Workflows & Features

1. **Authentication & Role Guards (`/login`)**:
   - Complete login form authenticating against `/api/auth/login`.
   - Stores JWT and user metadata in `localStorage`.
   - `ProtectedRoute` enforces strict role isolation (`ADMIN` -> `/admin/dashboard`, `COMPANY` -> `/dashboard`).
   - Quick-login demo account buttons for rapid prototype demonstration.

2. **Company Operational Dashboard (`/dashboard`)**:
   - 4-quadrant layout with real-time KPI overview (Verified emissions, Remaining allowance/deficit, Available CCT, IoT fleet).
   - Monthly allowance consumption progress meter with color-coded status pills.
   - Prominent Deficit Action Center directing companies to buy or retire CCT tokens to resolve compliance shortfalls.
   - Canonical verified Ethereum wallet status with Etherscan explorer links.
   - Read-only IoT device fleet overview with backend-computed health (`ONLINE`, `STALE`, `OFFLINE`).

3. **Emissions Telemetry & Analytics (`/emissions`)**:
   - Time-series emission chart rendered via Recharts (`AreaChart`) plotting estimated kg CO₂ per telemetry packet.
   - Continuous reporting invariant notice: _Missing monitoring data is never treated as zero emissions_.
   - Filter bar supporting validation status (`VALID`, `INVALID`, `DUPLICATE`, `SUSPICIOUS`), registered device dropdown, and UTC timestamp ranges.
   - Paginated telemetry log with CO₂ PPM, flow rate, estimated kg, and validation reasons.

4. **Settlement History & Rules (`/settlements`)**:
   - Explicit display of mathematical settlement rules: `floor(surplus)` for token minting, `ceil(deficit)` for compliance retirement.
   - History table covering monthly periods, limits, verified emissions, credits issued, and deficit resolution status.
   - Interactive Detail Modal explaining calculations and providing one-click deficit retirement navigation.

5. **Credit Audit Ledger (`/transactions`)**:
   - Complete audit trail of all token issuances, peer transfers, marketplace trades, and retirements.
   - Filterable by transaction type with color-coded CCT delta amounts.
   - Clickable Sepolia Etherscan explorer links for all on-chain transaction hashes.

6. **Admin Dashboard Enhancement (`/admin/dashboard`)**:
   - Enhanced metrics displaying validation status breakdown (valid, duplicate, suspicious, invalid readings).
   - Detailed settlement lifecycle breakdown (pending, issuance pending, issued, issuance failed, partially resolved, resolved).
   - Credit volume breakdown (purchased, sold, transferred, net circulating CCT).
   - Device provisioning modal with one-click copy button and acknowledgment for one-time device secrets.

### New Company REST APIs (`ROLE_COMPANY` required)

| Method | Endpoint                          | Description                                                                                                |
| ------ | --------------------------------- | ---------------------------------------------------------------------------------------------------------- |
| `GET`  | `/api/company/emissions/summary`  | Returns current operational month emissions summary, allowance, deficit, status counts, and latest reading |
| `GET`  | `/api/company/emissions/readings` | Returns paginated emission readings filtered by status, device, and timestamp range                        |
| `GET`  | `/api/company/devices`            | Returns company IoT devices with calculated health and latest reading (no secrets exposed)                 |

---

## License

This project is developed as a final-year engineering project.
