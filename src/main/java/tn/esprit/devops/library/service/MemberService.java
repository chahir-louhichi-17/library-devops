package tn.esprit.devops.library.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.devops.library.dto.MemberRequest;
import tn.esprit.devops.library.exception.BusinessException;
import tn.esprit.devops.library.exception.NotFoundException;
import tn.esprit.devops.library.model.Member;
import tn.esprit.devops.library.repository.MemberRepository;

import java.util.List;

@Service
public class MemberService {

    private final MemberRepository memberRepository;

    public MemberService(MemberRepository memberRepository) {
        this.memberRepository = memberRepository;
    }

    @Transactional
    public Member create(MemberRequest request) {
        if (memberRepository.existsByEmail(request.email())) {
            throw new BusinessException("Email déjà utilisé : " + request.email());
        }
        return memberRepository.save(new Member(request.fullName(), request.email()));
    }

    @Transactional(readOnly = true)
    public Member findById(Long id) {
        return memberRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Adhérent introuvable : " + id));
    }

    @Transactional(readOnly = true)
    public List<Member> findAll() {
        return memberRepository.findAll();
    }
}
