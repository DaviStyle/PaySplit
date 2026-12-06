package com.paysplit.allocation;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** One execution of a user's rules for one pay cycle. Unique (user, cycle): a cycle can never be split twice. */
@Entity
@Table(name = "split_runs")
public class SplitRun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private Long userId;
    @Column(nullable = false, length = 7)
    private String cycleKey;
    @Enumerated(EnumType.STRING)
    @Column(name = "trigger_type", nullable = false)
    private SplitTrigger trigger;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SplitRunStatus status;
    @Column(nullable = false, length = 3)
    private String currency;
    @Column(nullable = false)
    private long incomeAmount;
    @Column(nullable = false)
    private long availableAmount;
    @Column(nullable = false)
    private long allocatedAmount;
    @Column(nullable = false)
    private long remainderAmount;
    @Column(nullable = false)
    private Instant createdAt;
    private Instant completedAt;

    @OneToMany(mappedBy = "splitRun", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @OrderBy("priority asc, id asc")
    private List<SplitRunItem> items = new ArrayList<>();

    protected SplitRun() {
    }

    public SplitRun(Long userId, String cycleKey, SplitTrigger trigger, String currency, long incomeAmount,
                    long availableAmount, Instant now) {
        this.userId = userId;
        this.cycleKey = cycleKey;
        this.trigger = trigger;
        this.currency = currency;
        this.incomeAmount = incomeAmount;
        this.availableAmount = availableAmount;
        this.status = SplitRunStatus.COMPLETED;
        this.createdAt = now;
    }

    void addItem(SplitRunItem item) {
        items.add(item);
        item.setSplitRun(this);
    }

    void complete(long allocated, long remainder, boolean partial, Instant now) {
        this.allocatedAmount = allocated;
        this.remainderAmount = remainder;
        this.status = partial ? SplitRunStatus.PARTIAL : SplitRunStatus.COMPLETED;
        this.completedAt = now;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getCycleKey() { return cycleKey; }
    public SplitTrigger getTrigger() { return trigger; }
    public SplitRunStatus getStatus() { return status; }
    public String getCurrency() { return currency; }
    public long getIncomeAmount() { return incomeAmount; }
    public long getAvailableAmount() { return availableAmount; }
    public long getAllocatedAmount() { return allocatedAmount; }
    public long getRemainderAmount() { return remainderAmount; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getCompletedAt() { return completedAt; }
    public List<SplitRunItem> getItems() { return items; }
}
