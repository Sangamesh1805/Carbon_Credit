import React from "react";
import { describe, it, expect, vi, beforeEach, afterEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import Credits from "../pages/Credits";
import { WalletProvider } from "../context/WalletContext";
import * as creditApi from "../api/creditApi";
import * as walletApi from "../api/walletApi";

vi.mock("../api/creditApi", () => ({
  getCompanyCredits: vi.fn(),
  getCreditTransactions: vi.fn(),
  transferCredits: vi.fn(),
  retireCredits: vi.fn(),
  getCompanySettlements: vi.fn(),
}));

vi.mock("../api/walletApi", () => ({
  getCompanyWallet: vi.fn(),
  requestWalletChallenge: vi.fn(),
  verifyCompanyWallet: vi.fn(),
}));

describe("Credits Page UI & Accounting Workflow", () => {
  const mockWallet = "0x70997970C51812dc3A010C7d01b50e0d17dc79C8";

  const mockCreditsData = {
    balance: 45,
    escrowedBalance: 0,
    totalEarned: 60,
    totalPurchased: 0,
    totalSold: 0,
    totalTransferred: 5,
    totalRetired: 10,
    walletAddress: mockWallet,
    walletVerified: true,
  };

  const mockTxData = {
    content: [
      {
        id: 1,
        transactionType: "ISSUANCE",
        amount: 60,
        status: "COMPLETED",
        blockchainTxHash:
          "0xabc1234567890abcdef1234567890abcdef1234567890abcdef1234567890abcdef",
        settlementId: 10,
        timestamp: "2026-05-01T12:00:00Z",
      },
      {
        id: 2,
        transactionType: "TRANSFER",
        amount: 5,
        status: "COMPLETED",
        blockchainTxHash:
          "0xdef1234567890abcdef1234567890abcdef1234567890abcdef1234567890abcdef",
        counterpartyCompanyId: 2,
        timestamp: "2026-05-02T14:30:00Z",
      },
      {
        id: 3,
        transactionType: "RETIREMENT",
        amount: 10,
        status: "COMPLETED",
        blockchainTxHash:
          "0x9991234567890abcdef1234567890abcdef1234567890abcdef1234567890abcdef",
        settlementId: 12,
        timestamp: "2026-05-03T16:45:00Z",
      },
    ],
    totalPages: 1,
    totalElements: 3,
    number: 0,
  };

  const mockSettlementsData = {
    content: [
      {
        id: 12,
        year: 2026,
        month: 5,
        creditsRequired: 15,
        creditsRetired: 5,
        status: "PARTIALLY_RESOLVED",
      },
    ],
  };

  beforeEach(() => {
    vi.clearAllMocks();

    window.ethereum = {
      request: vi.fn(async ({ method, params }) => {
        if (method === "eth_accounts") return [mockWallet];
        if (method === "eth_chainId") return "0x7a69"; // 31337
        if (method === "eth_call") {
          const data = params?.[0]?.data || "";
          if (data.startsWith("0x70a08231"))
            return `0x${"2d".padStart(64, "0")}`; // balanceOf = 45
          if (data.startsWith("0x313ce567"))
            return `0x${"0".padStart(64, "0")}`; // decimals = 0
        }
        return null;
      }),
      on: vi.fn(),
      removeListener: vi.fn(),
    };

    walletApi.getCompanyWallet.mockResolvedValue({
      companyId: 1,
      companyName: "Solaris Corp",
      walletAddress: mockWallet,
      walletVerified: true,
    });
    creditApi.getCompanyCredits.mockResolvedValue(mockCreditsData);
    creditApi.getCreditTransactions.mockResolvedValue(mockTxData);
    creditApi.getCompanySettlements.mockResolvedValue(mockSettlementsData);
  });

  afterEach(() => {
    delete window.ethereum;
  });

  it("1. Renders credit balances and statistics overview correctly", async () => {
    render(
      <WalletProvider>
        <Credits />
      </WalletProvider>,
    );

    // Check title
    expect(screen.getByText("Carbon Credits (CCT)")).toBeTruthy();

    // Check stats
    await waitFor(() => {
      expect(screen.getByText("45")).toBeTruthy(); // balance
      expect(screen.getByText("60")).toBeTruthy(); // totalEarned
      expect(screen.getByText("5")).toBeTruthy(); // totalTransferred
      expect(screen.getByText("10")).toBeTruthy(); // totalRetired
    });

    // Check Authoritative badge
    expect(screen.getByText("Authoritative")).toBeTruthy();
  });

  it("2. Renders credit transaction history table with badges and amounts", async () => {
    render(
      <WalletProvider>
        <Credits />
      </WalletProvider>,
    );

    await waitFor(() => {
      expect(screen.getByText("ISSUANCE")).toBeTruthy();
      expect(screen.getByText("TRANSFER")).toBeTruthy();
      expect(screen.getByText("RETIREMENT")).toBeTruthy();
      expect(screen.getByText("+60 CCT")).toBeTruthy();
      expect(screen.getByText("-5 CCT")).toBeTruthy();
      expect(screen.getByText("-10 CCT")).toBeTruthy();
    });
  });

  it("3. Switches between Transfer and Retirement tabs", async () => {
    render(
      <WalletProvider>
        <Credits />
      </WalletProvider>,
    );

    // Initially on transfer tab
    expect(screen.getByText("Transfer CCT Credits")).toBeTruthy();
    expect(screen.getByPlaceholderText("0x...")).toBeTruthy();

    // Switch to retire tab
    const retireTabBtn = screen.getByRole("button", {
      name: /Permanent Credit Retirement/i,
    });
    fireEvent.click(retireTabBtn);

    expect(screen.getByText("Permanently Retire CCT Credits")).toBeTruthy();
    expect(screen.getByText(/Tokens Are Permanently Burned/i)).toBeTruthy();
    expect(
      screen.getByText(
        /Deficit settlement resolution is based strictly on retired credits/i,
      ),
    ).toBeTruthy();
  });

  it("4. Populates deficit settlements dropdown for retirement resolution", async () => {
    render(
      <WalletProvider>
        <Credits />
      </WalletProvider>,
    );

    // Switch to retire tab
    fireEvent.click(
      screen.getByRole("button", { name: /Permanent Credit Retirement/i }),
    );

    await waitFor(() => {
      expect(
        screen.getByText(
          /Settlement #12 \(2026\/5\) — Required: 15 CCT, Retired: 5 CCT \[PARTIALLY_RESOLVED\]/i,
        ),
      ).toBeTruthy();
    });
  });

  it("5. Validates transfer form constraints (invalid address, self address, excessive amount)", async () => {
    render(
      <WalletProvider>
        <Credits />
      </WalletProvider>,
    );

    await waitFor(() => {
      expect(screen.getByText("45")).toBeTruthy();
    });

    const recipientInput = screen.getByPlaceholderText("0x...");
    const amountInput = screen.getByPlaceholderText("e.g. 10");
    const submitBtn = screen.getByRole("button", {
      name: /Transfer CCT via MetaMask/i,
    });

    // Invalid Ethereum address
    fireEvent.change(recipientInput, { target: { value: "not-an-address" } });
    fireEvent.change(amountInput, { target: { value: "5" } });
    fireEvent.click(submitBtn);

    await waitFor(() => {
      expect(
        screen.getByText(
          /Please enter a valid Ethereum address for the recipient/i,
        ),
      ).toBeTruthy();
    });

    // Transfer to self
    fireEvent.change(recipientInput, { target: { value: mockWallet } });
    fireEvent.change(amountInput, { target: { value: "5" } });
    fireEvent.click(submitBtn);

    await waitFor(() => {
      expect(
        screen.getByText(/Cannot transfer credits to your own wallet address/i),
      ).toBeTruthy();
    });

    // Amount greater than balance (45)
    fireEvent.change(recipientInput, {
      target: { value: "0x3C44CdDdB6a900fa2b585dd299e03d12FA4293BC" },
    });
    fireEvent.change(amountInput, { target: { value: "100" } });
    fireEvent.click(submitBtn);

    await waitFor(() => {
      expect(screen.getByText(/Insufficient credit balance/i)).toBeTruthy();
    });
  });
});
