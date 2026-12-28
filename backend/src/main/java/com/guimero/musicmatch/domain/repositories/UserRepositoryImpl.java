package com.guimero.musicmatch.domain.repositories;

import org.springframework.transaction.annotation.Transactional;

import com.guimero.musicmatch.domain.entities.AlgorithmResult;
import jakarta.persistence.EntityManager;
import jakarta.persistence.ParameterMode;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.StoredProcedureQuery;

import java.math.BigDecimal;
import java.util.List;

public class UserRepositoryImpl implements UserRepositoryCustom {
    @PersistenceContext
    private EntityManager entityManager;

    @Override
    @Transactional(readOnly = true)
    @SuppressWarnings("unchecked")
    public List<AlgorithmResult> generateAlgorithm(Long loggedUserId) {
        StoredProcedureQuery procedure = entityManager.createStoredProcedureQuery("generateAlgorithm");
        procedure.registerStoredProcedureParameter(1, Long.class, ParameterMode.IN);
        procedure.setParameter(1, loggedUserId);

        List<Object> rows = procedure.getResultList();
        return rows.stream()
                .map(this::toAlgorithmResult)
                .toList();
    }

    private AlgorithmResult toAlgorithmResult(Object row) {
        if (!(row instanceof Object[] values) || values.length < 3) {
            throw new IllegalStateException("La stored procedure generateAlgorithm devolvió una fila inválida.");
        }
        if (!(values[0] instanceof Number user1)
                || !(values[1] instanceof Number user2)) {
            throw new IllegalStateException("La stored procedure generateAlgorithm devolvió identificadores inválidos.");
        }

        return new AlgorithmResult(
                user1.longValue(),
                user2.longValue(),
                toBigDecimal(values[2]));
    }

    private BigDecimal toBigDecimal(Object value) {
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        if (value instanceof Number number) {
            return new BigDecimal(number.toString());
        }
        if (value != null) {
            return new BigDecimal(value.toString());
        }
        throw new IllegalStateException("La stored procedure generateAlgorithm devolvió un porcentaje nulo.");
    }
}
