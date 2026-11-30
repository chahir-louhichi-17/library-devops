package tn.esprit.devops.library.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.devops.library.model.Loan;

import java.util.List;

public interface LoanRepository extends JpaRepository<Loan, Long> {

    long countByMemberIdAndReturnDateIsNull(Long memberId);

    List<Loan> findByMemberId(Long memberId);
}
