package com.ayushi.expensetracker.repository;

import com.ayushi.expensetracker.entity.ExpenseSplit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface ExpenseSplitRepository extends JpaRepository<ExpenseSplit, Long> {
    List<ExpenseSplit> findByExpenseGroupId(Long groupId);
    List<ExpenseSplit> findByUserId(Long userId);

    // A user's shares of group expenses within a date range
    List<ExpenseSplit> findByUserIdAndExpense_ExpenseDateBetween(
            Long userId, LocalDate start, LocalDate end);
}