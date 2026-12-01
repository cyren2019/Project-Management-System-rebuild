package com.company.biz.contract;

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

@Entity
@Table(name = "contract_change_projects")
public class ContractChangeProject {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "contract_change_id", nullable = false)
    private ContractChange change;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private BusinessProject project;

    @Column(name = "allocation_ratio", nullable = false, precision = 9, scale = 6)
    private BigDecimal allocationRatio;

    public Long getId() {
        return id;
    }

    public ContractChange getChange() {
        return change;
    }

    public void setChange(ContractChange change) {
        this.change = change;
    }

    public BusinessProject getProject() {
        return project;
    }

    public void setProject(BusinessProject project) {
        this.project = project;
    }

    public BigDecimal getAllocationRatio() {
        return allocationRatio;
    }

    public void setAllocationRatio(BigDecimal allocationRatio) {
        this.allocationRatio = allocationRatio;
    }
}
