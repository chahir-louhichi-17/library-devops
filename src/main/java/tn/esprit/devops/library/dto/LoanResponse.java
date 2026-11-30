package tn.esprit.devops.library.dto;

import tn.esprit.devops.library.model.Loan;

import java.time.LocalDate;

public record LoanResponse(Long id, Long bookId, String bookTitle, Long memberId,
                           LocalDate loanDate, LocalDate dueDate, LocalDate returnDate) {

    public static LoanResponse from(Loan loan) {
        return new LoanResponse(loan.getId(), loan.getBook().getId(), loan.getBook().getTitle(),
                loan.getMember().getId(), loan.getLoanDate(), loan.getDueDate(), loan.getReturnDate());
    }
}
