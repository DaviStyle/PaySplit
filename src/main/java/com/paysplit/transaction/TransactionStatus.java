package com.paysplit.transaction;

/** Normalised status shown to users: pending / success / failed / retrying (+ reversed after a failed payout). */
public enum TransactionStatus { PENDING, SUCCESS, FAILED, RETRYING, REVERSED }
