package com.paysplit.splitrule;

/** Only ACTIVE rules run. DRAFT is allowed before KYC; activating requires KYC approval. */
public enum SplitRuleStatus { DRAFT, ACTIVE, PAUSED }
