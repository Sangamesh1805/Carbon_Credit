# Architecture

## System Overview

```
MQ-135 (Gas/Air-Quality Sensor)
   ↓ analog
ESP32 (Microcontroller)
   ↓ HTTP REST (JSON)
Spring Boot (Backend)
   ↓ JDBC
MySQL (Off-chain Data)

Spring Boot
   ↓ Web3j
Blockchain (Hardhat Local Network)
   ↑ ethers.js + MetaMask
React (Frontend)
```

## Component Responsibilities

| Component              | Responsibility                                              |
|------------------------|-------------------------------------------------------------|
| MQ-135                 | Prototype/calibrated CO₂-related air-quality measurement    |
| ESP32                  | Reading, timestamping, validation, buffering, transmission  |
| Spring Boot            | Trusted business logic and emission calculations            |
| MySQL                  | Off-chain application and emission data                     |
| SettlementService      | Monthly emission accounting                                 |
| CreditService          | Credit balance accounting                                   |
| MarketplaceService     | Marketplace listing and trading logic                       |
| BlockchainService/Web3j| Blockchain interaction and synchronization                  |
| CarbonCreditToken.sol  | CCT ownership, minting, transfer, retirement (ERC-20)       |
| CarbonMarketplace.sol  | Escrow-based marketplace trading                            |
| React                  | User interface                                              |
| MetaMask               | Company wallet signing                                      |
| Blockchain             | Authoritative CCT ownership                                 |

## Data Flow

1. **Sensor → Backend**: ESP32 reads MQ-135, timestamps via NTP, POSTs to backend with HMAC-SHA256 signature
2. **Backend → MySQL**: Backend validates readings, converts ppm to kg CO₂, stores validated readings
3. **Settlement Engine**: Aggregates verified emissions against monthly limits, calculates whole CCT credits (floor for surplus, ceiling for deficit)
4. **Backend → Blockchain**: If company has configured wallet and surplus > 0, backend submits CCT mint transaction via Web3j
5. **Frontend → Backend**: React calls REST API for all business operations
6. **Frontend → Blockchain**: React reads blockchain state via ethers.js
7. **MetaMask**: Companies sign marketplace transactions directly through MetaMask

---

## Phase 7: Web3j Blockchain Integration Architecture

### 1. Platform Issuer Wallet & Secret Management
- `PLATFORM_PRIVATE_KEY` is loaded exclusively through `BlockchainProperties` (bound to `app.blockchain.platform-private-key` / environment variable).
- Derived public address is extracted on startup:
  - Hardhat Local Account #0: `0xf39fd6e51aad88f6f4ce6ab8827279cfffb92266`
- **Security Invariants**:
  - Private key is NEVER stored in MySQL.
  - Private key is NEVER returned in REST APIs or HTTP responses.
  - Private key is NEVER written to logs (masked in `BlockchainProperties.toString()`).
  - Platform issuer holds `MINTER_ROLE` (`0x9f2df0fed2c77648de5860a4cc508cd0818c85b8b8a1ab4ceeef8d981c8956a6`) on the CCT contract.

### 2. Deterministic Settlement ID Encoding
Smart contracts identify settlement batches using `bytes32 settlementId`. The backend uses deterministic Keccak-256 hashing:
```text
settlementId (bytes32) = keccak256("settlement:" + settlement.getId())
```
- **Determinism**: The same database settlement always yields the exact same 32 bytes on retries or restarts.
- **Collision Resistance**: Different settlements map to completely distinct `bytes32` values.
- **On-chain Protection**: Matches `CarbonCreditToken.processedSettlements[bytes32]` mapping to prevent duplicate minting.

### 3. BlockchainTransaction Lifecycle & 1-Confirmation Prototype Rule
The transaction lifecycle follows strict state transitions:
```text
Settlement Calculated (SURPLUS)
             ↓
Check Company Wallet (if none, remains SURPLUS)
             ↓
Check DB & On-chain duplicate protection
             ↓
Settlement → ISSUANCE_PENDING
             ↓
Submit CCT.mint(bytes32, to, amount) to mempool
             ↓
Immediately persist txHash in BlockchainTransaction (status: PENDING, confirmations: 0)
             ↓
Poll for Transaction Receipt (15s timeout)
             ↓
Receipt Confirmed (status: 0x1) ──► BlockchainTransaction CONFIRMED (confirmations: 1)
                                      └──► MonthlySettlement ISSUED
             ↓
Receipt Reverted (status: 0x0)  ──► BlockchainTransaction FAILED
                                      └──► MonthlySettlement ISSUANCE_FAILED
             ↓
Receipt Timeout / RPC Blip      ──► Transaction remains PENDING (NO blind retries)
                                      └──► Background Recovery picks it up
```

### 4. Zero Blind Retries & Pending Transaction Recovery
- If an RPC failure or timeout occurs after a transaction hash has been broadcast:
  - The transaction remains `PENDING`.
  - The backend NEVER creates a competing mint transaction.
- `BlockchainTransactionRecoveryService`:
  - Runs automatically on application startup (crash recovery).
  - Runs periodically via `@Scheduled(fixedDelay = 60000)`.
  - Scans `BlockchainTransactionRepository.findByStatus(PENDING)` and inspects `eth_getTransactionReceipt`.
  - Reconciles state to `CONFIRMED` or `FAILED` once mined.

### 5. Multi-Layer Duplicate Protection
1. **Database Layer**: `uk_settlement_company_period` unique constraint prevents duplicate monthly settlements per company.
2. **Persistence Layer**: Check for existing `BlockchainTransaction` with `transactionType = MINT` for that settlement before submitting.
3. **Smart Contract Layer**: `processedSettlements[settlementId]` mapping in `CarbonCreditToken.sol` guarantees an unalterable on-chain revert if the same settlement ID is ever presented twice.

---

## Phase 8: Company Wallet Verification & MetaMask Foundation

### 1. Hybrid Wallet Model & Non-Custodial Security
The platform employs a strict hybrid wallet architecture:
- **Platform Issuer Wallet**:
  - Backend-controlled via `PLATFORM_PRIVATE_KEY` in environment configuration.
  - Server-side only; private key never stored in the database.
  - Sole purpose: Minting CCT tokens to verified company wallets upon emission surplus settlement.
- **Company Wallets**:
  - Exclusively controlled by companies through **MetaMask** (client-side).
  - **The backend NEVER receives, asks for, or stores company private keys.**
  - The backend NEVER signs transactions on behalf of companies.
  - The company has exactly ONE canonical primary verified wallet address (`Company.walletAddress`).
  - Tokens already held by an old wallet are **NOT automatically moved or revoked** if a company updates its verified wallet.

### 2. Cryptographic Challenge-Response Verification Flow (EIP-191)
Wallet verification is performed without gas and without sending a blockchain transaction:

```text
Backend generates cryptographically random nonce
        ↓
Frontend requests challenge: POST /api/company/wallet/challenge
        ↓
MetaMask signs deterministic message via personal_sign (EIP-191)
        ↓
Frontend sends signature: POST /api/company/wallet/verify
        ↓
Backend recovers Ethereum address from signature
        ↓
Backend compares recovered address with claimed wallet address
        ↓
Backend validates uniqueness & persists Company.walletAddress
        ↓
Backend clears challenge nonce (single-use)
```

### 3. Exact Deterministic Signed Message Format
The message is strictly reconstructed by the backend using a centralized builder:
```text
Carbon Credit Platform wallet verification

Company: {companyId}
Challenge: {nonce}

Sign this message to verify that you control this wallet.
This signature does not authorize any blockchain transaction.
```
- **Centralization**: Reused by `CompanyWalletVerificationService` for both challenge dispatch and signature verification.
- **No Client Spoofing**: The backend reconstructs the message based on its internal database state and does not trust client message templates.

### 4. Challenge Lifecycle & Single-Use Rules
- **Cryptographic Nonce**: 32 secure random bytes generated via Java `SecureRandom` encoded as hex.
- **Lifetime**: 5 minutes (`Instant.now().plus(Duration.ofMinutes(5))`).
- **Single-Use**: Upon successful verification, `walletVerificationNonce` and `walletVerificationExpiresAt` are set to `null`. Reusing the signature or nonce is rejected.
- **Replacement**: Requesting a new challenge atomically replaces any pending challenge for that company.

### 5. Signature Verification & Address Recovery
- Signature parsed into components $(r, s, v)$.
- EIP-191 recovery id normalization ($v < 27 \implies v + 27$).
- Public key extracted via Web3j `Sign.signedPrefixedMessageToKey(messageBytes, signatureData)`.
- Recovered address checksummed via `Keys.toChecksumAddress("0x" + Keys.getAddress(publicKey))`.
- Compared case-insensitively with normalized claimed address. Mismatch throws `InvalidWalletVerificationException` (HTTP 400).
- Collision protection: Rejects verification if the address is already registered to a different company.

### 6. Frontend MetaMask Foundation & State Machine
The frontend `WalletContext` implements a 6-state connection model and a 6-state verification lifecycle:
- **Connection States**:
  - `DISCONNECTED`: No provider or wallet connected.
  - `READY`: MetaMask detected and ready to connect.
  - `AWAITING_WALLET`: Waiting for user approval in MetaMask popup.
  - `CONNECTED`: Successfully connected to supported chain.
  - `WRONG_NETWORK`: Connected chain does not match `VITE_BLOCKCHAIN_CHAIN_ID` (default `31337`).
  - `ACCOUNT_MISMATCH`: Connected MetaMask address differs from company's backend-verified canonical wallet.
- **Verification States**:
  - `READY` → `AWAITING_WALLET` → `SIGNING` → `VERIFYING` → `CONFIRMED` / `FAILED`.
- **Cancellation Handling**:
  - Rejection in MetaMask (error code `4001`) sets a friendly user message (`Wallet verification was cancelled.`), never crashing or displaying raw stack traces.

### 7. Supported Networks & Configuration
- **Hardhat Local**: Chain ID `31337` (default for local development and integration tests).
- **Sepolia Testnet**: Chain ID `11155111` (configurable via `VITE_BLOCKCHAIN_CHAIN_ID`).
- **1-Click Network Switching**: Automatically invokes `wallet_switchEthereumChain` and falls back to `wallet_addEthereumChain` if the network is not yet in MetaMask.

---

## Phase 9: CCT Credits, Issuance Accounting, Transfer & Retirement Architecture

### 1. Locked Credit Model & Blockchain Authority
- **Fixed Metric**: $1 \text{ CCT} = 1 \text{ tonne CO}_2\text{ equivalent}$.
- **ERC-20 Fungible Token**: Whole-credit only (`decimals = 0`). No serial numbers, no expiration, no monetary penalties.
- **Blockchain Authoritative**: On-chain token ownership (`balanceOf(address)`) is the single source of truth.
- **Application Read-Model**: `CarbonCreditAccount` acts as a cached representation with accounting counters:
  - `balance`: Reconciled from on-chain `balanceOf(company.walletAddress)`
  - `escrowedBalance`: Active marketplace listing allocations
  - `totalEarned`: Cumulative confirmed mints from surplus settlements
  - `totalTransferred`: Cumulative confirmed transfers to other wallets
  - `totalRetired`: Cumulative confirmed on-chain burns for emission offsets
  - `totalPurchased`, `totalSold`: Marketplace totals (Phase 10)
- **Fault Tolerance**: In the event of temporary node/RPC network failure, cached balance is preserved and NEVER overwritten to zero.

### 2. Credit Account Safe Initialization
- Every registered company has exactly one `CarbonCreditAccount` enforced by a database uniqueness constraint:
  ```sql
  UNIQUE KEY `uk_account_company` (`company_id`)
  ```
- `CreditAccountService.getOrCreateAccount` safely initializes accounts on-demand with zeroed accounting totals if not already present.

### 3. Issuance Accounting Flow
```text
Monthly Settlement
       ↓ (status = SURPLUS, creditsIssued > 0, verified company wallet)
Platform Issuer signs CCT.mint(companyWallet, amount, settlementBytes32)
       ↓
BlockchainTransaction (status = PENDING)
       ↓
Receipt confirmed (1 confirmation)
       ↓
BlockchainTransaction (status = CONFIRMED)
       ↓
MonthlySettlement (status = ISSUED)
       ↓
CreditTransaction (type = ISSUANCE, status = COMPLETED)
       ↓
CarbonCreditAccount: totalEarned += creditsIssued
       ↓
CreditAccountService reconciles on-chain balance
```
- **Issuance Idempotency**: Settlements can never be issued twice. Duplicate prevention is enforced via settlement deterministic `bytes32` ID on-chain, `MonthlySettlement` status lock (`ISSUED`), and `CreditTransactionRepository.findBySettlementIdAndTransactionType`.

### 4. Company-to-Company Transfer Architecture
```text
Company A (Frontend)
       ↓ enters recipient wallet & whole CCT amount
MetaMask prompts Company A for CCT.transfer(recipient, amount)
       ↓ Company A signs & broadcasts transaction
On-chain execution & receipt mined (1 confirmation)
       ↓ Frontend POSTs txHash to /api/company/credits/transfer
Backend (CreditAccountingService):
       1. Verifies receipt status is OK
       2. Verifies Transfer(from, to, value) event matches sender, recipient, and amount
       3. Creates/updates BlockchainTransaction(TRANSFER, CONFIRMED)
       4. Creates CreditTransaction(TRANSFER, COMPLETED)
       5. Updates sender CarbonCreditAccount.totalTransferred += amount
       6. Reconciles on-chain balance for sender
       7. Reconciles on-chain balance for recipient (if registered on platform)
```
- **Non-Custodial Rule**: The backend NEVER signs transfers on behalf of companies. MetaMask signs all company transactions.
- **Account Mismatch Protection**: Backend validates sender wallet against `Company.walletAddress`; frontend blocks execution if active MetaMask account diverges (`ACCOUNT_MISMATCH`).

### 5. Permanent Credit Retirement & Deficit Resolution
```text
Company (Frontend)
       ↓ enters retirement amount, selects optional deficit settlement
MetaMask prompts Company for CCT.retire(amount)
       ↓ Company signs & broadcasts transaction
CCT contract burns tokens permanently:
       _burn(msg.sender, amount)
       emit CreditsRetired(msg.sender, amount)
       ↓ Frontend POSTs txHash & settlementId to /api/company/credits/retire
Backend (CreditAccountingService):
       1. Verifies receipt status is OK
       2. Verifies CreditsRetired(account, amount) event log
       3. Creates/updates BlockchainTransaction(RETIRE, CONFIRMED)
       4. Creates CreditTransaction(RETIREMENT, COMPLETED)
       5. Updates CarbonCreditAccount.totalRetired += amount
       6. Reconciles on-chain balance
       7. Resolves linked Deficit MonthlySettlement
```

### 6. Locked Settlement Deficit Resolution Rules
> **Fundamental Business Rule**: Deficit resolution is based strictly on RETIRED credits, never merely purchased credits.
- Purchasing or holding credits does NOT resolve a deficit. Credits must be burned on-chain.
- **Resolution State Machine**:
  - Initial Deficit: `creditsRequired = 15, creditsRetired = 0` $\implies$ `CREDIT_REQUIRED`
  - Partial Retirement: Retire 5 $\implies$ `creditsRetired = 5 < 15` $\implies$ `PARTIALLY_RESOLVED`
  - Full Resolution: Retire 10 $\implies$ `creditsRetired = 15 >= 15` $\implies$ `RESOLVED`
- Company Isolation: Companies can only link and resolve their own outstanding deficit settlements.

### 7. Pending Transaction Recovery
- `BlockchainTransactionRecoveryService` audits `PENDING` transactions on startup and via scheduled audits.
- Expanded to handle `MINT`, `TRANSFER`, `RETIRE`, `LISTING_CREATE`, and `PURCHASE` transaction types.
- Extracts on-chain events from mined receipts and transitions transactions to `CONFIRMED` or `FAILED` without creating duplicate accounting records.

---

## Phase 10: Marketplace & CCT Trading Architecture

### 1. Locked Marketplace Architecture
- **On-Chain Escrow**: Powered by `CarbonMarketplace.sol` (OpenZeppelin `ReentrancyGuard`, `SafeERC20`). CCT tokens are pulled from the seller's wallet into smart contract escrow at listing creation.
- **Native Test Currency Settlement**: Purchases settle in native blockchain test currency (ETH / Sepolia ETH).
- **0% Platform Fee**: 100% of purchase payments are immediately forwarded to the seller (`payable(seller).call{value: msg.value}("")`).
- **Academic Prototype Scope**: Marketplace payments use blockchain test currency only. No fiat/INR payment gateways, order books, auctions, or real-money payment processing are implemented.

### 2. Two-Step Listing Creation Flow
```text
Company User (Frontend)
       ↓ specifies quantity, pricePerCredit, expiration
Step 1: MetaMask CCT.approve(marketplaceContract, quantity)
       ↓ confirmation on-chain
Step 2: MetaMask marketplace.createListing(quantity, pricePerCreditWei, expiration)
       ↓ transaction mined & receipt emitted (ListingCreated)
Frontend POSTs txHash to /api/company/marketplace/listings
Backend (MarketplaceService):
       1. Verifies receipt status is 0x1 (success)
       2. Verifies contract address matches marketplace contract
       3. Decodes ListingCreated(listingId, seller, quantity, pricePerCredit, expiration)
       4. Asserts event.seller matches seller company's verified canonical wallet
       5. Creates BlockchainTransaction(LISTING_CREATE, CONFIRMED)
       6. Creates MarketplaceListing(ACTIVE, blockchainListingId)
       7. Increments seller CarbonCreditAccount.escrowedBalance += quantity
       8. Reconciles seller on-chain CCT wallet balance
```

### 3. Purchase & Partial Purchase Architecture
```text
Buyer Company (Frontend)
       ↓ selects listing, specifies whole-number quantity (<= remainingQuantity)
Calculates exact total payment: totalWei = quantity * pricePerCreditWei (no floating-point math)
       ↓ prompts MetaMask for marketplace.buy(listingId, quantity) with msg.value = totalWei
Contract execution:
       1. Checks listing is active & not expired
       2. Requires msg.value == totalPrice
       3. Transfers CCT from escrow directly to buyer
       4. Transfers 100% of msg.value directly to seller
       5. Decrements remainingQuantity (marks inactive if remaining == 0)
       6. Emits ListingPurchased(listingId, buyer, seller, quantity, totalPrice)
Frontend POSTs txHash to /api/company/marketplace/purchases/confirm
Backend (MarketplaceService):
       1. Verifies receipt status and ListingPurchased event
       2. Enforces buyer != seller (no self-purchases)
       3. Updates MarketplaceListing remainingQuantity (ACTIVE -> PARTIALLY_SOLD or SOLD_OUT)
       4. Records BlockchainTransaction(PURCHASE, CONFIRMED)
       5. Records CreditTransaction(PURCHASE) for buyer
       6. Records CreditTransaction(SALE) for seller
       7. Updates buyer: totalPurchased += quantity, reconciles wallet balance
       8. Updates seller: totalSold += quantity, escrowedBalance -= quantity, reconciles wallet balance
```

### 4. Listing Cancellation & Expiration
- **Cancellation**: Only the listing owner (seller canonical wallet) can call `marketplace.cancelListing(listingId)`. Remaining escrow is returned to the seller. Backend verifies `ListingCancelled` event, sets listing status to `CANCELLED`, releases `escrowedBalance`, and reconciles.
- **Expiration**: After `block.timestamp >= expiration`, any party can trigger `marketplace.expireListing(listingId)`. Remaining escrow is returned to the seller. Backend verifies `ListingExpired` event, sets listing status to `EXPIRED`, releases `escrowedBalance`, and reconciles.

### 5. Escrow vs Available Balance Semantics
- **On-chain Wallet Balance (`CCT.balanceOf(wallet)`)**: Spendable tokens currently sitting in the company's verified wallet address. This excludes tokens already transferred into the marketplace smart contract escrow.
- **Application Escrowed Balance (`escrowedBalance`)**: Tokens locked in the smart contract escrow for active marketplace listings.
- **Total Economic Position**: $\text{Total Position} = \text{Wallet Balance} + \text{Escrowed Balance}$.

---

## Phase 11: Admin Management & Platform Operational Control

### 1. Locked Roles & RBAC Architecture
- **ADMIN**: Global platform administrator. Has unrestricted access to company onboarding, company user provisioning, IoT hardware provisioning, emission limits configuration, settlement execution, and platform-wide monitoring.
- **COMPANY**: Scoped corporate account. Authorized representatives can only view and manage their assigned company's data.
- **Security Boundary**: All administrative endpoints reside under `/api/admin/**` and are secured via `@PreAuthorize("hasRole('ADMIN')")` and Spring Security `.requestMatchers("/api/admin/**").hasRole("ADMIN")`.

### 2. IoT Device Provisioning Flow
```text
Admin Portal
   ↓ specifies deviceId, companyId, flowRate
AdminDeviceService
   1. Validates unique deviceId across the system
   2. Generates 32-byte cryptographically secure random token (SecureRandom)
   3. Encodes token to URL-safe Base64 string
   4. Hashes secret with BCrypt (strength 10)
   5. Saves IoTDevice(deviceId, company, deviceSecretHash, flowRate, ACTIVE)
   6. Returns AdminDeviceProvisionResponse(device, rawDeviceSecret, warning)
Admin UI: Displays raw secret ONCE in prominent modal with copy button
   ⚠️ Warning: Secret cannot be recovered after this modal is dismissed. Plaintext secret is NEVER logged or stored.
```

### 3. Emission Limit Overlap Prevention
- Each company has defined baseline emission allowances (`EmissionLimit`) specified in metric tonnes of CO₂.
- During creation and updates, `EmissionLimitRepository` executes overlap detection queries:
  $$\text{Overlap} \iff (\text{effectiveTo} \text{ IS NULL} \lor \text{limit.effectiveFrom} \le \text{effectiveTo}) \land (\text{limit.effectiveTo} \text{ IS NULL} \lor \text{limit.effectiveTo} \ge \text{effectiveFrom})$$
- Any temporal overlap for the same company triggers a `409 ConflictException`.

### 4. Guarded Demo Settlement Execution
- The settlement engine supports accelerated testing via `POST /api/admin/settlements/demo`.
- The endpoint inspects `app.settlement.mode` (`SettlementProperties.Mode`). If configured to `NORMAL`, the demo settlement request is rejected with `400 BadRequestException`.
- Protects production and normal audit trails against accidental demo runs while enabling short-window settlement testing.
