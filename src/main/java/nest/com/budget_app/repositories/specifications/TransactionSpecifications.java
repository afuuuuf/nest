package nest.com.budget_app.repositories.specifications;

import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import nest.com.budget_app.dtos.TransactionFilter;
import nest.com.budget_app.entities.Transaction;
import nest.com.budget_app.enums.Category;
import nest.com.budget_app.enums.TransactionFlow;
import org.springframework.data.jpa.domain.Specification;

public final class TransactionSpecifications {

  private static final String USER_KEY = "user";
  private static final String ID_KEY = "id";
  private static final String CREATED_AT_KEY = "createdAt";
  private static final String DELETED_AT_KEY = "deletedAt";
  private static final String TRANSACTION_FLOW_KEY = "transactionFlow";
  private static final String CATEGORY_KEY = "category";
  private static final String DESCRIPTION_KEY = "description";

  private TransactionSpecifications() {}

  public static Specification<Transaction> forUser(UUID userId) {
    return (root, query, cb) -> cb.equal(root.get(USER_KEY).get(ID_KEY), userId);
  }

  public static Specification<Transaction> notDeleted() {
    return (root, query, cb) -> cb.isNull(root.get(DELETED_AT_KEY));
  }

  public static Specification<Transaction> hasFlow(TransactionFlow flow) {
    return (root, query, cb) ->
        flow == null ? cb.conjunction() : cb.equal(root.get(TRANSACTION_FLOW_KEY), flow);
  }

  public static Specification<Transaction> hasCategory(Category category) {
    return (root, query, cb) ->
        category == null ? cb.conjunction() : cb.equal(root.get(CATEGORY_KEY), category);
  }

  public static Specification<Transaction> createdBetween(Instant from, Instant to) {
    return (root, query, cb) -> {
      List<Predicate> p = new ArrayList<>();
      if (from != null) p.add(cb.greaterThanOrEqualTo(root.get(CREATED_AT_KEY), from));
      if (to != null) p.add(cb.lessThan(root.get(CREATED_AT_KEY), to));
      return cb.and(p.toArray(Predicate[]::new));
    };
  }

  public static Specification<Transaction> descriptionContains(String q) {
    return (root, query, cb) ->
        q == null || q.isBlank()
            ? cb.conjunction()
            : cb.like(cb.lower(root.get(DESCRIPTION_KEY)), "%" + q.toLowerCase() + "%");
  }

  public static Specification<Transaction> from(UUID userId, TransactionFilter f) {
    return Specification.allOf(
        forUser(userId),
        notDeleted(),
        hasFlow(f.flow()),
        hasCategory(f.category()),
        createdBetween(f.from(), f.to()),
        descriptionContains(f.q()));
  }
}
