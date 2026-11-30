package tn.esprit.devops.library.exception;

/** Violation d'une règle métier (stock épuisé, limite d'emprunts, doublon...). */
public class BusinessException extends RuntimeException {

    public BusinessException(String message) {
        super(message);
    }
}
