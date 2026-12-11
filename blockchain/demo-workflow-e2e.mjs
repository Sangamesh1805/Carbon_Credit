import { ethers } from 'ethers';

const API_BASE = 'http://localhost:8080/api';
const RPC_URL = 'http://127.0.0.1:8545';
const CCT_ADDRESS = '0x5FbDB2315678afecb367f032d93F642f64180aa3';
const MARKETPLACE_ADDRESS = '0xe7f1725E7734CE288F8367e1Bb143E90bb3F0512';

const CCT_ABI = [
  'function balanceOf(address) view returns (uint256)',
  'function allowance(address owner, address spender) view returns (uint256)',
  'function approve(address spender, uint256 amount) returns (bool)',
  'function transfer(address to, uint256 amount) returns (bool)',
  'function retire(uint256 amount) external',
  'event Transfer(address indexed from, address indexed to, uint256 value)',
  'event CreditsRetired(address indexed account, uint256 amount)'
];

const MARKETPLACE_ABI = [
  'function createListing(uint256 quantity, uint256 pricePerCredit, uint256 expiration) external returns (uint256)',
  'function buy(uint256 listingId, uint256 quantity) external payable',
  'function cancelListing(uint256 listingId) external',
  'event ListingCreated(uint256 indexed listingId, address indexed seller, uint256 quantity, uint256 pricePerCredit, uint256 expiration)',
  'event ListingPurchased(uint256 indexed listingId, address indexed buyer, address indexed seller, uint256 quantity, uint256 totalPrice)',
  'event ListingCancelled(uint256 indexed listingId, address indexed seller, uint256 returnedQuantity)'
];

async function main() {
  console.log('====================================================');
  console.log('Phase 13: Full Demo Workflow & Deficit Resolution');
  console.log('====================================================\n');

  const provider = new ethers.JsonRpcProvider(RPC_URL);
  const signerA = await provider.getSigner(1); // GreenTech (0x70997970C51812dc3A010C7d01b50e0d17dc79C8)
  const signerB = await provider.getSigner(2); // EcoCarbon (0x3C44CdDdB6a900fa2b585dd299e03d12FA4293BC)

  console.log('Signer A (Company A):', signerA.address);
  console.log('Signer B (Company B):', signerB.address);

  const cctA = new ethers.Contract(CCT_ADDRESS, CCT_ABI, signerA);
  const cctB = new ethers.Contract(CCT_ADDRESS, CCT_ABI, signerB);
  const marketplaceA = new ethers.Contract(MARKETPLACE_ADDRESS, MARKETPLACE_ABI, signerA);
  const marketplaceB = new ethers.Contract(MARKETPLACE_ADDRESS, MARKETPLACE_ABI, signerB);

  // 1. Authenticate Company A and Company B via API
  console.log('\n--- Step 1: Authenticating Company A and Company B ---');
  const loginA = await fetch(`${API_BASE}/auth/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ email: 'user@greentech.com', password: 'Password123!' })
  }).then(r => r.json());
  const tokenA = loginA.token;
  console.log('✅ Company A logged in:', loginA.email || 'user@greentech.com');

  const loginB = await fetch(`${API_BASE}/auth/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ email: 'user@ecocarbon.com', password: 'Password123!' })
  }).then(r => r.json());
  const tokenB = loginB.token;
  console.log('✅ Company B logged in:', loginB.email || 'user@ecocarbon.com');

  // 2. Company B Wallet Verification (Section 15)
  console.log('\n--- Step 2: Company B Wallet Verification ---');
  const challengeRes = await fetch(`${API_BASE}/company/wallet/challenge`, {
    method: 'POST',
    headers: { Authorization: `Bearer ${tokenB}` }
  }).then(r => r.json());
  console.log('Received verification challenge message for Company B');

  const signatureB = await signerB.signMessage(challengeRes.message);
  console.log('Signed message with Company B wallet:', signerB.address);

  const verifyRes = await fetch(`${API_BASE}/company/wallet/verify`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Authorization: `Bearer ${tokenB}`
    },
    body: JSON.stringify({
      walletAddress: signerB.address,
      signature: signatureB
    })
  }).then(r => r.json());
  console.log('✅ Company B wallet verified:', verifyRes.walletAddress, 'Verified:', verifyRes.verified);

  // Initial balances
  const balA0 = await cctA.balanceOf(signerA.address);
  const balB0 = await cctB.balanceOf(signerB.address);
  console.log(`Initial Balances: Company A = ${balA0} CCT, Company B = ${balB0} CCT`);

  // 3. Marketplace: Company A lists 10 CCT (Section 18 & 19)
  console.log('\n--- Step 3: Marketplace Listing (Company A lists 10 CCT) ---');
  const currentAllowance = await cctA.allowance(signerA.address, MARKETPLACE_ADDRESS);
  if (currentAllowance < 10n) {
    const approveTx = await cctA.approve(MARKETPLACE_ADDRESS, 10);
    await approveTx.wait();
    console.log('Approved 10 CCT to Marketplace escrow. Tx:', approveTx.hash);
  } else {
    console.log('Allowance already sufficient:', currentAllowance.toString());
  }

  const expiration = Math.floor(Date.now() / 1000) + 86400 * 7; // 7 days
  const pricePerCredit = ethers.parseEther('0.001'); // 0.001 ETH per credit
  const listTx = await marketplaceA.createListing(10, pricePerCredit, expiration);
  const listReceipt = await listTx.wait();
  console.log('Listing created on-chain. Tx:', listTx.hash);

  // Confirm listing on backend
  const confirmListingRes = await fetch(`${API_BASE}/company/marketplace/listings`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Authorization: `Bearer ${tokenA}`
    },
    body: JSON.stringify({ txHash: listTx.hash })
  }).then(r => r.json());
  console.log('✅ Listing confirmed on backend. DB ID:', confirmListingRes.id, 'OnChain ID:', confirmListingRes.blockchainListingId, 'Status:', confirmListingRes.status);
  const onChainListingId = confirmListingRes.blockchainListingId;

  // 4. Marketplace: Company B purchases 10 CCT (Section 18 & 19)
  console.log('\n--- Step 4: Marketplace Purchase (Company B purchases 10 CCT) ---');
  const totalPrice = pricePerCredit * 10n; // 0.01 ETH
  const buyTx = await marketplaceB.buy(onChainListingId, 10, { value: totalPrice });
  await buyTx.wait();
  console.log('Purchase executed on-chain. Tx:', buyTx.hash);

  const confirmPurchaseRes = await fetch(`${API_BASE}/company/marketplace/purchases/confirm`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Authorization: `Bearer ${tokenB}`
    },
    body: JSON.stringify({
      txHash: buyTx.hash
    })
  }).then(r => r.json());
  console.log('✅ Purchase confirmed on backend. Quantity:', confirmPurchaseRes.quantity, 'Total:', confirmPurchaseRes.totalPriceEth, 'ETH');

  const balB1 = await cctB.balanceOf(signerB.address);
  console.log(`Post-Purchase Balance: Company B = ${balB1} CCT`);

  // 5. CCT Transfer: Company A transfers 5 CCT to Company B (Section 16 & 19)
  console.log('\n--- Step 5: CCT Peer Transfer (Company A transfers 5 CCT to Company B) ---');
  const transferTx = await cctA.transfer(signerB.address, 5);
  await transferTx.wait();
  console.log('Transfer executed on-chain. Tx:', transferTx.hash);

  const confirmTransferRes = await fetch(`${API_BASE}/company/credits/transfer`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Authorization: `Bearer ${tokenA}`
    },
    body: JSON.stringify({
      txHash: transferTx.hash,
      recipientWallet: signerB.address,
      amount: 5
    })
  }).then(r => r.json());
  console.log('✅ Transfer confirmed on backend. Amount:', confirmTransferRes.amount, 'Type:', confirmTransferRes.transactionType);

  const balB2 = await cctB.balanceOf(signerB.address);
  console.log(`Post-Transfer Balance: Company B = ${balB2} CCT (10 from purchase + 5 from transfer = 15 CCT)`);

  // 6. CCT Retirement & Deficit Resolution (Section 17 & 19)
  console.log('\n--- Step 6: CCT Retirement & Deficit Resolution (Company B retires 15 CCT) ---');
  // Check Company B deficit settlement
  const settlementsRes = await fetch(`${API_BASE}/company/settlements`, {
    headers: { Authorization: `Bearer ${tokenB}` }
  }).then(r => r.json());
  const deficitSettlement = (settlementsRes.content || settlementsRes).find(s => s.status === 'CREDIT_REQUIRED');
  console.log('Deficit Settlement found:', deficitSettlement ? `ID ${deficitSettlement.id}, Required: ${deficitSettlement.creditsRequired}` : 'None');

  const retireTx = await cctB.retire(15);
  await retireTx.wait();
  console.log('Retirement executed on-chain (15 CCT burned). Tx:', retireTx.hash);

  const confirmRetireRes = await fetch(`${API_BASE}/company/credits/retire`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Authorization: `Bearer ${tokenB}`
    },
    body: JSON.stringify({
      txHash: retireTx.hash,
      amount: 15,
      settlementId: deficitSettlement ? deficitSettlement.id : 2
    })
  }).then(r => r.json());
  console.log('✅ Retirement confirmed on backend. Amount:', confirmRetireRes.amount, 'Status:', confirmRetireRes.status);

  // 7. Verify Resolution Status on Backend
  console.log('\n--- Step 7: Verifying Deficit Resolution Status ---');
  const updatedSettlements = await fetch(`${API_BASE}/company/settlements`, {
    headers: { Authorization: `Bearer ${tokenB}` }
  }).then(r => r.json());
  const resolvedSettlement = (updatedSettlements.content || updatedSettlements).find(s => s.id === (deficitSettlement ? deficitSettlement.id : 2));
  console.log('Settlement Post-Retirement Status:', resolvedSettlement?.status);
  console.log('Credits Required:', resolvedSettlement?.creditsRequired);
  console.log('Credits Retired:', resolvedSettlement?.creditsRetired);

  const balBFinal = await cctB.balanceOf(signerB.address);
  console.log(`Final Balance: Company B = ${balBFinal} CCT (all 15 retired)`);

  // 8. Test Cancellation Flow (Section 18.9)
  console.log('\n--- Step 8: Marketplace Cancellation Flow Verification ---');
  const cancelApprove = await cctA.approve(MARKETPLACE_ADDRESS, 2);
  await cancelApprove.wait();
  const cancelListTx = await marketplaceA.createListing(2, pricePerCredit, expiration);
  await cancelListTx.wait();
  const cancelListConfirm = await fetch(`${API_BASE}/company/marketplace/listings`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Authorization: `Bearer ${tokenA}`
    },
    body: JSON.stringify({ txHash: cancelListTx.hash })
  }).then(r => r.json());
  console.log('Created listing for cancellation test. DB ID:', cancelListConfirm.id, 'OnChain ID:', cancelListConfirm.blockchainListingId);

  // Cancel on-chain
  const onChainCancelTx = await marketplaceA.cancelListing(cancelListConfirm.blockchainListingId);
  await onChainCancelTx.wait();
  console.log('Cancelled listing on-chain. Tx:', onChainCancelTx.hash);

  // Confirm cancellation on backend
  const cancelConfirmRes = await fetch(`${API_BASE}/company/marketplace/listings/${cancelListConfirm.id}/cancel`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Authorization: `Bearer ${tokenA}`
    },
    body: JSON.stringify({ txHash: onChainCancelTx.hash })
  }).then(r => r.json());
  console.log('✅ Listing cancellation confirmed on backend. Status:', cancelConfirmRes.status);

  if (resolvedSettlement?.status === 'RESOLVED') {
    console.log('\n🎉 SUCCESS: All blockchain, marketplace, transfer, retirement, and deficit resolution steps PASSED!');
  } else {
    throw new Error('Settlement was not resolved: ' + resolvedSettlement?.status);
  }
}

main().catch(err => {
  console.error('Fatal error in demo workflow:', err);
  process.exit(1);
});
