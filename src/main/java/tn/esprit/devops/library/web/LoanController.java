package tn.esprit.devops.library.web;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.devops.library.dto.LoanRequest;
import tn.esprit.devops.library.dto.LoanResponse;
import tn.esprit.devops.library.service.LoanService;

@RestController
@RequestMapping("/api/loans")
public class LoanController {

    private final LoanService loanService;

    public LoanController(LoanService loanService) {
        this.loanService = loanService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LoanResponse borrow(@Valid @RequestBody LoanRequest request) {
        return LoanResponse.from(loanService.borrow(request.bookId(), request.memberId()));
    }

    @PostMapping("/{id}/return")
    public LoanResponse giveBack(@PathVariable Long id) {
        return LoanResponse.from(loanService.giveBack(id));
    }
}
