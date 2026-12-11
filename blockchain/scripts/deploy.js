const hre = require("hardhat");

async function main() {
  const [deployer] = await hre.ethers.getSigners();
  const network = await hre.ethers.provider.getNetwork();

  console.log("==================================================");
  console.log("Carbon Credit Platform — Smart Contract Deployment");
  console.log("==================================================");
  console.log(`Network:   ${network.name} (Chain ID: ${network.chainId})`);
  console.log(`Deployer:  ${deployer.address}`);

  // 1. Deploy CarbonCreditToken (CCT)
  console.log("\nDeploying CarbonCreditToken (CCT)...");
  const CarbonCreditToken = await hre.ethers.getContractFactory("CarbonCreditToken");
  const cct = await CarbonCreditToken.deploy();
  await cct.waitForDeployment();
  const cctAddress = await cct.getAddress();
  console.log(`CarbonCreditToken deployed to: ${cctAddress}`);

  // 2. Deploy CarbonMarketplace configured with CCT address
  console.log("\nDeploying CarbonMarketplace...");
  const CarbonMarketplace = await hre.ethers.getContractFactory("CarbonMarketplace");
  const marketplace = await CarbonMarketplace.deploy(cctAddress);
  await marketplace.waitForDeployment();
  const marketplaceAddress = await marketplace.getAddress();
  console.log(`CarbonMarketplace deployed to:  ${marketplaceAddress}`);

  // 3. Configure Platform Issuer with MINTER_ROLE
  const issuerAddress = process.env.ISSUER_ADDRESS || deployer.address;
  const minterRole = await cct.MINTER_ROLE();
  const hasMinter = await cct.hasRole(minterRole, issuerAddress);
  if (!hasMinter) {
    console.log(`\nGranting MINTER_ROLE to issuer: ${issuerAddress}...`);
    const grantTx = await cct.grantRole(minterRole, issuerAddress);
    await grantTx.wait();
    console.log("MINTER_ROLE successfully granted.");
  } else {
    console.log(`\nIssuer (${issuerAddress}) already possesses MINTER_ROLE.`);
  }

  console.log("\n==================================================");
  console.log("Deployment Summary:");
  console.log("==================================================");
  console.log(`CCT Contract Address:         ${cctAddress}`);
  console.log(`Marketplace Contract Address: ${marketplaceAddress}`);
  console.log(`Network:                      ${network.name}`);
  console.log(`Chain ID:                     ${network.chainId}`);
  console.log(`Issuer Address:               ${issuerAddress}`);
  console.log("==================================================");

  return {
    cctAddress,
    marketplaceAddress,
    network: network.name,
    chainId: Number(network.chainId),
    issuerAddress,
  };
}

main().catch((error) => {
  console.error("Deployment failed:", error);
  process.exitCode = 1;
});

module.exports = main;

