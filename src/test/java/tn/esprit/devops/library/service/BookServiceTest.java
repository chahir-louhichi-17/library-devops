package tn.esprit.devops.library.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tn.esprit.devops.library.dto.BookRequest;
import tn.esprit.devops.library.exception.BusinessException;
import tn.esprit.devops.library.exception.NotFoundException;
import tn.esprit.devops.library.model.Book;
import tn.esprit.devops.library.repository.BookRepository;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Tests unitaires du service Livres : le dépôt JPA est simulé avec Mockito. */
@ExtendWith(MockitoExtension.class)
class BookServiceTest {

    @Mock
    private BookRepository bookRepository;

    @InjectMocks
    private BookService bookService;

    @Test
    @DisplayName("U1 - créer un livre initialise le stock disponible au stock total")
    void create_initialisesAvailableCopies() {
        when(bookRepository.existsByIsbn("978-1")).thenReturn(false);
        when(bookRepository.save(any(Book.class))).thenAnswer(inv -> inv.getArgument(0));

        Book book = bookService.create(new BookRequest("978-1", "Clean Code", "R. Martin", 3));

        assertThat(book.getTotalCopies()).isEqualTo(3);
        assertThat(book.getAvailableCopies()).isEqualTo(3);
        verify(bookRepository).save(any(Book.class));
    }

    @Test
    @DisplayName("U2 - erreur : un ISBN en double est refusé et rien n'est enregistré")
    void create_rejectsDuplicateIsbn() {
        when(bookRepository.existsByIsbn("978-1")).thenReturn(true);

        BookRequest duplicate = new BookRequest("978-1", "X", "Y", 1);

        assertThatThrownBy(() -> bookService.create(duplicate))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("978-1");
        verify(bookRepository, never()).save(any());
    }

    @Test
    @DisplayName("U3 - erreur : livre inexistant -> NotFoundException")
    void findById_unknown_throwsNotFound() {
        when(bookRepository.findById(42L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> bookService.findById(42L))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    @DisplayName("U4 - erreur : impossible de supprimer un livre encore emprunté")
    void delete_refusedWhenLoansInProgress() {
        Book book = new Book("978-2", "DDD", "E. Evans", 2);
        book.borrowOne();
        when(bookRepository.findById(1L)).thenReturn(Optional.of(book));

        assertThatThrownBy(() -> bookService.delete(1L))
                .isInstanceOf(BusinessException.class);
        verify(bookRepository, never()).delete(any());
    }

    @Test
    @DisplayName("U5 - règle métier de l'entité : on ne peut pas rendre plus que le stock total")
    void book_returnOne_cannotExceedTotal() {
        Book book = new Book("978-3", "Refactoring", "M. Fowler", 1);

        assertThatThrownBy(book::returnOne).isInstanceOf(IllegalStateException.class);
        book.borrowOne();
        book.returnOne();
        assertThat(book.getAvailableCopies()).isEqualTo(1);
    }
}
