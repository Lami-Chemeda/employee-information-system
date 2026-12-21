package com.eims.api.repository;

import com.eims.api.entity.TaxBracket;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TaxBracketRepository extends JpaRepository<TaxBracket, Integer> {
    List<TaxBracket> findAllByOrderByMinIncomeAsc();
    List<TaxBracket> findByActiveTrueOrderByMinIncomeAsc();
}
