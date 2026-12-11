package com.carboncredit.service;

import com.carboncredit.dto.CompanyWalletResponse;
import com.carboncredit.dto.WalletChallengeResponse;
import com.carboncredit.entity.Company;
import com.carboncredit.entity.enums.CompanyStatus;
import com.carboncredit.exception.InvalidWalletVerificationException;
import com.carboncredit.exception.ResourceNotFoundException;
import com.carboncredit.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.web3j.crypto.ECKeyPair;
import org.web3j.crypto.Keys;
import org.web3j.crypto.Sign;
import org.web3j.utils.Numeric;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CompanyWalletVerificationServiceTest {

    @Mock
    private CompanyRepository companyRepository;

    @InjectMocks
    private CompanyWalletVerificationService walletVerificationService;

    private Company company;
    private ECKeyPair ecKeyPair;
    private String walletAddress;

    @BeforeEach
    void setUp() throws Exception {
        company = new Company();
        company.setId(1L);
        company.setName("Eco Innovations Ltd");
        company.setRegistrationNumber("ECO-9999");
        company.setStatus(CompanyStatus.ACTIVE);

        ecKeyPair = Keys.createEcKeyPair();
        walletAddress = Keys.toChecksumAddress("0x" + Keys.getAddress(ecKeyPair));
    }

    private String signMessage(String message, ECKeyPair keyPair) {
        Sign.SignatureData sigData = Sign.signPrefixedMessage(message.getBytes(StandardCharsets.UTF_8), keyPair);
        ByteBuffer bb = ByteBuffer.allocate(65);
        bb.put(sigData.getR());
        bb.put(sigData.getS());
        bb.put(sigData.getV());
        return Numeric.toHexString(bb.array());
    }

    @Test
    @DisplayName("generateChallenge creates non-empty nonce with future expiration and formatted message")
    void testGenerateChallenge_Success() {
        when(companyRepository.findById(1L)).thenReturn(Optional.of(company));
        when(companyRepository.save(any(Company.class))).thenAnswer(i -> i.getArgument(0));

        WalletChallengeResponse response = walletVerificationService.generateChallenge(1L);

        assertNotNull(response);
        assertNotNull(response.getChallenge());
        assertFalse(response.getChallenge().isBlank());
        assertTrue(response.getExpiresAt().isAfter(Instant.now()));
        assertNotNull(response.getMessage());
        assertTrue(response.getMessage().contains("Company: 1"));
        assertTrue(response.getMessage().contains("Challenge: " + response.getChallenge()));
        assertTrue(response.getMessage().contains("This signature does not authorize any blockchain transaction."));

        assertEquals(response.getChallenge(), company.getWalletVerificationNonce());
        assertEquals(response.getExpiresAt(), company.getWalletVerificationExpiresAt());
    }

    @Test
    @DisplayName("generateChallenge replaces any existing challenge")
    void testGenerateChallenge_ReplacesExistingChallenge() {
        company.setWalletVerificationNonce("old-nonce-12345");
        company.setWalletVerificationExpiresAt(Instant.now().minusSeconds(60));

        when(companyRepository.findById(1L)).thenReturn(Optional.of(company));
        when(companyRepository.save(any(Company.class))).thenAnswer(i -> i.getArgument(0));

        WalletChallengeResponse response = walletVerificationService.generateChallenge(1L);

        assertNotEquals("old-nonce-12345", response.getChallenge());
        assertEquals(response.getChallenge(), company.getWalletVerificationNonce());
        assertTrue(response.getExpiresAt().isAfter(Instant.now()));
    }

    @Test
    @DisplayName("verifyWallet succeeds with valid signature and clears challenge")
    void testVerifyWallet_Success() {
        when(companyRepository.findById(1L)).thenReturn(Optional.of(company));
        when(companyRepository.save(any(Company.class))).thenAnswer(i -> i.getArgument(0));
        when(companyRepository.findByWalletAddress(walletAddress)).thenReturn(Optional.empty());

        WalletChallengeResponse challenge = walletVerificationService.generateChallenge(1L);
        String signature = signMessage(challenge.getMessage(), ecKeyPair);

        CompanyWalletResponse verifyResponse = walletVerificationService.verifyWallet(1L, walletAddress, signature);

        assertNotNull(verifyResponse);
        assertEquals(walletAddress, verifyResponse.getWalletAddress());
        assertTrue(verifyResponse.isWalletVerified());

        // Verify nonce and expiration are cleared (single use)
        assertNull(company.getWalletVerificationNonce());
        assertNull(company.getWalletVerificationExpiresAt());
        assertEquals(walletAddress, company.getWalletAddress());
    }

    @Test
    @DisplayName("verifyWallet succeeds when claimed wallet address is in lowercase")
    void testVerifyWallet_CaseInsensitiveNormalization() {
        when(companyRepository.findById(1L)).thenReturn(Optional.of(company));
        when(companyRepository.save(any(Company.class))).thenAnswer(i -> i.getArgument(0));
        when(companyRepository.findByWalletAddress(walletAddress)).thenReturn(Optional.empty());

        WalletChallengeResponse challenge = walletVerificationService.generateChallenge(1L);
        String signature = signMessage(challenge.getMessage(), ecKeyPair);

        String lowercaseAddress = walletAddress.toLowerCase();
        CompanyWalletResponse verifyResponse = walletVerificationService.verifyWallet(1L, lowercaseAddress, signature);

        assertEquals(walletAddress, verifyResponse.getWalletAddress());
        assertTrue(verifyResponse.isWalletVerified());
    }

    @Test
    @DisplayName("verifyWallet allows re-verification of the same wallet")
    void testVerifyWallet_ReverifySameWallet() {
        company.setWalletAddress(walletAddress);

        when(companyRepository.findById(1L)).thenReturn(Optional.of(company));
        when(companyRepository.save(any(Company.class))).thenAnswer(i -> i.getArgument(0));
        when(companyRepository.findByWalletAddress(walletAddress)).thenReturn(Optional.of(company));

        WalletChallengeResponse challenge = walletVerificationService.generateChallenge(1L);
        String signature = signMessage(challenge.getMessage(), ecKeyPair);

        CompanyWalletResponse verifyResponse = walletVerificationService.verifyWallet(1L, walletAddress, signature);

        assertEquals(walletAddress, verifyResponse.getWalletAddress());
        assertTrue(verifyResponse.isWalletVerified());
    }

    @Test
    @DisplayName("verifyWallet fails when no challenge exists")
    void testVerifyWallet_NoActiveChallenge() {
        company.setWalletVerificationNonce(null);
        company.setWalletVerificationExpiresAt(null);

        when(companyRepository.findById(1L)).thenReturn(Optional.of(company));

        InvalidWalletVerificationException ex = assertThrows(
                InvalidWalletVerificationException.class,
                () -> walletVerificationService.verifyWallet(1L, walletAddress, "0x" + "00".repeat(65))
        );
        assertTrue(ex.getMessage().contains("No active wallet verification challenge"));
    }

    @Test
    @DisplayName("verifyWallet fails when challenge is expired")
    void testVerifyWallet_ExpiredChallenge() {
        company.setWalletVerificationNonce("expired-nonce");
        company.setWalletVerificationExpiresAt(Instant.now().minusSeconds(10));

        when(companyRepository.findById(1L)).thenReturn(Optional.of(company));

        InvalidWalletVerificationException ex = assertThrows(
                InvalidWalletVerificationException.class,
                () -> walletVerificationService.verifyWallet(1L, walletAddress, "0x" + "00".repeat(65))
        );
        assertTrue(ex.getMessage().contains("expired"));
    }

    @Test
    @DisplayName("verifyWallet fails when signature was created by a different wallet")
    void testVerifyWallet_WrongSignerMismatch() throws Exception {
        when(companyRepository.findById(1L)).thenReturn(Optional.of(company));

        WalletChallengeResponse challenge = walletVerificationService.generateChallenge(1L);

        // Sign with a different key pair
        ECKeyPair otherKey = Keys.createEcKeyPair();
        String signatureFromOther = signMessage(challenge.getMessage(), otherKey);

        InvalidWalletVerificationException ex = assertThrows(
                InvalidWalletVerificationException.class,
                () -> walletVerificationService.verifyWallet(1L, walletAddress, signatureFromOther)
        );
        assertTrue(ex.getMessage().contains("does not match claimed wallet address"));
    }

    @Test
    @DisplayName("verifyWallet fails when signature is invalid/malformed")
    void testVerifyWallet_MalformedSignature() {
        when(companyRepository.findById(1L)).thenReturn(Optional.of(company));

        walletVerificationService.generateChallenge(1L);

        InvalidWalletVerificationException ex = assertThrows(
                InvalidWalletVerificationException.class,
                () -> walletVerificationService.verifyWallet(1L, walletAddress, "0x1234invalid")
        );
        assertTrue(ex.getMessage().contains("signature"));
    }

    @Test
    @DisplayName("verifyWallet fails when wallet is already verified by another company")
    void testVerifyWallet_WalletAlreadyBelongsToAnotherCompany() {
        Company otherCompany = new Company();
        otherCompany.setId(2L);
        otherCompany.setName("Other Corp");
        otherCompany.setWalletAddress(walletAddress);

        when(companyRepository.findById(1L)).thenReturn(Optional.of(company));
        when(companyRepository.findByWalletAddress(walletAddress)).thenReturn(Optional.of(otherCompany));

        WalletChallengeResponse challenge = walletVerificationService.generateChallenge(1L);
        String signature = signMessage(challenge.getMessage(), ecKeyPair);

        InvalidWalletVerificationException ex = assertThrows(
                InvalidWalletVerificationException.class,
                () -> walletVerificationService.verifyWallet(1L, walletAddress, signature)
        );
        assertTrue(ex.getMessage().contains("already verified for another company"));
    }

    @Test
    @DisplayName("verifyWallet fails when company is not found")
    void testVerifyWallet_CompanyNotFound() {
        when(companyRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> walletVerificationService.verifyWallet(999L, walletAddress, "0x" + "00".repeat(65))
        );
    }
}
