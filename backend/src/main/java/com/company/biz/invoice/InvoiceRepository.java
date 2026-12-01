package com.company.biz.invoice;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface InvoiceRepository
    extends JpaRepository<Invoice, Long>, JpaSpecificationExecutor<Invoice> {

    @EntityGraph(attributePaths = {
        "contract",
        "contract.department",
        "contract.counterparty",
        "originalInvoice",
        "confirmedBy",
        "voidedBy",
        "allocations",
        "allocations.project",
        "allocations.accountingDepartment"
    })
    @Query("select i from Invoice i where i.id = :id")
    Optional<Invoice> findDetailedById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Invoice i where i.id = :id")
    Optional<Invoice> findForUpdateById(Long id);

    @EntityGraph(attributePaths = {
        "contract",
        "contract.department",
        "contract.counterparty",
        "originalInvoice",
        "confirmedBy",
        "voidedBy"
    })
    @Override
    Page<Invoice> findAll(Specification<Invoice> specification, Pageable pageable);

    @EntityGraph(attributePaths = {
        "contract",
        "contract.department",
        "contract.counterparty",
        "originalInvoice",
        "confirmedBy",
        "voidedBy",
        "allocations",
        "allocations.project",
        "allocations.accountingDepartment"
    })
    @Query("select i from Invoice i where i.id in :ids")
    List<Invoice> findAllDetailedByIdIn(@Param("ids") Collection<Long> ids);

    Optional<Invoice> findByInvoiceCodeIgnoreCaseAndInvoiceNoIgnoreCase(
        String invoiceCode,
        String invoiceNo
    );

    @EntityGraph(attributePaths = {
        "allocations",
        "allocations.project",
        "allocations.accountingDepartment"
    })
    List<Invoice> findByOriginalInvoiceIdAndKindAndStatusOrderByCreatedAtAsc(
        Long originalInvoiceId,
        InvoiceKind kind,
        InvoiceStatus status
    );

    boolean existsByOriginalInvoiceIdAndKindAndStatus(
        Long originalInvoiceId,
        InvoiceKind kind,
        InvoiceStatus status
    );

    @Modifying
    @Transactional
    @Query("delete from Invoice i where i.originalInvoice is not null")
    int deleteRedInvoices();

    @Modifying
    @Transactional
    @Query("delete from Invoice i where i.originalInvoice is null")
    int deleteNormalInvoices();
}
