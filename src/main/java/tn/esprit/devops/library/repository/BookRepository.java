package tn.esprit.devops.library.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.devops.library.model.Book;

public interface BookRepository extends JpaRepository<Book, Long> {

    boolean existsByIsbn(String isbn);
}
