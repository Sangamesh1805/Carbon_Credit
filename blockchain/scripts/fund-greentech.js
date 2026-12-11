const hre = require("hardhat");

const GREEN_TECH_WALLET = "0xf93FfCde4E2665EA942884576CbfDf69E93c5762";
const TARGET_BALANCE = hre.ethers.parseEther("1000");

async function main() {
  const network = await hre.ethers.provider.getNetwork();
  if (hre.network.name !== "localhost" || Number(network.chainId) !== 31337) {
    throw new Error(
      "GreenTech funding is DEVELOPMENT/LOCAL-HARDHAT ONLY (localhost, chain ID 31337).",
    );
  }

  const [funder] = await hre.ethers.getSigners();
  const currentBalance = await hre.ethers.provider.getBalance(
    GREEN_TECH_WALLET,
  );
  const shortfall = TARGET_BALANCE - currentBalance;

  if (shortfall > 0n) {
    const transaction = await funder.sendTransaction({
      to: GREEN_TECH_WALLET,
      value: shortfall,
    });
    await transaction.wait();
  }

  const finalBalance = await hre.ethers.provider.getBalance(GREEN_TECH_WALLET);
  if (finalBalance !== TARGET_BALANCE) {
    throw new Error(
      `GreenTech wallet balance is ${hre.ethers.formatEther(
        finalBalance,
      )} ETH; expected exactly 1000 ETH.`,
    );
  }

  console.log("GreenTech wallet: 0xf93FfCde4E2665EA942884576CbfDf69E93c5762");
  console.log("ETH balance: 1000 ETH");
  console.log("Network: Hardhat Local (31337)");
  console.log(
    shortfall > 0n
      ? `Funded by: ${funder.address} (${hre.ethers.formatEther(
          shortfall,
        )} ETH top-up)`
      : "Funding skipped: wallet already has at least 1000 ETH",
  );
}

main().catch((error) => {
  console.error("GreenTech funding failed:", error);
  process.exitCode = 1;
});

module.exports = main;
