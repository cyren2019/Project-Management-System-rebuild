package com.company.biz.invoice;

import com.company.biz.department.Department;
import com.company.biz.project.BusinessProject;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "invoice_project_allocations")
public class InvoiceProjectAllocation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "invoice_id", nullable = false)
    private Invoice invoice;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private BusinessProject project;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "accounting_department_id", nullable = false)
    private Department accountingDepartment;

    @Column(name = "allocated_net_amount", nullable = false, precision = 18, scale = 2)
    private BigDecimal allocatedNetAmount;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public Long getId() {
        return id;
    }

    public Invoice getInvoice() {
        return invoice;
    }

    public void setInvoice(Invoice invoice) {
        this.invoice = invoice;
    }

    public BusinessProject getProject() {
        return project;
    }

    public void setProject(BusinessProject project) {
        this.project = project;
    }

    public Department getAccountingDepartment() {
        return accountingDepartment;
    }

    public void setAccountingDepartment(Department accountingDepartment) {
        this.accountingDepartment = accountingDepartment;
    }

    public BigDecimal getAllocatedNetAmount() {
        return allocatedNetAmount;
    }

    public void setAllocatedNetAmount(BigDecimal allocatedNetAmount) {
        this.allocatedNetAmount = allocatedNetAmount;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
