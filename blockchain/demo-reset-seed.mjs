import { execFileSync } from "node:child_process";
import path from "node:path";
import { fileURLToPath } from "node:url";
import dotenv from "dotenv";
import { ethers } from "ethers";

const projectRoot = path.resolve(
  path.dirname(fileURLToPath(import.meta.url)),
  "..",
);
dotenv.config({ path: path.join(projectRoot, ".env") });

const RPC_URL = process.env.BLOCKCHAIN_RPC_URL || "http://127.0.0.1:8545";
const CHAIN_ID = Number(process.env.BLOCKCHAIN_CHAIN_ID || 31337);
const CCT_ADDRESS = process.env.CCT_CONTRACT_ADDRESS;
const PLATFORM_PRIVATE_KEY = process.env.PLATFORM_PRIVATE_KEY;
const GREEN_TECH_REGISTRATION = "REG-GT-001";
const ECO_CARBON_REGISTRATION = "REG-EC-002";
const ISSUE_AMOUNT = 17n;

const cctAbi = [
  "function MINTER_ROLE() view returns (bytes32)",
  "function hasRole(bytes32 role, address account) view returns (bool)",
  "function processedSettlements(bytes32 settlementId) view returns (bool)",
  "function balanceOf(address account) view returns (uint256)",
  "function totalSupply() view returns (uint256)",
  "function mint(bytes32 settlementId, address to, uint256 amount)",
  "event CreditsMinted(bytes32 indexed settlementId, address indexed to, uint256 amount)",
];

const mysqlPath =
  process.env.MYSQL_BIN ||
  "C:\\Program Files\\MySQL\\MySQL Server 9.5\\bin\\mysql.exe";
const databaseUser = process.env.DATABASE_USERNAME || "root";
const databasePassword = process.env.DATABASE_PASSWORD || "";

function sql(query) {
  return execFileSync(
    mysqlPath,
    ["-u", databaseUser, "-h", "localhost", "-N", "-B", "-e", query],
    {
      cwd: projectRoot,
      encoding: "utf8",
      env: { ...process.env, MYSQL_PWD: databasePassword },
    },
  ).trim();
}

function sqlValue(value) {
  return `'${String(value).replaceAll("'", "''")}'`;
}

function utcSqlDate(date = new Date()) {
  return date.toISOString().slice(0, 19).replace("T", " ");
}

function resetDemoDatabase() {
  sql(`
    USE carbon_credit;
    START TRANSACTION;
    DELETE FROM credit_transactions;
    UPDATE marketplace_listings SET blockchain_tx_id = NULL;
    DELETE FROM blockchain_transactions;
    DELETE FROM marketplace_listings;
    DELETE FROM monthly_settlements;
    UPDATE carbon_credit_accounts
      SET balance = 0, escrowed_balance = 0, total_earned = 0,
          total_purchased = 0, total_sold = 0, total_transferred = 0,
          total_retired = 0;
    ALTER TABLE monthly_settlements AUTO_INCREMENT = 1;
    ALTER TABLE blockchain_transactions AUTO_INCREMENT = 1;
    ALTER TABLE credit_transactions AUTO_INCREMENT = 1;
    COMMIT;
  `);
}

function createSettlement(companyId, now) {
  const timestamp = sqlValue(utcSqlDate(now));
  const result = sql(`
    USE carbon_credit;
    INSERT INTO monthly_settlements
      (company_id, year, month, emission_limit, verified_emission, surplus, deficit,
       credits_issued, credits_required, credits_retired, status, settled_at, created_at)
    VALUES
      (${companyId}, ${now.getUTCFullYear()}, ${
    now.getUTCMonth() + 1
  }, 100.0000, 83.0000,
       17.0000, 0.0000, 17, 0, 0, 'SURPLUS', ${timestamp}, ${timestamp});
    SELECT LAST_INSERT_ID();
  `);
  return Number(result.split(/\r?\n/).at(-1));
}

function recordConfirmedIssuance(
  companyId,
  settlementId,
  transactionHash,
  blockNumber,
  now,
  confirmedBalance,
) {
  const timestamp = sqlValue(utcSqlDate(now));
  sql(`
    USE carbon_credit;
    START TRANSACTION;
    INSERT INTO blockchain_transactions
      (tx_hash, transaction_type, status, company_id, settlement_id, confirmations,
       block_number, submitted_at, confirmed_at, created_at, updated_at)
    VALUES
      (${sqlValue(
        transactionHash,
      )}, 'MINT', 'CONFIRMED', ${companyId}, ${settlementId}, 1,
       ${blockNumber}, ${timestamp}, ${timestamp}, ${timestamp}, ${timestamp});
    SET @blockchain_tx_id = LAST_INSERT_ID();
    INSERT INTO credit_transactions
      (company_id, transaction_type, amount, settlement_id, blockchain_tx_id, status,
       timestamp, created_at)
    VALUES
      (${companyId}, 'ISSUANCE', 17, ${settlementId}, @blockchain_tx_id, 'COMPLETED',
       ${timestamp}, ${timestamp});
    UPDATE monthly_settlements SET status = 'ISSUED' WHERE id = ${settlementId};
    UPDATE carbon_credit_accounts
      SET balance = ${confirmedBalance}, escrowed_balance = 0, total_earned = ${confirmedBalance},
          total_purchased = 0, total_sold = 0, total_transferred = 0,
          total_retired = 0
      WHERE company_id = ${companyId};
    COMMIT;
  `);
}

async function main() {
  if (!CCT_ADDRESS || !PLATFORM_PRIVATE_KEY) {
    throw new Error(
      "CCT_CONTRACT_ADDRESS and PLATFORM_PRIVATE_KEY are required in the development environment.",
    );
  }

  const provider = new ethers.JsonRpcProvider(RPC_URL, CHAIN_ID, {
    staticNetwork: true,
  });
  const issuer = new ethers.Wallet(PLATFORM_PRIVATE_KEY, provider);
  const cct = new ethers.Contract(CCT_ADDRESS, cctAbi, issuer);
  const network = await provider.getNetwork();
  if (Number(network.chainId) !== CHAIN_ID) {
    throw new Error(
      `Unexpected chain ID ${network.chainId}; expected ${CHAIN_ID}.`,
    );
  }

  const companyRows = sql(`
    USE carbon_credit;
    SELECT id, name, wallet_address FROM companies
    WHERE registration_number IN (${sqlValue(
      GREEN_TECH_REGISTRATION,
    )}, ${sqlValue(ECO_CARBON_REGISTRATION)})
    ORDER BY registration_number;
  `)
    .split(/\r?\n/)
    .filter(Boolean)
    .map((row) => row.split("\t"));
  const greenTech = companyRows.find(
    (row) => row[1] === "GreenTech Industries",
  );
  const ecoCarbon = companyRows.find((row) => row[1] === "EcoCarbon Corp");
  if (!greenTech || !greenTech[2])
    throw new Error("GreenTech demo company or wallet is missing.");
  if (!ecoCarbon) throw new Error("EcoCarbon demo company is missing.");

  const minterRole = await cct.MINTER_ROLE();
  if (!(await cct.hasRole(minterRole, issuer.address))) {
    throw new Error(
      `Platform wallet ${issuer.address} does not have MINTER_ROLE on ${CCT_ADDRESS}.`,
    );
  }

  const greenTechWallet = ethers.getAddress(greenTech[2]);
  const marketplaceAddress = process.env.MARKETPLACE_CONTRACT_ADDRESS;
  const [greenTechBalance, ecoBalance, totalSupply, marketplaceBalance] =
    await Promise.all([
      cct.balanceOf(greenTechWallet),
      ecoCarbon[2] ? cct.balanceOf(ethers.getAddress(ecoCarbon[2])) : 0n,
      cct.totalSupply(),
      marketplaceAddress
        ? cct.balanceOf(ethers.getAddress(marketplaceAddress))
        : 0n,
    ]);
  if (greenTechBalance !== 0n && greenTechBalance !== ISSUE_AMOUNT) {
    throw new Error(
      `Unexpected GreenTech on-chain balance ${greenTechBalance}; refusing to overwrite live demo state.`,
    );
  }
  if (
    ecoBalance !== 0n ||
    marketplaceBalance !== 0n ||
    (totalSupply !== 0n && greenTechBalance !== ISSUE_AMOUNT)
  ) {
    throw new Error(
      "The current chain is not a clean initial demo state; reset the Hardhat chain before seeding.",
    );
  }

  resetDemoDatabase();
  const now = new Date();
  const settlementId = createSettlement(Number(greenTech[0]), now);
  const settlementKey = ethers.keccak256(
    ethers.toUtf8Bytes(`settlement:${settlementId}`),
  );
  let transactionHash;
  let blockNumber;

  if (await cct.processedSettlements(settlementKey)) {
    const events = await cct.queryFilter(
      cct.filters.CreditsMinted(settlementKey, greenTechWallet),
    );
    const event = events.at(-1);
    if (!event)
      throw new Error(
        "Settlement is marked processed but its CreditsMinted event is missing.",
      );
    const receipt = await provider.getTransactionReceipt(event.transactionHash);
    if (!receipt || receipt.status !== 1) {
      throw new Error(
        `Existing mint transaction ${event.transactionHash} has no successful receipt.`,
      );
    }
    transactionHash = receipt.hash;
    blockNumber = receipt.blockNumber;
  } else {
    const tx = await cct.mint(settlementKey, greenTechWallet, ISSUE_AMOUNT);
    const receipt = await tx.wait(1);
    if (!receipt || receipt.status !== 1)
      throw new Error(
        `Mint transaction ${tx.hash} was not confirmed successfully.`,
      );
    transactionHash = tx.hash;
    blockNumber = receipt.blockNumber;
  }

  const confirmedBalance = await cct.balanceOf(greenTechWallet);
  if (confirmedBalance !== ISSUE_AMOUNT) {
    throw new Error(
      `Confirmed mint produced ${confirmedBalance} CCT; expected ${ISSUE_AMOUNT}.`,
    );
  }
  recordConfirmedIssuance(
    Number(greenTech[0]),
    settlementId,
    transactionHash,
    blockNumber,
    now,
    confirmedBalance,
  );

  const accountRow = sql(`
    USE carbon_credit;
    SELECT balance, escrowed_balance, total_earned, total_purchased, total_sold,
           total_transferred, total_retired
    FROM carbon_credit_accounts WHERE company_id = ${Number(greenTech[0])};
  `);
  const account = accountRow
    .split(/\r?\n/)
    .filter(Boolean)[0]
    ?.split("\t")
    .map(Number);
  const expectedAccount = [17, 0, 17, 0, 0, 0, 0];
  if (
    !account ||
    account.length !== expectedAccount.length ||
    account.some((value, index) => value !== expectedAccount[index])
  ) {
    throw new Error(
      `Database account is not synchronized with the confirmed mint: ${accountRow}`,
    );
  }
  const finalSupply = await cct.totalSupply();
  if (finalSupply !== ISSUE_AMOUNT) {
    throw new Error(
      `Unexpected final CCT supply ${finalSupply}; expected ${ISSUE_AMOUNT}.`,
    );
  }
  console.log(
    JSON.stringify(
      {
        chainId: Number(network.chainId),
        cctAddress: CCT_ADDRESS,
        greenTechWallet,
        settlementId,
        transactionHash,
        blockNumber,
        blockchainBalance: confirmedBalance.toString(),
        databaseAccount: account,
        resetCommand: "npm run demo:seed",
      },
      null,
      2,
    ),
  );
}

main().catch((error) => {
  console.error(`Demo reset/seed failed: ${error.message}`);
  process.exitCode = 1;
});
