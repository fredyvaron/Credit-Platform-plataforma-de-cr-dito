package com.fredy.policies_service.repository;

import com.fredy.policies_service.entity.PolicyVariable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface PolicyVariableRepository extends JpaRepository<PolicyVariable, String> {
    List<PolicyVariable> findAllByOrderByCodeAsc();

    /** Condiciones de cualquier versión de política que usan la variable. */
    @Query("select count(c) from PolicyRuleCondition c "
            + "where c.variableCode = :code or c.compareVariableCode = :code")
    long countRuleUsages(@Param("code") String code);

    /** Condiciones de la versión vigente que usan la variable. */
    @Query("select count(c) from PolicyRuleCondition c join c.rule r join r.policy p "
            + "where p.active = true and (c.variableCode = :code or c.compareVariableCode = :code)")
    long countActiveRuleUsages(@Param("code") String code);
}
