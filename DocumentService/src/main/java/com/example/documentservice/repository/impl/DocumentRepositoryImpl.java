package com.example.documentservice.repository.impl;

import com.example.documentservice.entity.Document;
import com.example.documentservice.enums.DocumentStatus;
import com.example.documentservice.repository.DocumentRepositoryCustom;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import javax.persistence.TypedQuery;
import javax.persistence.criteria.CriteriaBuilder;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Order;
import javax.persistence.criteria.Path;
import javax.persistence.criteria.Predicate;
import javax.persistence.criteria.Root;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@RequiredArgsConstructor
public class DocumentRepositoryImpl implements DocumentRepositoryCustom {

    @PersistenceContext
    private final EntityManager entityManager;

    @Override
    public Page<Document> searchDocuments(
            DocumentStatus status,
            String author,
            LocalDateTime startDate,
            LocalDateTime endDate,
            boolean filterByCreationDate,
            Pageable pageable) {

        CriteriaBuilder cb = entityManager.getCriteriaBuilder();

        Long total = getTotalCount(cb, status, author, startDate, endDate, filterByCreationDate);

        List<Document> result = getResultList(cb, status, author, startDate, endDate, filterByCreationDate, pageable);

        return new PageImpl<>(result, pageable, total);
    }

    private Long getTotalCount(
            CriteriaBuilder cb,
            DocumentStatus status,
            String author,
            LocalDateTime startDate,
            LocalDateTime endDate,
            boolean filterByCreationDate) {

        CriteriaQuery<Long> countQuery = cb.createQuery(Long.class);
        Root<Document> root = countQuery.from(Document.class);
        countQuery.select(cb.count(root));
        countQuery.where(buildPredicates(cb, root, status, author, startDate, endDate, filterByCreationDate));

        return entityManager.createQuery(countQuery).getSingleResult();
    }

    private List<Document> getResultList(
            CriteriaBuilder cb,
            DocumentStatus status,
            String author,
            LocalDateTime startDate,
            LocalDateTime endDate,
            boolean filterByCreationDate,
            Pageable pageable) {

        CriteriaQuery<Document> query = cb.createQuery(Document.class);
        Root<Document> root = query.from(Document.class);

        query.where(buildPredicates(cb, root, status, author, startDate, endDate, filterByCreationDate));
        applySorting(cb, query, root, pageable.getSort());

        TypedQuery<Document> typedQuery = entityManager.createQuery(query);
        typedQuery.setFirstResult((int) pageable.getOffset());
        typedQuery.setMaxResults(pageable.getPageSize());

        return typedQuery.getResultList();
    }

    private Predicate[] buildPredicates(
            CriteriaBuilder cb,
            Root<Document> root,
            DocumentStatus status,
            String author,
            LocalDateTime startDate,
            LocalDateTime endDate,
            boolean filterByCreationDate) {

        List<Predicate> predicates = new ArrayList<>();

        if (status != null) {
            predicates.add(cb.equal(root.get("status"), status));
        }

        if (author != null && !author.isBlank()) {
            predicates.add(cb.equal(root.get("author"), author));
        }

        if (startDate != null && endDate != null) {
            Path<LocalDateTime> dateField = filterByCreationDate
                    ? root.get("createdAt")
                    : root.get("updatedAt");
            predicates.add(cb.between(dateField, startDate, endDate));
        }

        return predicates.toArray(new Predicate[0]);
    }

    private void applySorting(
            CriteriaBuilder cb,
            CriteriaQuery<Document> query,
            Root<Document> root,
            Sort sort) {

        if (sort.isSorted()) {
            List<Order> orders = new ArrayList<>();
            sort.forEach(order -> {
                if (order.isAscending()) {
                    orders.add(cb.asc(root.get(order.getProperty())));
                } else {
                    orders.add(cb.desc(root.get(order.getProperty())));
                }
            });
            query.orderBy(orders);
        } else {
            query.orderBy(cb.desc(root.get("createdAt")));
        }
    }
}
