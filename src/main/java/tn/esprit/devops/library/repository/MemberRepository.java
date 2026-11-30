package tn.esprit.devops.library.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.devops.library.model.Member;

public interface MemberRepository extends JpaRepository<Member, Long> {

    boolean existsByEmail(String email);
}
