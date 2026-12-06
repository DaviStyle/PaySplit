package com.paysplit.allocation;

import jakarta.persistence.*;

@Entity
@Table(name = "split_run_items")
public class SplitRunItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "split_run_id", nullable = false)
    private SplitRun splitRun;
    @Column(nullable = false)
    private Long ruleId;
    @Column(nullable = false)
    private String ruleName;
    @Column(nullable = false)
    private String destinationType;
    @Column(nullable = false)
    private Long destinationId;
    @Column(nullable = false)
    private int priority;
    @Column(nullable = false)
    private long requestedAmount;
    @Column(nullable = false)
    private long allocatedAmount;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AllocationOutcome outcome;
    private Long payoutId;

    protected SplitRunItem() {
    }

    SplitRunItem(AllocationItem i, AllocationOutcome outcome, long allocated) {
        this.ruleId = i.splitRuleId();
        this.ruleName = i.ruleName();
        this.destinationType = i.destinationType();
        this.destinationId = i.destinationId();
        this.priority = i.priority();
        this.requestedAmount = i.requestedAmount();
        this.allocatedAmount = allocated;
        this.outcome = outcome;
    }

    void setSplitRun(SplitRun run) { this.splitRun = run; }

    void setPayoutId(Long payoutId) { this.payoutId = payoutId; }

    public Long getId() { return id; }
    public Long getRuleId() { return ruleId; }
    public String getRuleName() { return ruleName; }
    public String getDestinationType() { return destinationType; }
    public Long getDestinationId() { return destinationId; }
    public int getPriority() { return priority; }
    public long getRequestedAmount() { return requestedAmount; }
    public long getAllocatedAmount() { return allocatedAmount; }
    public AllocationOutcome getOutcome() { return outcome; }
    public Long getPayoutId() { return payoutId; }
}
