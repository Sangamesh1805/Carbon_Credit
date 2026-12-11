import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { BrowserRouter } from 'react-router-dom';
import Login from '../pages/Login';
import CompanyDashboard from '../pages/CompanyDashboard';
import Emissions from '../pages/Emissions';
import Settlements from '../pages/Settlements';
import Transactions from '../pages/Transactions';
import { WalletProvider } from '../context/WalletContext';

// Mock APIs
vi.mock('../api/companyApi', () => ({
  loginUser: vi.fn(),
  getCompanyEmissionsSummary: vi.fn(),
  getCompanyEmissionReadings: vi.fn(),
  getCompanyDevices: vi.fn(),
  getCompanySettlements: vi.fn(),
  getCompanySettlement: vi.fn(),
  getCompanyProfile: vi.fn(),
}));

vi.mock('../api/creditApi', () => ({
  getCompanyCredits: vi.fn(),
  getCreditTransactions: vi.fn(),
  getCompanySettlements: vi.fn(),
}));

vi.mock('../api/walletApi', () => ({
  getCompanyWallet: vi.fn(),
  requestWalletChallenge: vi.fn(),
  verifyCompanyWallet: vi.fn(),
}));

// Mock localStorage
const localStorageMock = (() => {
  let store = {};
  return {
    getItem: vi.fn((key) => store[key] || null),
    setItem: vi.fn((key, value) => {
      store[key] = String(value);
    }),
    removeItem: vi.fn((key) => {
      delete store[key];
    }),
    clear: vi.fn(() => {
      store = {};
    }),
  };
})();
Object.defineProperty(window, 'localStorage', { value: localStorageMock, writable: true });

import * as companyApi from '../api/companyApi';
import * as creditApi from '../api/creditApi';
import * as walletApi from '../api/walletApi';

describe('Phase 12 — Company Pages & Workflows', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    window.localStorage.clear();

    walletApi.getCompanyWallet.mockResolvedValue({
      companyId: 1,
      companyName: 'EcoTech Global',
      registrationNumber: 'REG-12345',
      walletAddress: '0x70997970C51812dc3A010C7d01b50e0d17dc79C8',
      walletVerified: true,
    });

    creditApi.getCompanyCredits.mockResolvedValue({
      balance: 150,
      escrowedBalance: 0,
      totalEarned: 200,
      totalPurchased: 50,
      totalSold: 20,
      totalTransferred: 30,
      totalRetired: 50,
      walletAddress: '0x70997970C51812dc3A010C7d01b50e0d17dc79C8',
      walletVerified: true,
    });

    creditApi.getCompanySettlements.mockResolvedValue({
      content: [
        {
          id: 10,
          year: 2026,
          month: 9,
          emissionLimit: 500.0,
          verifiedEmission: 350.0,
          surplus: 150.0,
          deficit: 0.0,
          creditsIssued: 150,
          creditsRequired: 0,
          creditsRetired: 0,
          status: 'SURPLUS',
        },
      ],
      totalPages: 1,
      totalElements: 1,
    });

    companyApi.getCompanyEmissionsSummary.mockResolvedValue({
      year: 2026,
      month: 9,
      verifiedTonnes: 350.0,
      limitTonnes: 500.0,
      remainingAllowanceTonnes: 150.0,
      deficitTonnes: 0.0,
      hasLimit: true,
      deficit: false,
      validCount: 25,
      invalidCount: 1,
      duplicateCount: 2,
      suspiciousCount: 0,
      totalReadingsThisMonth: 28,
      latestReading: {
        id: 101,
        deviceId: 'GT-DEV-001',
        deviceName: 'Main Stack Sensor',
        co2Ppm: 412.5,
        flowRate: 100.0,
        estimatedKgCo2: 12500.0,
        timestamp: '2026-09-07T12:00:00Z',
        validationStatus: 'VALID',
        validationReason: 'Verified normal',
      },
    });

    companyApi.getCompanyDevices.mockResolvedValue([
      {
        id: 1,
        deviceId: 'GT-DEV-001',
        name: 'Main Stack Sensor',
        flowRate: 100.0,
        status: 'ACTIVE',
        healthStatus: 'ONLINE',
        lastSeenAt: '2026-09-07T12:00:00Z',
      },
    ]);

    companyApi.getCompanyEmissionReadings.mockResolvedValue({
      content: [
        {
          id: 101,
          deviceId: 'GT-DEV-001',
          deviceName: 'Main Stack Sensor',
          co2Ppm: 412.5,
          flowRate: 100.0,
          estimatedKgCo2: 12500.0,
          timestamp: '2026-09-07T12:00:00Z',
          validationStatus: 'VALID',
          validationReason: 'Verified normal',
        },
      ],
      totalPages: 1,
      totalElements: 1,
    });

    creditApi.getCreditTransactions.mockResolvedValue({
      content: [
        {
          id: 1,
          transactionType: 'ISSUANCE',
          amount: 150,
          status: 'COMPLETED',
          timestamp: '2026-09-07T10:00:00Z',
          txHash: '0x1234567890abcdef1234567890abcdef1234567890abcdef1234567890abcdef',
          settlementId: 10,
        },
      ],
      totalPages: 1,
      totalElements: 1,
    });
  });

  it('1. Login Page: Renders inputs and preset accounts', async () => {
    render(
      <BrowserRouter>
        <Login />
      </BrowserRouter>
    );

    expect(screen.getByText('Carbon Credit Platform')).toBeTruthy();
    expect(screen.getByPlaceholderText('user@company.com')).toBeTruthy();
    expect(screen.getByPlaceholderText('••••••••')).toBeTruthy();
    expect(screen.getByRole('button', { name: /Sign In/i })).toBeTruthy();
    expect(screen.getByText('👑 Admin Demo')).toBeTruthy();
    expect(screen.getByText('🏢 Company Demo')).toBeTruthy();

    // Click demo account
    fireEvent.click(screen.getByText('👑 Admin Demo'));
    expect(screen.getByDisplayValue('admin@platform.com')).toBeTruthy();
  });

  it('2. Company Dashboard: Renders KPI metrics, latest reading, and devices', async () => {
    render(
      <BrowserRouter>
        <WalletProvider>
          <CompanyDashboard />
        </WalletProvider>
      </BrowserRouter>
    );

    await waitFor(() => {
      expect(screen.getByText('350.00')).toBeTruthy(); // Verified tonnes
      expect(screen.getByText('150.00')).toBeTruthy(); // Remaining allowance
      expect(screen.getByText('150')).toBeTruthy(); // Available CCT
      expect(screen.getByText('GT-DEV-001')).toBeTruthy(); // Device ID
      expect(screen.getByText(/Compliance Standing: Clean/i)).toBeTruthy();
    });
  });

  it('3. Emissions Page: Displays invariant warning, summary, and readings log', async () => {
    render(
      <BrowserRouter>
        <Emissions />
      </BrowserRouter>
    );

    expect(screen.getByText('Emissions Telemetry')).toBeTruthy();
    expect(
      screen.getByText(/Missing telemetry readings are/i)
    ).toBeTruthy();

    await waitFor(() => {
      expect(screen.getByText('12500.00 kg')).toBeTruthy();
      expect(screen.getByText('GT-DEV-001')).toBeTruthy();
      expect(screen.getByText('412.50 ppm')).toBeTruthy();
    });
  });

  it('4. Settlements Page: Displays surplus/deficit rules and history table', async () => {
    companyApi.getCompanySettlements.mockResolvedValue({
      content: [
        {
          id: 10,
          year: 2026,
          month: 9,
          emissionLimit: 500.0,
          verifiedEmission: 350.0,
          surplus: 150.0,
          deficit: 0.0,
          creditsIssued: 150,
          creditsRequired: 0,
          status: 'SURPLUS',
        },
      ],
      totalPages: 1,
      totalElements: 1,
    });

    render(
      <BrowserRouter>
        <Settlements />
      </BrowserRouter>
    );

    expect(screen.getByText('Settlement Records')).toBeTruthy();
    expect(screen.getByText(/Surplus Issuance Rule: floor\(surplus\)/i)).toBeTruthy();
    expect(screen.getByText(/Deficit Resolution Rule: ceil\(deficit\)/i)).toBeTruthy();

    await waitFor(() => {
      expect(screen.getByText('2026/09')).toBeTruthy();
      expect(screen.getByText('+150')).toBeTruthy();
    });
  });

  it('5. Transactions Page: Displays credit audit ledger and Etherscan link', async () => {
    render(
      <BrowserRouter>
        <Transactions />
      </BrowserRouter>
    );

    expect(screen.getByText('Credit Ledger & Transactions')).toBeTruthy();

    await waitFor(() => {
      expect(screen.getByText(/\+150/)).toBeTruthy();
      expect(screen.getByText('#10')).toBeTruthy();
      const link = screen.getByRole('link', { name: /0x123456/i });
      expect(link).toBeTruthy();
      expect(link.getAttribute('href')).toContain('sepolia.etherscan.io');
    });
  });
});
