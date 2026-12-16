package com.example.locallens.search;

import org.junit.Test;
import static org.junit.Assert.*;
import java.time.LocalDate;

public class ReceiptEvidenceTest {
    @Test public void receiptFieldsExcludeBalanceAndReference() {
        ReceiptEvidence receipt = ReceiptEvidence.extract("MTN MoMo Receipt\nTransaction ID: 900000\nAmount: GHS 560.25\nBalance: GHS 1200\nTransaction Date: 12/11/2026");
        assertEquals(Long.valueOf(56025), receipt.amountPesewas);
        assertEquals(Long.valueOf(LocalDate.of(2026, 11, 12).toEpochDay()), receipt.transactionEpochDay);
    }

    @Test public void unsupportedOrConflictingEvidenceIsUnknown() {
        assertNull(ReceiptEvidence.extract("MTN MoMo Receipt\nBalance: GHS 900.00\nReference: 987").amountPesewas);
        assertNull(ReceiptEvidence.extract("Store invoice\nAmount: GHS 900.00").amountPesewas);
        assertNull(ReceiptEvidence.extract("Mobile Money Receipt\nAmount: GHS 100\nTransaction Amount: GHS 900").amountPesewas);
        assertNull(ReceiptEvidence.extract("MoMo Receipt\nAmount: GHS 100\nTransaction Date: 31/02/2026").transactionEpochDay);
    }

    @Test public void adjacentLabelValueAndPreciseCurrency() {
        ReceiptEvidence receipt = ReceiptEvidence.extract("MoMo transaction successful\nAmount sent:\nGH₵ 1,234.56\nTransaction Date:\n2026-11-04 12:15 PM");
        assertEquals(Long.valueOf(123456), receipt.amountPesewas);
        assertEquals(Long.valueOf(LocalDate.of(2026, 11, 4).toEpochDay()), receipt.transactionEpochDay);
        assertNull(ReceiptEvidence.toPesewas("1,23"));
        assertNull(ReceiptEvidence.toPesewas("5.123"));
    }
}
