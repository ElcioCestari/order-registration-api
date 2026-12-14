package com.brotherselectronics.orderregistration.catalog.repositories;

import com.brotherselectronics.orderregistration.catalog.domain.entities.Product;
import com.brotherselectronics.orderregistration.catalog.domain.entities.ProductStatus;
import lombok.RequiredArgsConstructor;
import org.bson.Document;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationOperation;
import org.springframework.data.mongodb.core.query.Collation;
import org.springframework.data.mongodb.core.query.Query;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.springframework.data.mongodb.core.aggregation.Aggregation.limit;
import static org.springframework.data.mongodb.core.aggregation.Aggregation.match;
import static org.springframework.data.mongodb.core.aggregation.Aggregation.newAggregation;
import static org.springframework.data.mongodb.core.aggregation.Aggregation.newAggregationOptions;
import static org.springframework.data.mongodb.core.aggregation.Aggregation.skip;
import static org.springframework.data.mongodb.core.aggregation.Aggregation.stage;
import static org.springframework.data.mongodb.core.query.Criteria.where;

/**
 * An aggregation because a plain find cannot sort by a computed value: prices are stored as strings (see
 * {@code MongoConfig}), and as strings "100.00" comes before "20.00".
 */
@RequiredArgsConstructor
class ProductRepositoryCustomImpl implements ProductRepositoryCustom {

    private static final Set<String> PRICES = Set.of("unitPurchaseSale", "unitPurchasePrice");
    private static final String AS_NUMBER = "AsNumber";

    /** Without it MongoDB compares bytes: "Zebra" before "cabo", and "Água" after both. */
    private static final Collation PORTUGUESE = Collation.of("pt");

    private final MongoTemplate mongoTemplate;

    @Override
    public Page<Product> findPage(ProductStatus status, Pageable pageable) {
        var filter = status == null ? null : where("status").is(status);
        List<AggregationOperation> stages = new ArrayList<>();
        if (filter != null) {
            stages.add(match(filter));
        }
        stages.add(stage(pricesAsNumbers()));
        stages.add(stage(new Document("$sort", order(pageable.getSort()))));
        stages.add(skip(pageable.getOffset()));
        stages.add(limit(pageable.getPageSize()));
        Aggregation aggregation = newAggregation(stages)
                .withOptions(newAggregationOptions().collation(PORTUGUESE).build());

        List<Product> products = mongoTemplate.aggregate(aggregation, Product.class, Product.class).getMappedResults();
        long total = mongoTemplate.count(filter == null ? new Query() : new Query(filter), Product.class);
        return new PageImpl<>(products, pageable, total);
    }

    private static Document pricesAsNumbers() {
        var fields = new Document();
        PRICES.forEach(price -> fields.append(price + AS_NUMBER, new Document("$toDecimal", "$" + price)));
        return new Document("$addFields", fields);
    }

    /**
     * Ends with the id: products that tie have no order of their own, so each page could order them its own way
     * and show one product twice and another never.
     */
    private static Document order(Sort sort) {
        var order = new Document();
        sort.forEach(by -> order.append(PRICES.contains(by.getProperty()) ? by.getProperty() + AS_NUMBER
                : by.getProperty(), by.isAscending() ? 1 : -1));
        return order.append("_id", 1);
    }
}
