package tn.esprit.devops.library.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.devops.library.dto.BookRequest;
import tn.esprit.devops.library.exception.BusinessException;
import tn.esprit.devops.library.exception.NotFoundException;
import tn.esprit.devops.library.model.Book;
import tn.esprit.devops.library.repository.BookRepository;

import java.util.List;

@Service
public class BookService {

    private final BookRepository bookRepository;

    public BookService(BookRepository bookRepository) {
        this.bookRepository = bookRepository;
    }

    @Transactional
    public Book create(BookRequest request) {
        if (bookRepository.existsByIsbn(request.isbn())) {
            throw new BusinessException("Un livre avec l'ISBN " + request.isbn() + " existe déjà");
        }
        Book book = new Book(request.isbn(), request.title(), request.author(), request.totalCopies());
        return bookRepository.save(book);
    }

    @Transactional(readOnly = true)
    public Book findById(Long id) {
        return bookRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Livre introuvable : " + id));
    }

    @Transactional(readOnly = true)
    public List<Book> findAll() {
        return bookRepository.findAll();
    }

    @Transactional
    public void delete(Long id) {
        Book book = bookRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Livre introuvable : " + id));
        if (book.getAvailableCopies() < book.getTotalCopies()) {
            throw new BusinessException("Impossible de supprimer un livre ayant des emprunts en cours");
        }
        bookRepository.delete(book);
    }
}
