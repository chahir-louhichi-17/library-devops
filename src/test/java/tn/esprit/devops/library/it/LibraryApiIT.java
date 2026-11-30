package tn.esprit.devops.library.it;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tn.esprit.devops.library.model.Book;
import tn.esprit.devops.library.model.Member;
import tn.esprit.devops.library.repository.BookRepository;
import tn.esprit.devops.library.repository.LoanRepository;
import tn.esprit.devops.library.repository.MemberRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests d'intégration : API REST -> services -> JPA -> base H2 isolée (profil "test").
 * Le jeu de données est réinitialisé avant chaque test pour être reproductible.
 */
@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureObservability   // active l'export Prometheus, désactivé par défaut en test
@ActiveProfiles("test")
class LibraryApiIT {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private BookRepository bookRepository;
    @Autowired private MemberRepository memberRepository;
    @Autowired private LoanRepository loanRepository;

    private Long bookId;
    private Long memberId;

    @BeforeEach
    void resetDataset() {
        loanRepository.deleteAll();
        bookRepository.deleteAll();
        memberRepository.deleteAll();
        bookId = bookRepository.save(new Book("978-0132350884", "Clean Code", "Robert C. Martin", 1)).getId();
        memberId = memberRepository.save(new Member("Sarra Trabelsi", "sarra@example.tn")).getId();
    }

    @Test
    @DisplayName("I1 - création -> persistance -> consultation d'un livre via l'API")
    void createThenReadBook() throws Exception {
        MvcResult created = mvc.perform(post("/api/books").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"isbn":"978-0321125217","title":"Domain-Driven Design","author":"Eric Evans","totalCopies":2}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long id = json.readTree(created.getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(get("/api/books/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Domain-Driven Design"))
                .andExpect(jsonPath("$.availableCopies").value(2));
        assertThat(bookRepository.findById(id)).isPresent();
    }

    @Test
    @DisplayName("I2 - emprunt de bout en bout : stock en base mis à jour et emprunt visible côté adhérent")
    void borrowFlow() throws Exception {
        mvc.perform(post("/api/loans").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookId\":" + bookId + ",\"memberId\":" + memberId + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bookTitle").value("Clean Code"));

        assertThat(bookRepository.findById(bookId).orElseThrow().getAvailableCopies()).isZero();
        mvc.perform(get("/api/members/{id}/loans", memberId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    @DisplayName("I3 - échec contrôlé : second emprunt du dernier exemplaire -> 409, base inchangée")
    void borrowUnavailable_returnsConflict() throws Exception {
        String body = "{\"bookId\":" + bookId + ",\"memberId\":" + memberId + "}";
        mvc.perform(post("/api/loans").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());

        mvc.perform(post("/api/loans").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("Aucun exemplaire")));

        assertThat(loanRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("I4 - retour : l'exemplaire redevient disponible en base")
    void returnFlow() throws Exception {
        MvcResult loan = mvc.perform(post("/api/loans").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookId\":" + bookId + ",\"memberId\":" + memberId + "}"))
                .andExpect(status().isCreated()).andReturn();
        JsonNode node = json.readTree(loan.getResponse().getContentAsString());

        mvc.perform(post("/api/loans/{id}/return", node.get("id").asLong()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.returnDate").isNotEmpty());

        assertThat(bookRepository.findById(bookId).orElseThrow().getAvailableCopies()).isEqualTo(1);
    }

    @Test
    @DisplayName("I5 - échec contrôlé : données invalides -> 400")
    void invalidPayload_returnsBadRequest() throws Exception {
        mvc.perform(post("/api/books").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isbn\":\"\",\"title\":\"\",\"author\":\"x\",\"totalCopies\":0}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("I6 - observabilité : santé UP et métriques Prometheus exposées")
    void actuatorEndpoints() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
        mvc.perform(get("/actuator/prometheus")).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("library_loans_created")));
    }
}
