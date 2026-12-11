require("@nomicfoundation/hardhat-toolbox");
const path = require("path");

// Load environment variables from root .env or blockchain/.env
require("dotenv").config({ path: path.resolve(__dirname, "../.env") });
require("dotenv").config({ path: path.resolve(__dirname, ".env") });

const sepoliaRpcUrl = process.env.SEPOLIA_RPC_URL || process.env.BLOCKCHAIN_RPC_URL;
const platformPrivateKey = process.env.SEPOLIA_PRIVATE_KEY || process.env.PLATFORM_PRIVATE_KEY;

const networks = {
  hardhat: {
    chainId: 31337,
  },
  localhost: {
    url: "http://127.0.0.1:8545",
    chainId: 31337,
  },
};

// Add Sepolia network only when valid RPC URL and private key are supplied
if (sepoliaRpcUrl && platformPrivateKey && platformPrivateKey.startsWith("0x") && platformPrivateKey.length === 66) {
  networks.sepolia = {
    url: sepoliaRpcUrl,
    chainId: 11155111,
    accounts: [platformPrivateKey],
  };
}

/** @type import('hardhat/config').HardhatUserConfig */
module.exports = {
  solidity: {
    version: "0.8.24",
    settings: {
      optimizer: {
        enabled: true,
        runs: 200,
      },
    },
  },
  networks,
};

