package com.company.biz.invoice;

import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InvoiceProjectAllocationRepository
    extends JpaRepository<InvoiceProjectAllocation, Long> {

    @EntityGraph(attributePaths = {"project", "project.department", "accountingDepartment"})
    List<InvoiceProjectAllocation> findByInvoiceIdOrderByIdAsc(Long invoiceId);

    void deleteByInvoiceId(Long invoiceId);
}
