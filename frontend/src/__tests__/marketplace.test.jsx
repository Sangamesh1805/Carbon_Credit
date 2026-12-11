import React from 'react';
import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import Marketplace from '../pages/Marketplace';
import { WalletProvider } from '../context/WalletContext';
import * as marketplaceApi from '../api/marketplaceApi';
import * as creditApi from '../api/creditApi';
import * as walletApi from '../api/walletApi';

vi.mock('../api/marketplaceApi', () => ({
  browseMarketplace: vi.fn(),
  getMyListings: vi.fn(),
  getListing: vi.fn(),
  createListing: vi.fn(),
  confirmPurchase: vi.fn(),
  cancelListing: vi.fn(),
  expireListing: vi.fn(),
}));

vi.mock('../api/creditApi', () => ({
  getCompanyCredits: vi.fn(),
}));

vi.mock('../api/walletApi', () => ({
  getCompanyWallet: vi.fn(),
}));

describe('Marketplace Page UI & CCT Trading Workflow', () => {
  const mockWallet = '0x70997970C51812dc3A010C7d01b50e0d17dc79C8';
  const peerWallet = '0x3C44CdDdB6a900fa2b585dd299e03d12FA4293BC';

  const mockCreditsData = {
    balance: 50,
    escrowedBalance: 20,
    totalEarned: 70,
    totalPurchased: 15,
    totalSold: 10,
    totalTransferred: 0,
    totalRetired: 5,
    walletAddress: mockWallet,
    walletVerified: true,
  };

  const mockBrowseListings = {
    content: [
      {
        id: 101,
        blockchainListingId: 1,
        companyId: 2,
        companyName: 'Beta Green Energy',
        sellerWalletAddress: peerWallet,
        quantity: 20,
        remainingQuantity: 15,
        pricePerCredit: 0.05,
        pricePerCreditWei: '50000000000000000',
        expiration: new Date(Date.now() + 86400000 * 5).toISOString(),
        status: 'PARTIALLY_SOLD',
        active: true,
        ownListing: false,
      },
    ],
    totalPages: 1,
    totalElements: 1,
    number: 0,
  };

  const mockMyListings = {
    content: [
      {
        id: 102,
        blockchainListingId: 2,
        companyId: 1,
        companyName: 'My Company',
        sellerWalletAddress: mockWallet,
        quantity: 20,
        remainingQuantity: 20,
        pricePerCredit: 0.04,
        pricePerCreditWei: '40000000000000000',
        expiration: new Date(Date.now() + 86400000 * 7).toISOString(),
        status: 'ACTIVE',
        active: true,
        ownListing: true,
      },
    ],
    totalPages: 1,
    totalElements: 1,
    number: 0,
  };

  beforeEach(() => {
    vi.clearAllMocks();

    window.ethereum = {
      request: vi.fn(async ({ method }) => {
        if (method === 'eth_accounts') return [mockWallet];
        if (method === 'eth_chainId') return '0x7a69'; // 31337
        return null;
      }),
      on: vi.fn(),
      removeListener: vi.fn(),
    };

    walletApi.getCompanyWallet.mockResolvedValue({
      companyId: 1,
      companyName: 'My Company',
      walletAddress: mockWallet,
      walletVerified: true,
    });
    creditApi.getCompanyCredits.mockResolvedValue(mockCreditsData);
    marketplaceApi.browseMarketplace.mockResolvedValue(mockBrowseListings);
    marketplaceApi.getMyListings.mockResolvedValue(mockMyListings);
  });

  afterEach(() => {
    delete window.ethereum;
  });

  it('1. Renders Marketplace page with balance cards and navigation tabs', async () => {
    render(
      <WalletProvider>
        <Marketplace />
      </WalletProvider>
    );

    // Title and banner
    expect(screen.getByText('CCT Marketplace')).toBeTruthy();
    expect(screen.getByText(/Decentralized on-chain CCT trading platform/i)).toBeTruthy();

    // Check balances
    await waitFor(() => {
      expect(screen.getByText('50')).toBeTruthy(); // Available in wallet
      expect(screen.getByText('20')).toBeTruthy(); // Escrowed in market
      expect(screen.getByText('10')).toBeTruthy(); // Total sold
    });

    // Check tabs
    expect(screen.getByText(/Browse Marketplace/i)).toBeTruthy();
    expect(screen.getByText(/My Listings/i)).toBeTruthy();
  });

  it('2. Displays active peer listings with quantity and Buy button', async () => {
    render(
      <WalletProvider>
        <Marketplace />
      </WalletProvider>
    );

    await waitFor(() => {
      expect(screen.getByText('Beta Green Energy')).toBeTruthy();
      expect(screen.getByText('Buy Credits')).toBeTruthy();
      expect(screen.getAllByText(/15/).length).toBeGreaterThan(0);
    });
  });

  it('3. Opens Buy modal and calculates exact total payment', async () => {
    render(
      <WalletProvider>
        <Marketplace />
      </WalletProvider>
    );

    await waitFor(() => {
      expect(screen.getByText('Buy Credits')).toBeTruthy();
    });

    fireEvent.click(screen.getByText('Buy Credits'));

    await waitFor(() => {
      expect(screen.getByText('Purchase Carbon Credits')).toBeTruthy();
      expect(screen.getByText('Confirm Purchase')).toBeTruthy();
      expect(screen.getByText(/0% to Seller/i)).toBeTruthy();
      expect(screen.getByText(/0.0500 ETH/)).toBeTruthy();
    });

    // Change quantity to 2 -> total payment should be 0.1 ETH
    const qtyInput = screen.getByLabelText(/Quantity to Buy/i);
    fireEvent.change(qtyInput, { target: { value: '2' } });

    await waitFor(() => {
      expect(screen.getByText(/0.1 ETH/)).toBeTruthy();
    });
  });

  it('4. Switches to My Listings tab and displays company listings with Cancel button', async () => {
    render(
      <WalletProvider>
        <Marketplace />
      </WalletProvider>
    );

    await waitFor(() => {
      expect(screen.getByText(/My Listings/i)).toBeTruthy();
    });

    fireEvent.click(screen.getByText(/My Listings/i));

    await waitFor(() => {
      expect(screen.getByText('#2')).toBeTruthy();
      expect(screen.getByText('Cancel')).toBeTruthy();
    });
  });

  it('5. Opens Create Listing modal and displays two-step execution tracker', async () => {
    render(
      <WalletProvider>
        <Marketplace />
      </WalletProvider>
    );

    await waitFor(() => {
      expect(screen.getByText('+ Create Listing')).toBeTruthy();
    });

    const createBtn = screen.getByText('+ Create Listing');
    fireEvent.click(createBtn);

    await waitFor(() => {
      expect(screen.getByText('Create Marketplace Listing')).toBeTruthy();
      expect(screen.getByText('Approve Marketplace Escrow')).toBeTruthy();
      expect(screen.getByText('Deposit & Create Listing')).toBeTruthy();
      expect(screen.getByText('Approve CCT')).toBeTruthy();
    });
  });
});
