package com.trustgraph.transaction;

import com.trustgraph.entity.Transaction;

public record TransferOutcome(Transaction transaction, boolean duplicate) {}
