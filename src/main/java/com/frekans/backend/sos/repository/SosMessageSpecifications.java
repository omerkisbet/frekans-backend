package com.frekans.backend.sos.repository;

import com.frekans.backend.sos.entity.SosMessage;
import com.frekans.backend.sos.entity.SosStatus;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * GET /api/sos icin opsiyonel filtrelerin birlesimi.
 *
 * Null verilen filtre sorguya hic eklenmez; boylece hem controller tarafinda
 * if/else matrisi olusmaz hem de uretilen SQL yalnizca gercekten istenen
 * kosullari icerir ve status/received_at/province_code indexleri kullanilabilir.
 */
public final class SosMessageSpecifications {

    private SosMessageSpecifications() {
    }

    public static Specification<SosMessage> matching(SosStatus status, Short provinceCode, Instant since) {
        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates =new ArrayList<>();

            if (status !=null) {
                predicates.add(criteriaBuilder.equal(root.get("status"), status));
            }
            if (provinceCode !=null) {
                predicates.add(criteriaBuilder.equal(root.get("provinceCode"), provinceCode));
            }
            if (since !=null) {
                //since semantigi SOS'un backend'e ulasma zamanidir (receivedAt) ve sinir degeri dahildir
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(root.get("receivedAt"), since));
            }

            //filtre verilmediginde bos conjunction her zaman dogrudur
            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };
    }
}
