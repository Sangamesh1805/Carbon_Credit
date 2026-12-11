import React from 'react';
import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { render, screen, act, fireEvent, waitFor } from '@testing-library/react';
import { WalletProvider, useWallet, CONNECTION_STATUS, VERIFICATION_STATUS } from '../context/WalletContext';
import * as walletApi from '../api/walletApi';

// Mock the wallet API
vi.mock('../api/walletApi', () => ({
  getCompanyWallet: vi.fn(),
  requestWalletChallenge: vi.fn(),
  verifyCompanyWallet: vi.fn(),
}));

// Test consumer component
function TestConsumer() {
  const {
    hasMetaMask,
    connectedAddress,
    currentChainId,
    targetChainId,
    connectionStatus,
    verifiedWalletAddress,
    isWalletVerified,
    verificationStatus,
    errorMessage,
    successMessage,
    formatAddress,
    connectWallet,
    disconnectWallet,
    switchNetwork,
    verifyWallet,
  } = useWallet();

  return (
    <div>
      <div data-testid="has-metamask">{String(hasMetaMask)}</div>
      <div data-testid="connected-address">{connectedAddress || 'none'}</div>
      <div data-testid="formatted-address">{formatAddress(connectedAddress)}</div>
      <div data-testid="chain-id">{String(currentChainId)}</div>
      <div data-testid="target-chain-id">{String(targetChainId)}</div>
      <div data-testid="connection-status">{connectionStatus}</div>
      <div data-testid="verified-address">{verifiedWalletAddress || 'none'}</div>
      <div data-testid="is-verified">{String(isWalletVerified)}</div>
      <div data-testid="verification-status">{verificationStatus}</div>
      <div data-testid="error-message">{errorMessage || 'none'}</div>
      <div data-testid="success-message">{successMessage || 'none'}</div>

      <button onClick={connectWallet} data-testid="connect-btn">Connect</button>
      <button onClick={disconnectWallet} data-testid="disconnect-btn">Disconnect</button>
      <button onClick={switchNetwork} data-testid="switch-btn">Switch Network</button>
      <button onClick={verifyWallet} data-testid="verify-btn">Verify</button>
    </div>
  );
}

describe('WalletContext & MetaMask Foundation', () => {
  const mockAddressA = '0x70997970C51812dc3A010C7d01b50e0d17dc79C8';
  const mockAddressB = '0x3C44CdDdB6a900fa2b585dd299e03d12FA4293BC';

  beforeEach(() => {
    vi.clearAllMocks();
    walletApi.getCompanyWallet.mockResolvedValue({
      companyId: 1,
      companyName: 'CleanTech Ltd',
      registrationNumber: 'CT-101',
      walletAddress: null,
      walletVerified: false,
    });
  });

  afterEach(() => {
    delete window.ethereum;
  });

  it('1. Handles absence of MetaMask gracefully', async () => {
    delete window.ethereum;

    render(
      <WalletProvider>
        <TestConsumer />
      </WalletProvider>
    );

    expect(screen.getByTestId('has-metamask').textContent).toBe('false');
    expect(screen.getByTestId('connection-status').textContent).toBe(CONNECTION_STATUS.DISCONNECTED);

    // Attempting to connect shows informative error
    fireEvent.click(screen.getByTestId('connect-btn'));
    expect(screen.getByTestId('error-message').textContent).toContain('MetaMask is not installed');
  });

  it('2. Detects MetaMask and connects wallet to target network (31337)', async () => {
    const listeners = {};
    window.ethereum = {
      request: vi.fn(async ({ method }) => {
        if (method === 'eth_accounts') return [];
        if (method === 'eth_chainId') return '0x7a69'; // 31337
        if (method === 'eth_requestAccounts') return [mockAddressA];
        return null;
      }),
      on: vi.fn((event, cb) => {
        listeners[event] = cb;
      }),
      removeListener: vi.fn(),
    };

    render(
      <WalletProvider>
        <TestConsumer />
      </WalletProvider>
    );

    await waitFor(() => {
      expect(screen.getByTestId('has-metamask').textContent).toBe('true');
      expect(screen.getByTestId('connection-status').textContent).toBe(CONNECTION_STATUS.READY);
    });

    // Connect wallet
    await act(async () => {
      fireEvent.click(screen.getByTestId('connect-btn'));
    });

    await waitFor(() => {
      expect(screen.getByTestId('connected-address').textContent).toBe(mockAddressA);
      expect(screen.getByTestId('formatted-address').textContent).toBe('0x7099...79C8');
      expect(screen.getByTestId('connection-status').textContent).toBe(CONNECTION_STATUS.CONNECTED);
    });
  });

  it('3. Detects WRONG_NETWORK when connected to unsupported chain', async () => {
    window.ethereum = {
      request: vi.fn(async ({ method }) => {
        if (method === 'eth_accounts') return [mockAddressA];
        if (method === 'eth_chainId') return '0x1'; // Ethereum Mainnet (1 != 31337)
        return null;
      }),
      on: vi.fn(),
      removeListener: vi.fn(),
    };

    render(
      <WalletProvider>
        <TestConsumer />
      </WalletProvider>
    );

    await waitFor(() => {
      expect(screen.getByTestId('connection-status').textContent).toBe(CONNECTION_STATUS.WRONG_NETWORK);
    });
  });

  it('4. Detects ACCOUNT_MISMATCH when connected account differs from company verified wallet', async () => {
    // Company already has verified wallet B
    walletApi.getCompanyWallet.mockResolvedValue({
      companyId: 1,
      companyName: 'CleanTech Ltd',
      registrationNumber: 'CT-101',
      walletAddress: mockAddressB,
      walletVerified: true,
    });

    // But user connects wallet A
    window.ethereum = {
      request: vi.fn(async ({ method }) => {
        if (method === 'eth_accounts') return [mockAddressA];
        if (method === 'eth_chainId') return '0x7a69'; // 31337
        return null;
      }),
      on: vi.fn(),
      removeListener: vi.fn(),
    };

    render(
      <WalletProvider>
        <TestConsumer />
      </WalletProvider>
    );

    await waitFor(() => {
      expect(screen.getByTestId('is-verified').textContent).toBe('true');
      expect(screen.getByTestId('verified-address').textContent).toBe(mockAddressB);
      expect(screen.getByTestId('connection-status').textContent).toBe(CONNECTION_STATUS.ACCOUNT_MISMATCH);
    });
  });

  it('5. Handles user rejection of wallet connection cleanly', async () => {
    window.ethereum = {
      request: vi.fn(async ({ method }) => {
        if (method === 'eth_accounts') return [];
        if (method === 'eth_chainId') return '0x7a69';
        if (method === 'eth_requestAccounts') {
          const err = new Error('User rejected the request');
          err.code = 4001;
          throw err;
        }
        return null;
      }),
      on: vi.fn(),
      removeListener: vi.fn(),
    };

    render(
      <WalletProvider>
        <TestConsumer />
      </WalletProvider>
    );

    await act(async () => {
      fireEvent.click(screen.getByTestId('connect-btn'));
    });

    expect(screen.getByTestId('error-message').textContent).toBe('Wallet connection was cancelled.');
    expect(screen.getByTestId('connection-status').textContent).toBe(CONNECTION_STATUS.READY);
  });

  it('6. Executes full verification flow: challenge -> sign -> verify -> confirmed', async () => {
    walletApi.requestWalletChallenge.mockResolvedValue({
      challenge: 'abcdef1234567890',
      expiresAt: '2026-09-07T15:00:00Z',
      message: 'Carbon Credit Platform wallet verification\n\nCompany: 1\nChallenge: abcdef1234567890',
    });

    walletApi.verifyCompanyWallet.mockResolvedValue({
      companyId: 1,
      companyName: 'CleanTech Ltd',
      walletAddress: mockAddressA,
      walletVerified: true,
    });

    window.ethereum = {
      request: vi.fn(async ({ method, params }) => {
        if (method === 'eth_accounts') return [mockAddressA];
        if (method === 'eth_chainId') return '0x7a69';
        if (method === 'personal_sign') return '0x' + '11'.repeat(65);
        return null;
      }),
      on: vi.fn(),
      removeListener: vi.fn(),
    };

    render(
      <WalletProvider>
        <TestConsumer />
      </WalletProvider>
    );

    await waitFor(() => {
      expect(screen.getByTestId('connected-address').textContent).toBe(mockAddressA);
    });

    await act(async () => {
      fireEvent.click(screen.getByTestId('verify-btn'));
    });

    await waitFor(() => {
      expect(screen.getByTestId('verification-status').textContent).toBe(VERIFICATION_STATUS.CONFIRMED);
    });

    expect(walletApi.requestWalletChallenge).toHaveBeenCalledTimes(1);
    expect(walletApi.verifyCompanyWallet).toHaveBeenCalledTimes(1);
    expect(screen.getByTestId('success-message').textContent).toContain('Wallet successfully verified');
  });

  it('7. Handles user rejection of personal signature gracefully', async () => {
    walletApi.requestWalletChallenge.mockResolvedValue({
      challenge: 'abcdef1234567890',
      expiresAt: '2026-09-07T15:00:00Z',
      message: 'Sign this',
    });

    window.ethereum = {
      request: vi.fn(async ({ method }) => {
        if (method === 'eth_accounts') return [mockAddressA];
        if (method === 'eth_chainId') return '0x7a69';
        if (method === 'personal_sign') {
          const err = new Error('User denied message signature');
          err.code = 4001;
          throw err;
        }
        return null;
      }),
      on: vi.fn(),
      removeListener: vi.fn(),
    };

    render(
      <WalletProvider>
        <TestConsumer />
      </WalletProvider>
    );

    await waitFor(() => {
      expect(screen.getByTestId('connected-address').textContent).toBe(mockAddressA);
    });

    await act(async () => {
      fireEvent.click(screen.getByTestId('verify-btn'));
    });

    await waitFor(() => {
      expect(screen.getByTestId('verification-status').textContent).toBe(VERIFICATION_STATUS.FAILED);
      expect(screen.getByTestId('error-message').textContent).toBe('Wallet verification was cancelled.');
    });

    expect(walletApi.verifyCompanyWallet).not.toHaveBeenCalled();
  });
});
