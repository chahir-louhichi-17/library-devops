package tn.esprit.devops.library.service;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tn.esprit.devops.library.exception.BusinessException;
import tn.esprit.devops.library.exception.NotFoundException;
import tn.esprit.devops.library.model.Book;
import tn.esprit.devops.library.model.Loan;
import tn.esprit.devops.library.model.Member;
import tn.esprit.devops.library.repository.BookRepository;
import tn.esprit.devops.library.repository.LoanRepository;
import tn.esprit.devops.library.repository.MemberRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Tests unitaires du service Emprunts : dépôts simulés, horloge figée au 01/12/2026. */
@ExtendWith(MockitoExtension.class)
class LoanServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 1);

    @Mock private LoanRepository loanRepository;
    @Mock private BookRepository bookRepository;
    @Mock private MemberRepository memberRepository;

    private SimpleMeterRegistry meterRegistry;
    private LoanService loanService;
    private Book book;
    private Member member;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(Instant.parse("2026-12-01T10:00:00Z"), ZoneOffset.UTC);
        meterRegistry = new SimpleMeterRegistry();
        loanService = new LoanService(loanRepository, bookRepository, memberRepository, fixedClock, meterRegistry);
        book = new Book("978-1", "Clean Code", "R. Martin", 1);
        book.setId(1L);
        member = new Member("Amine Ben Salah", "amine@example.tn");
        member.setId(10L);
    }

    @Test
    @DisplayName("U6 - emprunt nominal : stock décrémenté, échéance à J+14, métrique incrémentée")
    void borrow_nominal() {
        when(bookRepository.findById(1L)).thenReturn(Optional.of(book));
        when(memberRepository.findById(10L)).thenReturn(Optional.of(member));
        when(loanRepository.countByMemberIdAndReturnDateIsNull(10L)).thenReturn(0L);
        when(loanRepository.save(any(Loan.class))).thenAnswer(inv -> inv.getArgument(0));

        Loan loan = loanService.borrow(1L, 10L);

        assertThat(book.getAvailableCopies()).isZero();
        assertThat(loan.getLoanDate()).isEqualTo(TODAY);
        assertThat(loan.getDueDate()).isEqualTo(TODAY.plusDays(LoanService.LOAN_DURATION_DAYS));
        assertThat(meterRegistry.counter("library_loans_created").count()).isEqualTo(1.0);
    }

    @Test
    @DisplayName("U7 - erreur : plus d'exemplaire disponible -> emprunt refusé")
    void borrow_noCopyAvailable() {
        book.borrowOne();
        when(bookRepository.findById(1L)).thenReturn(Optional.of(book));
        when(memberRepository.findById(10L)).thenReturn(Optional.of(member));
        when(loanRepository.countByMemberIdAndReturnDateIsNull(10L)).thenReturn(0L);

        assertThatThrownBy(() -> loanService.borrow(1L, 10L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Aucun exemplaire");
        verify(loanRepository, never()).save(any());
        assertThat(meterRegistry.counter("library_loans_refused").count()).isEqualTo(1.0);
    }

    @Test
    @DisplayName("U8 - erreur : limite de 3 emprunts simultanés")
    void borrow_limitReached() {
        when(bookRepository.findById(1L)).thenReturn(Optional.of(book));
        when(memberRepository.findById(10L)).thenReturn(Optional.of(member));
        when(loanRepository.countByMemberIdAndReturnDateIsNull(10L)).thenReturn((long) Member.MAX_ACTIVE_LOANS);

        assertThatThrownBy(() -> loanService.borrow(1L, 10L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Limite");
        assertThat(book.getAvailableCopies()).isEqualTo(1);
    }

    @Test
    @DisplayName("U9 - erreur : adhérent inconnu -> NotFoundException")
    void borrow_unknownMember() {
        when(bookRepository.findById(1L)).thenReturn(Optional.of(book));
        when(memberRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> loanService.borrow(1L, 99L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    @DisplayName("U10 - retour : stock restauré, date de retour posée ; double retour refusé")
    void giveBack_restoresStock_andRefusesSecondReturn() {
        book.borrowOne();
        Loan loan = new Loan(book, member, TODAY.minusDays(3), TODAY.plusDays(11));
        loan.setId(5L);
        when(loanRepository.findById(5L)).thenReturn(Optional.of(loan));
        when(loanRepository.save(any(Loan.class))).thenAnswer(inv -> inv.getArgument(0));

        Loan returned = loanService.giveBack(5L);

        assertThat(returned.getReturnDate()).isEqualTo(TODAY);
        assertThat(book.getAvailableCopies()).isEqualTo(1);
        assertThatThrownBy(() -> loanService.giveBack(5L)).isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("U11 - retard : un emprunt actif dont l'échéance est passée est en retard")
    void isOverdue() {
        Loan late = new Loan(book, member, TODAY.minusDays(20), TODAY.minusDays(6));
        Loan onTime = new Loan(book, member, TODAY, TODAY.plusDays(14));

        assertThat(loanService.isOverdue(late)).isTrue();
        assertThat(loanService.isOverdue(onTime)).isFalse();
    }
}
