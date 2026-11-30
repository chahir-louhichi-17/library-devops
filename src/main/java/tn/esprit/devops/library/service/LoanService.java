package tn.esprit.devops.library.service;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.devops.library.exception.BusinessException;
import tn.esprit.devops.library.exception.NotFoundException;
import tn.esprit.devops.library.model.Book;
import tn.esprit.devops.library.model.Loan;
import tn.esprit.devops.library.model.Member;
import tn.esprit.devops.library.repository.BookRepository;
import tn.esprit.devops.library.repository.LoanRepository;
import tn.esprit.devops.library.repository.MemberRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@Service
public class LoanService {

    /** Durée d'un emprunt, en jours. */
    public static final int LOAN_DURATION_DAYS = 14;

    private final LoanRepository loanRepository;
    private final BookRepository bookRepository;
    private final MemberRepository memberRepository;
    private final Clock clock;
    private final Counter loansCreated;
    private final Counter loansRefused;

    public LoanService(LoanRepository loanRepository, BookRepository bookRepository,
                       MemberRepository memberRepository, Clock clock, MeterRegistry meterRegistry) {
        this.loanRepository = loanRepository;
        this.bookRepository = bookRepository;
        this.memberRepository = memberRepository;
        this.clock = clock;
        // Métriques métier exposées à Prometheus (E10)
        this.loansCreated = Counter.builder("library_loans_created")
                .description("Nombre d'emprunts créés").register(meterRegistry);
        this.loansRefused = Counter.builder("library_loans_refused")
                .description("Nombre d'emprunts refusés par une règle métier").register(meterRegistry);
    }

    @Transactional
    public Loan borrow(Long bookId, Long memberId) {
        Book book = bookRepository.findById(bookId)
                .orElseThrow(() -> new NotFoundException("Livre introuvable : " + bookId));
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new NotFoundException("Adhérent introuvable : " + memberId));

        if (loanRepository.countByMemberIdAndReturnDateIsNull(memberId) >= Member.MAX_ACTIVE_LOANS) {
            loansRefused.increment();
            throw new BusinessException("Limite de " + Member.MAX_ACTIVE_LOANS + " emprunts simultanés atteinte");
        }
        if (book.getAvailableCopies() <= 0) {
            loansRefused.increment();
            throw new BusinessException("Aucun exemplaire disponible pour : " + book.getTitle());
        }

        book.borrowOne();
        bookRepository.save(book);

        LocalDate today = LocalDate.now(clock);
        Loan loan = loanRepository.save(new Loan(book, member, today, today.plusDays(LOAN_DURATION_DAYS)));
        loansCreated.increment();
        return loan;
    }

    @Transactional
    public Loan giveBack(Long loanId) {
        Loan loan = loanRepository.findById(loanId)
                .orElseThrow(() -> new NotFoundException("Emprunt introuvable : " + loanId));
        if (!loan.isActive()) {
            throw new BusinessException("Cet emprunt a déjà été rendu");
        }
        loan.getBook().returnOne();
        bookRepository.save(loan.getBook());
        loan.setReturnDate(LocalDate.now(clock));
        return loanRepository.save(loan);
    }

    @Transactional(readOnly = true)
    public List<Loan> findByMember(Long memberId) {
        return loanRepository.findByMemberId(memberId);
    }

    @Transactional(readOnly = true)
    public boolean isOverdue(Loan loan) {
        return loan.isActive() && LocalDate.now(clock).isAfter(loan.getDueDate());
    }
}
