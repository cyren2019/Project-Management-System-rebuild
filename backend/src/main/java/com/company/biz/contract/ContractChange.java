package com.company.biz.contract;

import com.company.biz.user.UserAccount;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Table(name = "contract_changes")
public class ContractChange {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "change_no", nullable = false, unique = true, length = 32)
    private String changeNo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "contract_id", nullable = false)
    private Contract contract;

    @Column(name = "amount_gross_delta", nullable = false, precision = 18, scale = 2)
    private BigDecimal amountGrossDelta = BigDecimal.ZERO;

    @Column(name = "amount_tax_delta", nullable = false, precision = 18, scale = 2)
    private BigDecimal amountTaxDelta = BigDecimal.ZERO;

    @Column(name = "amount_net_delta", nullable = false, precision = 18, scale = 2)
    private BigDecimal amountNetDelta = BigDecimal.ZERO;

    @Column(nullable = false, columnDefinition = "text")
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ContractChangeStatus status = ContractChangeStatus.DRAFT;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approved_by")
    private UserAccount approvedBy;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rejected_by")
    private UserAccount rejectedBy;

    @Column(name = "rejected_at")
    private Instant rejectedAt;

    @Column(name = "rejection_reason", columnDefinition = "text")
    private String rejectionReason;

    @Version
    @Column(nullable = false)
    private int version;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @OneToMany(mappedBy = "change", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<ContractChangeProject> projectAllocations = new LinkedHashSet<>();

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getChangeNo() {
        return changeNo;
    }

    public void setChangeNo(String changeNo) {
        this.changeNo = changeNo;
    }

    public Contract getContract() {
        return contract;
    }

    public void setContract(Contract contract) {
        this.contract = contract;
    }

    public BigDecimal getAmountGrossDelta() {
        return amountGrossDelta;
    }

    public void setAmountGrossDelta(BigDecimal amountGrossDelta) {
        this.amountGrossDelta = amountGrossDelta;
    }

    public BigDecimal getAmountTaxDelta() {
        return amountTaxDelta;
    }

    public void setAmountTaxDelta(BigDecimal amountTaxDelta) {
        this.amountTaxDelta = amountTaxDelta;
    }

    public BigDecimal getAmountNetDelta() {
        return amountNetDelta;
    }

    public void setAmountNetDelta(BigDecimal amountNetDelta) {
        this.amountNetDelta = amountNetDelta;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public ContractChangeStatus getStatus() {
        return status;
    }

    public void setStatus(ContractChangeStatus status) {
        this.status = status;
    }

    public UserAccount getApprovedBy() {
        return approvedBy;
    }

    public void setApprovedBy(UserAccount approvedBy) {
        this.approvedBy = approvedBy;
    }

    public Instant getApprovedAt() {
        return approvedAt;
    }

    public void setApprovedAt(Instant approvedAt) {
        this.approvedAt = approvedAt;
    }

    public UserAccount getRejectedBy() {
        return rejectedBy;
    }

    public void setRejectedBy(UserAccount rejectedBy) {
        this.rejectedBy = rejectedBy;
    }

    public Instant getRejectedAt() {
        return rejectedAt;
    }

    public void setRejectedAt(Instant rejectedAt) {
        this.rejectedAt = rejectedAt;
    }

    public String getRejectionReason() {
        return rejectionReason;
    }

    public void setRejectionReason(String rejectionReason) {
        this.rejectionReason = rejectionReason;
    }

    public int getVersion() {
        return version;
    }

    public Long getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(Long createdBy) {
        this.createdBy = createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Set<ContractChangeProject> getProjectAllocations() {
        return projectAllocations;
    }

    public void replaceProjectAllocations(Set<ContractChangeProject> allocations) {
        projectAllocations.clear();
        allocations.forEach(allocation -> allocation.setChange(this));
        projectAllocations.addAll(allocations);
    }
}
